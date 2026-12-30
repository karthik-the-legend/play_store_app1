package app.formkit.core.imaging.passport

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Brings back the loose hair a segmentation model's outline cuts off.
 *
 * Close to the outline, a pixel's colour is compared with the person's colour and the wall's colour
 * nearby. How far it lies from the wall towards the person is how much of it is hair. Nothing is drawn
 * or guessed: a strand only comes back where the photo shows one.
 *
 * It only ever adds, never takes away, so it can't bite into a face, an ear or a shirt that matches the
 * wall. It works only against an even wall, which is what a passport photo should have. On a busy or
 * blurred background colour can't tell hair from what's behind it, and the outline is left as it was.
 */
object HairEdges {

    /**
     * Raises [alpha] (0 to 1 per pixel) where [argb] shows loose hair. Returns false, with [alpha]
     * untouched, when the background isn't even enough to tell.
     */
    fun restore(alpha: FloatArray, argb: IntArray, width: Int, height: Int): Boolean {
        require(alpha.size == width * height && argb.size == alpha.size) { "Pixel count doesn't match ${width}x$height" }
        val n = alpha.size
        val unit = max(width, height) / DESIGN_EDGE
        val reach = max(4, (30 * unit).roundToInt())
        val near = max(2, (15 * unit).roundToInt())
        val thin = max(2, (4 * unit).roundToInt())
        val wide = reach + 6

        fun box(values: FloatArray, radius: Int) = Grid.boxMean(values, width, height, radius)
        fun colours(channel: Int, weight: FloatArray, radius: Int): FloatArray {
            val shift = 16 - channel * 8
            return box(FloatArray(n) { ((argb[it] shr shift) and 0xFF) * weight[it] }, radius)
        }

        // Pixels that are surely the person, or surely wall, with a small margin from any doubt.
        val sure = box(FloatArray(n) { if (alpha[it] > 0.95f) 0f else 1f }, 2).also { for (i in it.indices) it[i] = if (it[i] < NONE) 1f else 0f }
        val wall = box(FloatArray(n) { if (alpha[it] < 0.02f) 0f else 1f }, 2).also { for (i in it.indices) it[i] = if (it[i] < NONE) 1f else 0f }
        val work = BooleanArray(n)
        box(FloatArray(n) { if (alpha[it] > 0.05f) 1f else 0f }, reach).let { band -> for (i in work.indices) work[i] = band[i] > NONE }
        val aroundThem = work.copyOf()
        box(FloatArray(n) { if (alpha[it] < 0.98f) 1f else 0f }, thin).let { rim -> for (i in work.indices) work[i] = work[i] && rim[i] > NONE }

        val few = box(sure, near)
        val many = box(sure, wide)
        val person = Array(3) { c ->
            val close = colours(c, sure, near)
            val far = colours(c, sure, wide)
            FloatArray(n) { if (few[it] > 0.02f) close[it] / few[it] else far[it] / max(TINY, many[it]) }
        }

        // The wall's colour, twice: the second time without the pixels that turned out to hold hair.
        val hair = FloatArray(n)
        val gap = FloatArray(n)
        var backdrop = emptyArray<FloatArray>()
        var free = few
        for (turn in 0..1) {
            free = box(wall, reach)
            backdrop = Array(3) { c -> colours(c, wall, reach).also { for (i in it.indices) it[i] /= max(TINY, free[i]) } }
            hair.fill(0f)
            gap.fill(0f)
            for (c in 0..2) {
                val shift = 16 - c * 8
                for (i in 0 until n) {
                    val difference = person[c][i] - backdrop[c][i]
                    gap[i] += difference * difference
                    hair[i] += (((argb[i] shr shift) and 0xFF) - backdrop[c][i]) * difference
                }
            }
            for (i in 0 until n) {
                hair[i] = (hair[i] / max(1f, gap[i])).coerceIn(0f, 1f)
                if (turn == 0 && hair[i] >= CLEARLY_HAIR) wall[i] = 0f
            }
        }

        val uneven = FloatArray(n)
        for (c in 0..2) {
            val shift = 16 - c * 8
            val squares = box(FloatArray(n) { val v = ((argb[it] shr shift) and 0xFF).toFloat(); v * v * wall[it] }, reach)
            for (i in 0 until n) uneven[i] += squares[i] / max(TINY, free[i]) - backdrop[c][i] * backdrop[c][i]
        }
        var around = 0
        var even = 0
        for (i in 0 until n) if (aroundThem[i] && alpha[i] < 0.05f) {
            around++
            if (gap[i] > MIN_GAP * MIN_GAP && uneven[i] < MAX_UNEVEN * MAX_UNEVEN * gap[i]) even++
        }
        if (around == 0 || even < around * EVEN_WALL) return false

        // A shadow on the wall is broad and hair is thin: what a small opening leaves standing isn't hair.
        val beside = box(FloatArray(n) { if (alpha[it] >= 0.3f) 1f else 0f }, 1)
        val shade = box(
            extreme(
                extreme(extreme(FloatArray(n) { if (beside[it] > NONE) 0f else hair[it] }, width, height, thin, ::min), width, height, thin, ::max),
                width, height, max(2, (6 * unit).roundToInt()), ::max,
            ),
            thin,
        )

        for (i in 0 until n) {
            if (!work[i] || many[i] < 0.004f || free[i] < 0.02f) continue
            val strand = ((hair[i] - shade[i] - CLEARLY_HAIR) / max(0.2f, 0.78f - shade[i])).coerceIn(0f, 1f)
            if (strand <= alpha[i]) continue
            val apart = max(1f, sqrt(gap[i]))
            var off = 0f
            for (c in 0..2) {
                val seen = ((argb[i] shr (16 - c * 8)) and 0xFF).toFloat()
                val miss = seen - backdrop[c][i] - hair[i] * (person[c][i] - backdrop[c][i])
                off += miss * miss
            }
            val trust = ramp((apart - 50f) / 60f) *
                (1f - ramp((sqrt(off) / apart - 0.25f) / 0.25f)) *
                (1f - ramp((sqrt(max(0f, uneven[i])) / apart - 0.08f) / 0.12f))
            alpha[i] += (strand - alpha[i]) * trust
        }
        return true
    }

    private fun ramp(value: Float) = value.coerceIn(0f, 1f)

    /** The least or the most within [radius] of each value. */
    private inline fun extreme(source: FloatArray, width: Int, height: Int, radius: Int, pick: (Float, Float) -> Float): FloatArray {
        val across = FloatArray(source.size)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                var best = source[row + x]
                for (k in max(0, x - radius)..min(width - 1, x + radius)) best = pick(best, source[row + k])
                across[row + x] = best
            }
        }
        val result = FloatArray(source.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var best = across[y * width + x]
                for (k in max(0, y - radius)..min(height - 1, y + radius)) best = pick(best, across[k * width + x])
                result[y * width + x] = best
            }
        }
        return result
    }

    /** The picture size the distances below were measured at. */
    private const val DESIGN_EDGE = 1024f
    private const val NONE = 1e-6f
    private const val TINY = 1e-4f
    private const val CLEARLY_HAIR = 0.12f

    /** The least difference in colour, 0 to 441, between person and wall that says anything. */
    private const val MIN_GAP = 50f

    /** How uneven the wall may be, as a share of that difference, and how much of the wall must be this even. */
    private const val MAX_UNEVEN = 0.08f
    private const val EVEN_WALL = 0.6f
}
