package app.formkit.core.imaging

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class SsimTest {

    @Test
    fun `an image matches itself exactly`() {
        val image = pattern(64, 48)

        assertEquals(1.0, Ssim.mean(image, image.copyOf(), 64, 48), 1e-9)
    }

    @Test
    fun `noise and blur both score lower, and more noise lower still`() {
        val image = pattern(64, 48)
        val random = Random(7)
        val lightNoise = FloatArray(image.size) { (image[it] + random.nextFloat() * 10 - 5).coerceIn(0f, 255f) }
        val heavyNoise = FloatArray(image.size) { (image[it] + random.nextFloat() * 80 - 40).coerceIn(0f, 255f) }
        val blurred = app.formkit.core.imaging.passport.Grid.boxMean(image, 64, 48, 2)

        val light = Ssim.mean(image, lightNoise, 64, 48)
        val heavy = Ssim.mean(image, heavyNoise, 64, 48)
        val blur = Ssim.mean(image, blurred, 64, 48)

        assertTrue("light $light should beat heavy $heavy", light > heavy)
        assertTrue("light noise $light", light < 1.0)
        assertTrue("blur $blur", blur < 1.0)
    }

    /** Stripes and a gradient: detail at several scales, like text over a photo. */
    private fun pattern(width: Int, height: Int) = FloatArray(width * height) { i ->
        val x = i % width
        val y = i / width
        (if ((x / 3) % 2 == 0) 200f else 40f) * 0.6f + y * 2f
    }
}
