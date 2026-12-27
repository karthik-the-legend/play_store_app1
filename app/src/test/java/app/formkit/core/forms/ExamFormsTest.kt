package app.formkit.core.forms

import app.formkit.core.imaging.OptionsValidation
import app.formkit.core.imaging.PixelSize
import app.formkit.feature.passport.PassportOptions
import app.formkit.feature.resize.ResizeOptions
import app.formkit.feature.signature.SignatureOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamFormsTest {

    private val files = ExamForm.entries.flatMap { it.files }

    @Test
    fun `every file id is unique and found again`() {
        assertEquals(files.size, files.map { it.id }.toSet().size)
        files.forEach { assertEquals(it, ExamForm.fileById(it.id)) }
        ExamForm.entries.forEach { assertEquals(it, ExamForm.byId(it.id)) }
        assertNull(ExamForm.fileById(null))
        assertNull(ExamForm.fileById("gone/photo"))
    }

    @Test
    fun `every tool starts with settings that satisfy the form`() {
        for (file in files) {
            val targets = listOf(
                ResizeOptions.forForm(file).validate(),
                SignatureOptions.forForm(file).validate(),
                PassportOptions.forForm(file).validate(),
            ).map { (it as OptionsValidation.Valid).target }
            for (target in targets) {
                assertEquals(file.id, file.maxKb * 1000L, target.maxBytes)
                assertEquals(file.id, file.minKb * 1024L, target.minBytes)
                val size = target.exactSize ?: file.size ?: PixelSize(300, 300)
                for (bytes in listOf(target.minBytes!!, target.maxBytes)) {
                    assertTrue(file.id, FormCheck.of(file, bytes, size, isJpeg = true).passes)
                }
            }
        }
    }

    @Test
    fun `sizes that only some sites accept are flagged, not passed`() {
        assertEquals(Verdict.Fail, FormCheck.sizeVerdict(9_999, 10, 20))
        assertEquals(Verdict.Close, FormCheck.sizeVerdict(10_100, 10, 20))
        assertEquals(Verdict.Pass, FormCheck.sizeVerdict(10_240, 10, 20))
        assertEquals(Verdict.Pass, FormCheck.sizeVerdict(20_000, 10, 20))
        assertEquals(Verdict.Close, FormCheck.sizeVerdict(20_400, 10, 20))
        assertEquals(Verdict.Fail, FormCheck.sizeVerdict(20_481, 10, 20))
    }

    @Test
    fun `dimensions follow what each form accepts`() {
        fun dimensions(id: String, width: Int, height: Int) =
            FormCheck.of(ExamForm.fileById(id)!!, 40_000, PixelSize(width, height), isJpeg = true).dimensions

        assertEquals(Verdict.Pass, dimensions("ibps/photo", 200, 230))
        assertEquals("only preferred by banks", Verdict.Close, dimensions("ibps/photo", 413, 531))
        assertEquals(Verdict.Pass, dimensions("rrb/signature", 140, 60))
        assertEquals(Verdict.Fail, dimensions("rrb/signature", 139, 60))
        assertEquals(Verdict.Pass, dimensions("upsc/signature", 500, 500))
        assertEquals(Verdict.Fail, dimensions("upsc/signature", 501, 500))
        assertNull("the notice gives no pixel size", dimensions("upsc/photo", 1200, 900))
        assertNull(dimensions("neet/photo", 50, 50))
    }

    @Test
    fun `a PNG never passes`() {
        val rules = ExamForm.fileById("ibps/photo")!!
        assertTrue(FormCheck.of(rules, 40_000, PixelSize(200, 230), isJpeg = false).fails)
    }
}
