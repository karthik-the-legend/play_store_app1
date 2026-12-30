package app.formkit.core.imaging

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.math.min
import kotlin.math.sqrt

data class SizeTarget(
    val maxBytes: Long,
    val minBytes: Long? = null,
    val format: OutputFormat = OutputFormat.Jpeg,
    /** Output exactly these dimensions. Overrides [allowDownscale]. */
    val exactSize: PixelSize? = null,
    val allowDownscale: Boolean = false,
    /**
     * When shrinking is allowed, also try a few larger sizes at lower quality and keep whichever
     * looks closest to the original once shown full screen (if the codec can judge that).
     */
    val pickSharpest: Boolean = false,
    /** How far [exactSize] may grow, in the same shape, when the best file at that size is under [minBytes]. Null keeps it exact. */
    val growTo: PixelSize? = null,
) {
    init {
        require(maxBytes > 0) { "maxBytes must be positive" }
        require(minBytes == null || minBytes in 0..maxBytes) { "minBytes must be between 0 and maxBytes" }
    }
}

data class TargetProgress(val size: PixelSize, val quality: Int?)

sealed interface TargetOutcome {
    /** [bytes] is never larger than the target's maximum. [quality] is null for PNG. */
    class Fitted(
        val bytes: ByteArray,
        val size: PixelSize,
        val quality: Int?,
    ) : TargetOutcome

    /** Even the smallest encoding allowed was over the limit. */
    data class TooLarge(val smallestBytes: Long, val size: PixelSize, val canDownscale: Boolean) : TargetOutcome

    /** The best result under the maximum is still below the requested minimum. */
    data class TooSmall(val largestBytes: Long, val size: PixelSize) : TargetOutcome
}

/**
 * Finds the largest encoding of an image that is no bigger than a byte limit.
 *
 * - **Exact size** or **keep dimensions:** binary search over JPEG quality 1–100 at those
 *   dimensions, keeping the largest result under the limit.
 * - **Allow downscale:** a small probe estimates how many pixels fit, so a 12 MP photo aimed at
 *   20 KB starts near the right size instead of running full-resolution searches. Each attempt
 *   searches quality 50–100. If nothing fits, the image shrinks by a step estimated from how far
 *   over it was, down to a 100px short edge. If the first fit lands well under the limit, it
 *   grows once to get closer.
 *
 * - **Pick sharpest:** after that, a few larger sizes are tried at quality down to 25, and the
 *   one the codec judges closest to the original, shown at the same size, wins. For text and
 *   screenshots a bigger picture at lower quality reads far better; for photos it rarely loses.
 *
 * The spec's fixed ×0.9 steps (12 at most) can't take a 12 MP photo to 20 KB, and quality 1 at
 * full size looks terrible, hence the estimate and the quality floor. See DECISIONS.md.
 */
class SizeTargeter<I>(private val codec: ImageCodec<I>) {

    suspend fun fit(
        source: I,
        target: SizeTarget,
        onProgress: (TargetProgress) -> Unit = {},
    ): TargetOutcome {
        val sourceSize = codec.sizeOf(source)
        val exact = target.exactSize
        return when {
            exact != null -> atFixedSize(source, exact, target, canDownscale = false, onProgress)
            !target.allowDownscale -> atFixedSize(source, sourceSize, target, canDownscale = true, onProgress)
            else -> withDownscale(source, sourceSize, target, onProgress)
        }
    }

    private suspend fun atFixedSize(
        source: I,
        size: PixelSize,
        target: SizeTarget,
        canDownscale: Boolean,
        onProgress: (TargetProgress) -> Unit,
    ): TargetOutcome {
        val search = withImageAt(source, size) { searchQuality(it, size, target, MIN_QUALITY, onProgress) }
        val best = search.best ?: return TargetOutcome.TooLarge(search.smallestBytes, size, canDownscale)
        return checkMinimum(TargetOutcome.Fitted(best.bytes, size, best.quality), target)
    }

    private suspend fun withDownscale(
        source: I,
        sourceSize: PixelSize,
        target: SizeTarget,
        onProgress: (TargetProgress) -> Unit,
    ): TargetOutcome {
        val floorEdge = min(MIN_SHORT_EDGE, sourceSize.shortEdge)
        var scale = estimateStartScale(source, sourceSize, target, onProgress)
        var bestFit: TargetOutcome.Fitted? = null
        var lastMiss: TargetOutcome.TooLarge? = null
        var grown = false

        for (attempt in 1..MAX_SCALE_ATTEMPTS) {
            val size = sizeAt(sourceSize, scale, floorEdge)
            val atFloor = size.shortEdge <= floorEdge
            val qualityFloor = if (atFloor || attempt == MAX_SCALE_ATTEMPTS) MIN_QUALITY else DOWNSCALE_QUALITY_FLOOR
            val search = withImageAt(source, size) { searchQuality(it, size, target, qualityFloor, onProgress) }
            val best = search.best

            if (best != null) {
                val fitted = TargetOutcome.Fitted(best.bytes, size, best.quality)
                if (bestFit == null || fitted.bytes.size > bestFit.bytes.size) bestFit = fitted
                val farUnder = fitted.bytes.size < target.maxBytes * UNDERSHOOT_RATIO
                if (grown || scale >= 1.0 || !farUnder) break
                grown = true
                scale = min(1.0, scale * sqrt(target.maxBytes * AIM_RATIO / fitted.bytes.size))
            } else {
                lastMiss = TargetOutcome.TooLarge(search.smallestBytes, size, canDownscale = false)
                // After growing past the limit, the earlier fit is the answer.
                if (bestFit != null || atFloor) break
                val step = sqrt(target.maxBytes * AIM_RATIO / search.smallestBytes)
                scale *= step.coerceIn(MIN_SCALE_STEP, MAX_SCALE_STEP)
            }
        }

        val fit = bestFit ?: return checkNotNull(lastMiss)
        val chosen = if (target.pickSharpest) sharpestNearby(source, sourceSize, fit, target, floorEdge, onProgress) else fit
        return checkMinimum(insideRange(source, sourceSize, chosen, target, floorEdge, onProgress), target)
    }

    /**
     * A narrow range, such as 190 to 200 KB, can fall between two quality steps at one size. Slightly
     * different sizes put those steps elsewhere, so a few are tried when [fit] is just under the minimum.
     */
    private suspend fun insideRange(
        source: I,
        sourceSize: PixelSize,
        fit: TargetOutcome.Fitted,
        target: SizeTarget,
        floorEdge: Int,
        onProgress: (TargetProgress) -> Unit,
    ): TargetOutcome.Fitted {
        val minBytes = target.minBytes ?: return fit
        // Best quality at full size is as much as this photo has.
        if (fit.bytes.size >= minBytes || target.format != OutputFormat.Jpeg || (fit.size == sourceSize && fit.quality == MAX_QUALITY)) return fit
        val baseScale = fit.size.width.toDouble() / sourceSize.width
        val aim = sqrt((minBytes + target.maxBytes) / 2.0 / fit.bytes.size)
        for (factor in RANGE_FACTORS) {
            val size = sizeAt(sourceSize, min(1.0, baseScale * aim * factor), floorEdge)
            if (size == fit.size) continue
            val found = withImageAt(source, size) { searchQuality(it, size, target, SHARPEST_QUALITY_FLOOR, onProgress) }.best ?: continue
            if (found.bytes.size >= minBytes) return TargetOutcome.Fitted(found.bytes, size, found.quality)
        }
        return fit
    }

    /**
     * Tries sizes up to about twice [fit]'s width at lower quality, keeping the one [ImageCodec.similarity]
     * rates highest. Stops at the first size that can't fit even at [SHARPEST_QUALITY_FLOOR], past
     * the best score, or beyond [SHARPEST_MAX_PIXELS].
     */
    private suspend fun sharpestNearby(
        source: I,
        sourceSize: PixelSize,
        fit: TargetOutcome.Fitted,
        target: SizeTarget,
        floorEdge: Int,
        onProgress: (TargetProgress) -> Unit,
    ): TargetOutcome.Fitted {
        if (target.format != OutputFormat.Jpeg || fit.size == sourceSize) return fit
        var best = fit
        var bestScore = codec.similarity(source, fit.bytes) ?: return fit
        val baseScale = fit.size.width.toDouble() / sourceSize.width
        for (factor in SHARPEST_FACTORS) {
            val size = sizeAt(sourceSize, min(1.0, baseScale * factor), floorEdge)
            if (size.pixels <= best.size.pixels || size.pixels > SHARPEST_MAX_PIXELS) break
            val found = withImageAt(source, size) { searchQuality(it, size, target, SHARPEST_QUALITY_FLOOR, onProgress) }.best ?: break
            // A sharper file is no use if it falls under a minimum the first one met.
            if (found.bytes.size < (target.minBytes ?: 0) && fit.bytes.size >= (target.minBytes ?: 0)) continue
            val score = codec.similarity(source, found.bytes) ?: break
            if (score > bestScore) {
                bestScore = score
                best = TargetOutcome.Fitted(found.bytes, size, found.quality)
            } else if (score < bestScore - SHARPEST_PAST_PEAK) {
                break
            }
            if (size == sourceSize) break
        }
        return best
    }

    /** Estimates the scale at which a mid-quality encoding fits, from a small probe. */
    private suspend fun estimateStartScale(
        source: I,
        sourceSize: PixelSize,
        target: SizeTarget,
        onProgress: (TargetProgress) -> Unit,
    ): Double {
        if (sourceSize.longEdge <= PROBE_LONG_EDGE) return 1.0
        val probeSize = sourceSize.scaledBy(PROBE_LONG_EDGE.toDouble() / sourceSize.longEdge)
        val probeBytes = withImageAt(source, probeSize) {
            encode(it, probeSize, target.format, PROBE_QUALITY, onProgress)
        }
        val bytesPerPixel = probeBytes.size.toDouble() / probeSize.pixels
        val fittingPixels = target.maxBytes * AIM_RATIO / bytesPerPixel
        return min(1.0, sqrt(fittingPixels / sourceSize.pixels))
    }

    private suspend fun searchQuality(
        image: I,
        size: PixelSize,
        target: SizeTarget,
        qualityFloor: Int,
        onProgress: (TargetProgress) -> Unit,
    ): Search {
        if (target.format == OutputFormat.Png) {
            val bytes = encode(image, size, OutputFormat.Png, MAX_QUALITY, onProgress)
            val best = if (bytes.size <= target.maxBytes) Encoded(bytes, quality = null) else null
            return Search(best, bytes.size.toLong())
        }

        // Lowest quality first. If even that is over the limit there's nothing to search, and the
        // user hears "can't reach it" after one encode instead of eight at full resolution.
        val floorBytes = encode(image, size, OutputFormat.Jpeg, qualityFloor, onProgress)
        if (floorBytes.size > target.maxBytes) return Search(best = null, smallestBytes = floorBytes.size.toLong())

        var best = Encoded(floorBytes, qualityFloor)
        var low = qualityFloor + 1
        var high = MAX_QUALITY
        var steps = 0
        while (low <= high && steps < MAX_QUALITY_STEPS) {
            steps++
            val quality = (low + high) / 2
            val bytes = encode(image, size, OutputFormat.Jpeg, quality, onProgress)
            if (bytes.size <= target.maxBytes) {
                // Size isn't strictly monotonic in quality, so keep the biggest fit seen, not the last.
                if (bytes.size > best.bytes.size) best = Encoded(bytes, quality)
                low = quality + 1
            } else {
                high = quality - 1
            }
        }
        return Search(best, floorBytes.size.toLong())
    }

    private suspend fun encode(
        image: I,
        size: PixelSize,
        format: OutputFormat,
        quality: Int,
        onProgress: (TargetProgress) -> Unit,
    ): ByteArray {
        currentCoroutineContext().ensureActive()
        onProgress(TargetProgress(size, if (format == OutputFormat.Jpeg) quality else null))
        return codec.encode(image, format, quality)
    }

    private inline fun <R> withImageAt(source: I, size: PixelSize, block: (I) -> R): R {
        val image = if (size == codec.sizeOf(source)) source else codec.scale(source, size)
        try {
            return block(image)
        } finally {
            if (image !== source) codec.release(image)
        }
    }

    private fun sizeAt(sourceSize: PixelSize, scale: Double, floorEdge: Int): PixelSize {
        if (scale >= 1.0) return sourceSize
        val scaled = sourceSize.scaledBy(scale)
        if (scaled.shortEdge >= floorEdge) return scaled
        return sourceSize.scaledBy(floorEdge.toDouble() / sourceSize.shortEdge)
    }

    private fun checkMinimum(fit: TargetOutcome.Fitted, target: SizeTarget): TargetOutcome {
        val minBytes = target.minBytes ?: return fit
        if (fit.bytes.size >= minBytes) return fit
        return TargetOutcome.TooSmall(fit.bytes.size.toLong(), fit.size)
    }

    private class Encoded(val bytes: ByteArray, val quality: Int?)

    private class Search(val best: Encoded?, val smallestBytes: Long)

    companion object {
        /**
         * Some forms prefer a size, such as 140×60, whose best file can't reach their own minimum KB.
         * [attempt] is asked for that size first, then for larger ones of the same shape up to
         * [SizeTarget.growTo], each drawn afresh from the original, so the extra bytes are real detail.
         * Files are never filled out with blank data.
         */
        suspend fun growing(target: SizeTarget, attempt: suspend (SizeTarget) -> TargetOutcome): TargetOutcome {
            val first = attempt(target)
            val exact = target.exactSize ?: return first
            val limit = target.growTo ?: return first
            val largest = minOf(limit.width.toDouble() / exact.width, limit.height.toDouble() / exact.height)
            var outcome = first
            var scale = 1.0
            while (outcome is TargetOutcome.TooSmall && scale < largest) {
                // The last step lands on the limit itself rather than past it.
                scale = min(scale * GROWTH_STEP, largest)
                outcome = attempt(target.copy(exactSize = exact.scaledBy(scale)))
            }
            return if (outcome is TargetOutcome.Fitted) outcome else first
        }

        private const val GROWTH_STEP = 1.12
        const val MIN_QUALITY = 1
        const val MAX_QUALITY = 100
        const val MAX_QUALITY_STEPS = 8
        const val DOWNSCALE_QUALITY_FLOOR = 50
        const val MAX_SCALE_ATTEMPTS = 12
        const val MIN_SHORT_EDGE = 100
        const val PROBE_LONG_EDGE = 640
        const val PROBE_QUALITY = 75
        private const val AIM_RATIO = 0.9
        private const val UNDERSHOOT_RATIO = 0.8
        private const val MIN_SCALE_STEP = 0.3
        private const val MAX_SCALE_STEP = 0.9

        /** Widths to try for the sharpest result, as multiples of the first fit's. */
        val SHARPEST_FACTORS = listOf(1.2, 1.45, 1.75, 2.1)
        const val SHARPEST_QUALITY_FLOOR = 25

        /** Widths to try for a narrow range, as multiples of the one expected to land in its middle. */
        private val RANGE_FACTORS = listOf(1.0, 1.05, 0.95, 1.1, 0.9, 1.15, 0.85)
        const val SHARPEST_MAX_PIXELS = 4_000_000L
        private const val SHARPEST_PAST_PEAK = 0.002
    }
}
