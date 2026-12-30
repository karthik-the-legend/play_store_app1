package app.formkit.integrity

import app.formkit.core.forms.ExamForm
import app.formkit.core.forms.FormCheck
import app.formkit.core.forms.Verdict
import app.formkit.core.forms.saveName
import app.formkit.core.imaging.OutputFormat
import app.formkit.core.imaging.PixelSize
import app.formkit.core.storage.takeWhole
import app.formkit.feature.pdf.common.PdfNames
import app.formkit.feature.resize.exportFileName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NamesTest {

    @Test
    fun `Hindi names keep their vowel signs`() {
        assertEquals("हिन्दी_फोटो_48KB.jpg", exportFileName("हिन्दी फोटो.HEIC", 48_213, OutputFormat.Jpeg))
        assertEquals("अंकपत्र (2)", PdfNames.baseName("अंकपत्र (2).pdf"))
    }

    @Test
    fun `long names are cut between letters, never through one`() {
        assertEquals("a", "a😀b".takeWhole(2))
        // कि is one letter written as two characters.
        assertEquals("क", "ककि".takeWhole(2))
        assertEquals("short", "short".takeWhole(9))
        val name = exportFileName("प्रमाणपत्र ".repeat(20) + ".jpg", 5_000, OutputFormat.Jpeg)
        assertTrue(name, name.toByteArray().size < 255)
    }

    @Test
    fun `a file whose name the notice gives is saved under that name`() {
        val photo = ExamForm.fileById("upsc/photo")
        assertEquals("photo.jpg", photo.saveName(OutputFormat.Jpeg))
        assertNull(photo.saveName(OutputFormat.Png))
        assertNull(ExamForm.fileById("ibps/photo").saveName(OutputFormat.Jpeg))

        val size = PixelSize(600, 600)
        assertEquals(Verdict.Pass, FormCheck.of(photo!!, 60_000, size, true, name = "Photo.JPG").name)
        val wrong = FormCheck.of(photo, 60_000, size, true, name = "IMG_1.jpg")
        assertEquals(Verdict.Close, wrong.name)
        assertFalse(wrong.passes)
        assertTrue(FormCheck.of(photo, 60_000, size, true).passes)
    }
}
