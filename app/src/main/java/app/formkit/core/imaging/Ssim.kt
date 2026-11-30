package app.formkit.core.imaging

import app.formkit.core.imaging.passport.Grid

/**
 * Structural similarity (Wang, Bovik, Sheikh and Simoncelli, 2004) between two brightness images of
 * the same size: 1 for identical, lower as blur, blocks and ringing set in. Local means, variances and
 * covariance are taken over [WINDOW_RADIUS]-pixel box windows, a cheap stand-in for the paper's
 * Gaussian that ranks encodings the same way.
 */
object Ssim {

    /** Mean SSIM of [a] and [b], each [width] × [height] brightness values from 0 to 255. */
    fun mean(a: FloatArray, b: FloatArray, width: Int, height: Int): Double {
        require(a.size == width * height && b.size == a.size) { "Both images must be ${width}x$height" }
        val r = WINDOW_RADIUS
        val meanA = Grid.boxMean(a, width, height, r)
        val meanB = Grid.boxMean(b, width, height, r)
        val meanAA = Grid.boxMean(FloatArray(a.size) { a[it] * a[it] }, width, height, r)
        val meanBB = Grid.boxMean(FloatArray(b.size) { b[it] * b[it] }, width, height, r)
        val meanAB = Grid.boxMean(FloatArray(a.size) { a[it] * b[it] }, width, height, r)
        var sum = 0.0
        for (i in a.indices) {
            val ma = meanA[i].toDouble()
            val mb = meanB[i].toDouble()
            val va = meanAA[i] - ma * ma
            val vb = meanBB[i] - mb * mb
            val cov = meanAB[i] - ma * mb
            sum += ((2 * ma * mb + C1) * (2 * cov + C2)) / ((ma * ma + mb * mb + C1) * (va + vb + C2))
        }
        return sum / a.size
    }

    private const val WINDOW_RADIUS = 3
    private const val C1 = (0.01 * 255) * (0.01 * 255)
    private const val C2 = (0.03 * 255) * (0.03 * 255)
}
