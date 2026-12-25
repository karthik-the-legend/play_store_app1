package app.formkit.core.imaging

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class JpegPaddingTest {

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    private val jfif = bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x10) + "JFIF\u0000".encodeToByteArray() + ByteArray(9)
    private val picture = bytes(0xFF, 0xDB, 0x00, 0x04, 1, 2, 0xFF, 0xD9)
    private val jpeg = jfif + picture

    /** Walks the blocks like a decoder does, dropping comments. */
    private fun withoutComments(data: ByteArray): ByteArray {
        var out = data.copyOfRange(0, 2)
        var at = 2
        while ((data[at + 1].toInt() and 0xFF) in listOf(0xE0, 0xFE)) {
            assertEquals(0xFF, data[at].toInt() and 0xFF)
            val length = ((data[at + 2].toInt() and 0xFF) shl 8) or (data[at + 3].toInt() and 0xFF)
            if ((data[at + 1].toInt() and 0xFF) == 0xE0) out += data.copyOfRange(at, at + 2 + length)
            at += 2 + length
        }
        return out + data.copyOfRange(at, data.size)
    }

    @Test
    fun `reaches the minimum without changing the picture`() {
        for (minimum in listOf(100L, 10_240L, 30_720L, 65_600L, 200_000L)) {
            val padded = JpegPadding.padTo(jpeg, minimum)!!
            assertTrue("$minimum", padded.size >= minimum && padded.size < minimum + 4)
            assertArrayEquals(jpeg, withoutComments(padded))
        }
    }

    @Test
    fun `the JFIF header stays first`() {
        assertArrayEquals(jfif, JpegPadding.padTo(jpeg, 500)!!.copyOf(jfif.size))
    }

    @Test
    fun `works without a JFIF header`() {
        val bare = bytes(0xFF, 0xD8) + picture
        assertArrayEquals(bare, withoutComments(JpegPadding.padTo(bare, 500)!!))
    }

    @Test
    fun `leaves big enough files and other formats alone`() {
        assertSame(jpeg, JpegPadding.padTo(jpeg, 10))
        assertNull(JpegPadding.padTo(bytes(0x89, 'P'.code, 'N'.code, 'G'.code, 0), 500))
        assertNotNull(JpegPadding.padTo(jpeg, jpeg.size + 1L))
    }
}
