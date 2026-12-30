package app.formkit.core.imaging.passport

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.random.Random

/** A dark head on a wall with thin hairs standing out from it, and the outline a model gives: the head without the hairs. */
class HairEdgesTest {

    private class Scene(val size: Int = 240, wall: (x: Int, y: Int) -> Int) {
        val hair = BooleanArray(size * size)
        val outline = FloatArray(size * size)
        val argb = IntArray(size * size)

        init {
            val random = Random(5)
            for (y in 0 until size) for (x in 0 until size) {
                val i = y * size + x
                val dx = x - size / 2
                val dy = y - size
                val head = dx * dx + dy * dy < 150 * 150
                // Hairs two pixels wide, up to seven pixels past the outline.
                hair[i] = !head && dx * dx + dy * dy < 157 * 157 && x % 12 < 2
                outline[i] = if (head) 1f else 0f
                val color = if (head || hair[i]) 0x282018 else wall(x, y)
                fun channel(shift: Int) = (((color shr shift) and 0xFF) + random.nextInt(-2, 3)).coerceIn(0, 255) shl shift
                argb[i] = (0xFF shl 24) or channel(16) or channel(8) or channel(0)
            }
        }
    }

    private fun gray(value: Int) = (value shl 16) or (value shl 8) or value

    @Test
    fun `loose hair on an even wall comes back`() {
        val scene = Scene { _, _ -> 0xE0DCD0 }
        val alpha = scene.outline.copyOf()

        assertTrue(HairEdges.restore(alpha, scene.argb, scene.size, scene.size))

        val strands = scene.hair.indices.filter { scene.hair[it] }
        val kept = strands.map { alpha[it] }.average()
        val wall = scene.hair.indices.filter { !scene.hair[it] && scene.outline[it] == 0f }.map { alpha[it] }.average()
        assertTrue("$kept of the hair kept", kept > 0.75)
        assertTrue("$wall of the wall kept", wall < 0.01)
    }

    @Test
    fun `it never takes anything from the person`() {
        // A shirt with stripes the colour of the wall.
        val scene = Scene { _, _ -> 0xE0DCD0 }
        for (y in 170 until 240) for (x in 0 until 240) if (y % 10 < 5) scene.argb[y * 240 + x] = 0xFFE0DCD0.toInt()
        val alpha = scene.outline.copyOf()

        HairEdges.restore(alpha, scene.argb, scene.size, scene.size)

        assertTrue(alpha.indices.all { alpha[it] >= scene.outline[it] })
    }

    @Test
    fun `a shadow on the wall is not hair`() {
        val scene = Scene { x, _ -> gray((225 - 60 * max(0, x - 60) / 180).coerceIn(0, 255)) }
        val alpha = scene.outline.copyOf()

        HairEdges.restore(alpha, scene.argb, scene.size, scene.size)

        val wall = scene.hair.indices.filter { !scene.hair[it] && scene.outline[it] == 0f }.map { alpha[it] }.average()
        assertTrue("$wall of the shadow kept", wall < 0.02)
    }

    @Test
    fun `a busy background leaves the outline exactly as it was`() {
        val random = Random(9)
        val blocks = IntArray(400) { random.nextInt(0x1000000) }
        val scene = Scene { x, y -> blocks[y / 12 * 20 + x / 12] }
        val alpha = scene.outline.copyOf()

        assertFalse(HairEdges.restore(alpha, scene.argb, scene.size, scene.size))
        assertArrayEquals(scene.outline, alpha, 0f)
    }
}
