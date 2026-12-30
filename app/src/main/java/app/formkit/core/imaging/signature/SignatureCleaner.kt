package app.formkit.core.imaging.signature

import app.formkit.core.imaging.passport.Grid
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 8-bit brightness values, row by row. */
class GrayImage(val width: Int, val height: Int, val pixels: IntArray) {
    init {
        require(width > 0 && height > 0 && pixels.size == width * height) { "Pixel count doesn't match ${width}x$height" }
    }
}

/** How much ink covers each pixel: 0 is bare paper, 255 is solid ink. */
class InkMask(val width: Int, val height: Int, val coverage: ByteArray) {
    init {
        require(width > 0 && height > 0 && coverage.size == width * height) { "Coverage size doesn't match ${width}x$height" }
    }

    fun at(x: Int, y: Int): Int = coverage[y * width + x].toInt() and 0xFF

    companion object {
        /** Ink coverage from the alpha channel of ARGB pixels, e.g. strokes drawn on a transparent canvas. */
        fun fromAlpha(width: Int, height: Int, argb: IntArray): InkMask =
            InkMask(width, height, ByteArray(argb.size) { (argb[it] ushr 24).toByte() })
    }
}

/** A pixel rectangle. [right] and [bottom] are exclusive. */
data class InkBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    init {
        require(right > left && bottom > top) { "Empty bounds: $left,$top – $right,$bottom" }
    }

    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** What was found on the paper: how much darker than its paper each pixel is, which pixels are writing, and how dark the ink is. */
class InkReading internal constructor(
    val width: Int,
    val height: Int,
    internal val depth: FloatArray,
    /** 1 where a pixel is part of a stroke. */
    internal val writing: ByteArray,
    /** Darkness below this is paper grain, or a line or shadow the writing was told apart from. */
    internal val floor: Float,
    /** The darkness of solid ink on this paper, or 0 when there is none. */
    internal val full: Float,
)

/**
 * Turns a photo of a signature into clean ink on nothing.
 *
 * Each pixel is compared with the paper around it. Shadows, uneven light and off-white paper change
 * the paper and the ink on it by the same proportion, so they drop out. How dark this pen is on this
 * paper is measured rather than assumed, so pencil, pale blue ink and grey paper work without touching
 * a setting, and coverage runs from paper to that darkness, so a stroke comes out as wide as it was
 * written: nothing is thickened, joined up or drawn in.
 *
 * What clearly isn't handwriting is dropped: specks, ruled lines that run across the page, and the
 * bands a hard shadow or the paper's edge leaves. A signature that touches one of those is looked at
 * again with a higher bar, which the paler line or edge falls under and the ink doesn't.
 */
object SignatureCleaner {

    fun read(image: GrayImage): InkReading {
        val width = image.width
        val height = image.height
        val radius = windowRadius(width, height)
        val gray = FloatArray(image.pixels.size) { image.pixels[it].toFloat() }
        val counts = IntArray(BINS + 1)
        val depth = paperDepth(gray, width, height, radius, counts)
        val grain = quantile(counts, gray.size * 0.5) * MEDIAN_TO_SIGMA
        val least = max(LEAST_DEPTH, GRAIN_SIGMAS * grain)
        return findWriting(depth, width, height, radius, least)
    }

    /** [inkStrength] runs from 0 (only firm strokes) to 1 (the faintest ones too). */
    fun clean(reading: InkReading, inkStrength: Float): InkMask {
        val width = reading.width
        val height = reading.height
        val coverage = ByteArray(width * height)
        val mask = InkMask(width, height, coverage)
        if (reading.full <= 0f) return mask
        val strength = inkStrength.coerceIn(0f, 1f)
        val low = max(reading.floor, reading.full * (0.45f - 0.4f * strength))
        val high = max(low + MIN_RAMP, reading.full * (1.05f - 0.6f * strength))
        for (i in coverage.indices) {
            val depth = reading.depth[i]
            if (depth > low && besideWriting(reading.writing, i, width, height)) {
                coverage[i] = (((depth - low) / (high - low)).coerceAtMost(1f) * 255f + 0.5f).toInt().toByte()
            }
        }
        dropFaint(mask)
        return mask
    }

    /** How much darker than its paper each pixel is, 0 to 1. [counts] gets how far pixels lie from their paper, for the grain. */
    private fun paperDepth(gray: FloatArray, width: Int, height: Int, radius: Int, counts: IntArray): FloatArray {
        val first = Grid.boxMean(gray, width, height, radius)
        // The first average has ink in it. The second is of paper only.
        val isPaper = FloatArray(gray.size) { if (gray[it] >= first[it] * PAPER_FROM) 1f else 0f }
        val share = Grid.boxMean(isPaper, width, height, radius)
        for (i in gray.indices) isPaper[i] *= gray[i]
        val light = Grid.boxMean(isPaper, width, height, radius)
        for (i in gray.indices) {
            val paper = max(1f, if (share[i] > MIN_PAPER_SHARE) light[i] / share[i] else first[i])
            val depth = 1f - gray[i] / paper
            counts[min(BINS, (abs(depth) * BINS).roundToInt())]++
            gray[i] = max(0f, depth)
        }
        return gray
    }

    private fun findWriting(depth: FloatArray, width: Int, height: Int, radius: Int, least: Float): InkReading {
        val size = width * height
        val state = ByteArray(size)
        val stack = IntArray(size)
        val members = IntArray(size)
        val speck = max(MIN_SPECK_AREA, (size / SPECK_AREA_DIVISOR).toInt())
        var level = least
        var split = 0f
        var kept = 0
        var left = 0
        for (i in 0 until size) if (depth[i] > level) { state[i] = TODO; left++ }
        var round = 0
        while (round < MAX_LEVELS && left > 0 && level <= HIGHEST_LEVEL) {
            val next = level * LEVEL_STEP
            var found = 0
            left = 0
            for (start in 0 until size) {
                if (state[start] != TODO) continue
                val shape = flood(start, width, height, stack, members) { index ->
                    (state[index] == TODO).also { if (it) state[index] = SEEN }
                }
                val dirt = shape.area < speck
                val writing = !dirt && !shape.isLineOrEdge(width, height, radius)
                if (writing) found += shape.area
                for (m in 0 until shape.area) {
                    val index = members[m]
                    state[index] = when {
                        writing -> WRITING
                        !dirt && depth[index] > next -> LATER.also { left++ }
                        else -> 0
                    }
                }
            }
            kept += found
            if (round > 0 && found > kept * SPLIT_SHARE) split = level
            for (i in 0 until size) if (state[i] == LATER) state[i] = TODO
            level = next
            round++
        }
        val counts = IntArray(BINS + 1)
        for (i in 0 until size) {
            if (state[i] == WRITING) counts[min(BINS, (depth[i] * BINS).roundToInt())]++ else state[i] = 0
        }
        for (i in 0 until size) if (state[i] == WRITING) state[i] = 1
        val full = if (kept == 0) 0f else quantile(counts, kept * FULL_INK_SHARE)
        return InkReading(width, height, depth, state, floor = max(least * 0.8f, split), full = full)
    }

    private fun quantile(counts: IntArray, wanted: Double): Float {
        var sum = 0L
        for (i in counts.indices) {
            sum += counts[i]
            if (sum >= wanted) return i / BINS.toFloat()
        }
        return 1f
    }

    private fun besideWriting(writing: ByteArray, index: Int, width: Int, height: Int): Boolean {
        if (writing[index].toInt() != 0) return true
        val x = index % width
        val y = index / width
        for (ny in max(0, y - 1)..min(height - 1, y + 1)) {
            for (nx in max(0, x - 1)..min(width - 1, x + 1)) if (writing[ny * width + nx].toInt() != 0) return true
        }
        return false
    }

    /** Marks that never get even half dark are stains, not strokes. */
    private fun dropFaint(mask: InkMask) {
        val coverage = mask.coverage
        val seen = BooleanArray(coverage.size)
        val stack = IntArray(coverage.size)
        val members = IntArray(coverage.size)
        val few = max(MIN_SPECK_AREA, (coverage.size / (SPECK_AREA_DIVISOR * 2)).toInt())
        for (start in coverage.indices) {
            if (seen[start] || coverage[start].toInt() == 0) continue
            val shape = flood(start, mask.width, mask.height, stack, members) { index ->
                (!seen[index] && coverage[index].toInt() != 0).also { if (it) seen[index] = true }
            }
            var darkest = 0
            for (m in 0 until shape.area) darkest = max(darkest, coverage[members[m]].toInt() and 0xFF)
            if (darkest < 128 || shape.area < few) for (m in 0 until shape.area) coverage[members[m]] = 0
        }
    }

    /** Everything joined to [start], put in [members]. [take] says whether a pixel belongs, and marks it so it's taken once. */
    private inline fun flood(start: Int, width: Int, height: Int, stack: IntArray, members: IntArray, take: (Int) -> Boolean): Shape {
        var depth = 0
        var area = 0
        var minX = width
        var minY = height
        var maxX = -1
        var maxY = -1
        take(start)
        stack[depth++] = start
        while (depth > 0) {
            val index = stack[--depth]
            members[area++] = index
            val x = index % width
            val y = index / width
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
            for (ny in max(0, y - 1)..min(height - 1, y + 1)) {
                for (nx in max(0, x - 1)..min(width - 1, x + 1)) {
                    val neighbour = ny * width + nx
                    if (take(neighbour)) stack[depth++] = neighbour
                }
            }
        }
        return Shape(area, minX, minY, maxX, maxY)
    }

    /** The box around all solid-enough ink, plus a margin; null if there is no ink. */
    fun findInkBounds(mask: InkMask, marginFraction: Float = MARGIN_FRACTION): InkBounds? {
        var minX = mask.width
        var minY = mask.height
        var maxX = -1
        var maxY = -1
        for (y in 0 until mask.height) {
            for (x in 0 until mask.width) {
                if (mask.at(x, y) >= BOUNDS_MIN_COVERAGE) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < 0) return null
        val margin = max(MIN_MARGIN_PX, (max(maxX - minX + 1, maxY - minY + 1) * marginFraction).roundToInt())
        return InkBounds(
            left = max(0, minX - margin),
            top = max(0, minY - margin),
            right = min(mask.width, maxX + 1 + margin),
            bottom = min(mask.height, maxY + 1 + margin),
        )
    }

    private class Shape(val area: Int, val minX: Int, val minY: Int, val maxX: Int, val maxY: Int) {
        val boxWidth get() = maxX - minX + 1
        val boxHeight get() = maxY - minY + 1

        fun isLineOrEdge(imageWidth: Int, imageHeight: Int, radius: Int): Boolean {
            // Ruled lines: long and thin, running most of the way across or down the page.
            val horizontalRule = boxWidth >= imageWidth * RULE_SPAN && boxHeight <= max(3f, imageHeight * RULE_THICKNESS)
            val verticalRule = boxHeight >= imageHeight * RULE_SPAN && boxWidth <= max(3f, imageWidth * RULE_THICKNESS)
            if (horizontalRule || verticalRule) return true

            // A hard shadow or the paper's edge crossing the whole photo leaves a band about one
            // window wide. A signature touching that band makes the component much wider, so it's kept.
            val spansTopToBottom = minY == 0 && maxY == imageHeight - 1 && boxWidth <= radius * EDGE_BAND_WINDOWS
            val spansSideToSide = minX == 0 && maxX == imageWidth - 1 && boxHeight <= radius * EDGE_BAND_WINDOWS
            if (spansTopToBottom || spansSideToSide) return true

            // Diagonal edges from the border: large but mostly empty inside their box.
            val touchesBorder = minX == 0 || minY == 0 || maxX == imageWidth - 1 || maxY == imageHeight - 1
            val large = boxWidth >= imageWidth * EDGE_SPAN || boxHeight >= imageHeight * EDGE_SPAN
            val fill = area.toFloat() / (boxWidth.toLong() * boxHeight)
            return touchesBorder && large && fill < EDGE_FILL
        }
    }

    internal fun windowRadius(width: Int, height: Int): Int = max(MIN_WINDOW_RADIUS, max(width, height) / WINDOW_DIVISOR)

    private const val MIN_WINDOW_RADIUS = 8
    private const val WINDOW_DIVISOR = 24

    private const val BINS = 1024

    /** Pixels at least this bright, against the average around them, are paper. */
    private const val PAPER_FROM = 0.93f
    private const val MIN_PAPER_SHARE = 0.05f

    /** Ink must be this much darker than its paper, and this many times the paper's own grain. */
    private const val LEAST_DEPTH = 0.045f
    private const val GRAIN_SIGMAS = 4.5f
    private const val MEDIAN_TO_SIGMA = 1.4826f

    private const val MAX_LEVELS = 10
    private const val LEVEL_STEP = 1.45f
    private const val HIGHEST_LEVEL = 0.75f
    private const val SPLIT_SHARE = 0.2f

    /** Nine tenths of the writing is lighter than this: the darkness of a solid stroke. */
    private const val FULL_INK_SHARE = 0.9
    private const val MIN_RAMP = 0.03f

    private const val TODO: Byte = 1
    private const val WRITING: Byte = 2
    private const val LATER: Byte = 3
    private const val SEEN: Byte = 4

    private const val MIN_SPECK_AREA = 6
    private const val SPECK_AREA_DIVISOR = 100_000L
    private const val RULE_SPAN = 0.8f
    private const val RULE_THICKNESS = 0.03f
    private const val EDGE_BAND_WINDOWS = 3
    private const val EDGE_SPAN = 0.6f
    private const val EDGE_FILL = 0.3f

    private const val BOUNDS_MIN_COVERAGE = 64
    private const val MARGIN_FRACTION = 0.08f
    private const val MIN_MARGIN_PX = 6
}

object SignatureRenderer {

    /**
     * ARGB pixels for [crop] of [mask]. Transparent output is black ink whose alpha is the
     * coverage, so bare paper has alpha 0. White output blends the ink onto opaque white.
     */
    fun toArgb(mask: InkMask, crop: InkBounds, transparent: Boolean): IntArray {
        require(crop.right <= mask.width && crop.bottom <= mask.height) { "Crop $crop is outside the ${mask.width}x${mask.height} mask" }
        val pixels = IntArray(crop.width * crop.height)
        var i = 0
        for (y in crop.top until crop.bottom) {
            for (x in crop.left until crop.right) {
                val coverage = mask.at(x, y)
                pixels[i++] = if (transparent) {
                    coverage shl 24
                } else {
                    val shade = 255 - coverage
                    (0xFF shl 24) or (shade shl 16) or (shade shl 8) or shade
                }
            }
        }
        return pixels
    }
}
