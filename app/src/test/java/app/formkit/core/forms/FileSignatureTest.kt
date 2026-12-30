package app.formkit.core.forms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** A file's name can say anything; its first bytes can't. */
class FileSignatureTest {

    @get:Rule val folder = TemporaryFolder()

    private fun file(name: String, vararg bytes: Int): File = folder.newFile(name).also { it.writeBytes(ByteArray(bytes.size) { i -> bytes[i].toByte() }) }
    private fun file(name: String, text: String): File = file(name, *text.map { it.code }.toIntArray())

    @Test
    fun `types come from the bytes and not the name`() {
        assertEquals(FileType.Png, FileSignature.typeOf(file("photo.jpg", 0x89, 0x50, 0x4E, 0x47, 0x0D)))
        assertEquals(FileType.Jpeg, FileSignature.typeOf(file("photo.png", 0xFF, 0xD8, 0xFF, 0xE0)))
        assertEquals(FileType.Webp, FileSignature.typeOf(file("a.jpg", "RIFF....WEBPVP8 ")))
        assertEquals(FileType.Heic, FileSignature.typeOf(file("b.jpg", "....ftypheic")))
        assertEquals(FileType.Gif, FileSignature.typeOf(file("c.jpg", "GIF89a")))
        assertEquals(FileType.Pdf, FileSignature.typeOf(file("d.jpg", "%PDF-1.7")))
        assertEquals(FileType.Other, FileSignature.typeOf(file("e.jpg", "<html>")))
        assertEquals(FileType.Other, FileSignature.typeOf(file("empty.jpg", "")))
    }

    @Test
    fun `a photo cut short is noticed even when its thumbnail is whole`() {
        // Start, an APP1 block holding a thumbnail with its own end marker, then the picture.
        val head = intArrayOf(0xFF, 0xD8, 0xFF, 0xE1, 0x00, 0x06, 0xFF, 0xD8, 0xFF, 0xD9, 0xFF, 0xDA, 0x00, 0x02, 1, 2, 3)
        assertFalse(FileSignature.jpegIsWhole(file("cut.jpg", *head)))
        assertTrue(FileSignature.jpegIsWhole(file("whole.jpg", *head, 0xFF, 0xD9)))
        assertTrue("extra bytes after the end are harmless", FileSignature.jpegIsWhole(file("tail.jpg", *head, 0xFF, 0xD9, 0, 0)))
    }
}
