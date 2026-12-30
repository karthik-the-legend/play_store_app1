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
    fun `the exam list counts the same files as the exam screen`() {
        assertEquals(mapOf("ibps" to 5, "sbi" to 4, "ssc" to 1, "rrb" to 1, "upsc" to 2, "neet" to 5), ExamForm.entries.associate { it.id to it.needed.size })
    }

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
    fun `a size the notice only prefers is never an issue`() {
        val check = FormCheck.of(ExamForm.fileById("ibps/photo")!!, 40_000, PixelSize(413, 531), isJpeg = true)
        assertTrue(check.passes)
        assertEquals(0, check.issues)
        val bad = FormCheck.of(ExamForm.fileById("rrb/signature")!!, 90_000, PixelSize(100, 40), isJpeg = false)
        assertEquals(3, bad.issues)
    }

    @Test
    fun `every limit is right one byte below, at, and one byte above`() {
        val limits = files.map { Triple(it.id, it.minKb, it.maxKb) } +
            ExamForm.entries.flatMap { it.documents }.filter { it.minKb != null }.map { Triple(it.id, it.minKb!!, it.maxKb) }
        for ((id, min, max) in limits) {
            fun verdict(bytes: Long) = FormCheck.sizeVerdict(bytes, min, max)
            // Below 1000-byte KB: refused everywhere. From 1024-byte KB: accepted everywhere.
            assertEquals(id, listOf(Verdict.Fail, Verdict.Close), listOf(verdict(min * 1000L - 1), verdict(min * 1000L)))
            assertEquals(id, listOf(Verdict.Close, Verdict.Pass, Verdict.Pass), listOf(verdict(min * 1024L - 1), verdict(min * 1024L), verdict(min * 1024L + 1)))
            assertEquals(id, listOf(Verdict.Pass, Verdict.Pass, Verdict.Close), listOf(verdict(max * 1000L - 1), verdict(max * 1000L), verdict(max * 1000L + 1)))
            assertEquals(id, listOf(Verdict.Close, Verdict.Fail), listOf(verdict(max * 1024L), verdict(max * 1024L + 1)))
        }
    }

    @Test
    fun `certificates are found by id and checked as PDFs`() {
        ExamForm.entries.flatMap { form -> form.documents.map { form to it } }.forEach { (form, documents) ->
            assertEquals(documents, ExamForm.documentsById(documents.id))
            assertEquals(form, ExamForm.ofFile(documents.id))
            assertTrue(FormCheck.of(documents, documents.maxKb * 1000L, isPdf = true).passes)
            assertTrue(FormCheck.of(documents, documents.maxKb * 1000L, isPdf = false).fails)
        }
    }

    @Test
    fun `an extra certificate has the same limits and is never required`() {
        val extra = ExamForm.documentsById("ibps/documents#3")!!
        assertEquals(500, extra.maxKb)
        assertEquals("certificate-3", extra.fileName)
        assertTrue(!extra.required && extra.a4)
        assertEquals(ExamForm.Ibps, ExamForm.ofFile(extra.id))
        assertNull(ExamForm.documentsById("ibps/documents#x"))
        assertNull(ExamForm.documentsById("gone/documents#2"))
    }

    @Test
    fun `pages and hidden turns count`() {
        val certificate = ExamForm.documentsById("ibps/documents")!!
        assertTrue(FormCheck.of(certificate, 90_000, isPdf = true, a4 = true).passes)
        assertTrue(FormCheck.of(certificate, 90_000, isPdf = true, a4 = false).fails)
        assertNull("the railway asks for no page size", FormCheck.of(ExamForm.documentsById("rrb/documents")!!, 90_000, isPdf = true, a4 = false).pages)
        val turned = FormCheck.of(ExamForm.fileById("ibps/photo")!!, 40_000, PixelSize(200, 230), isJpeg = true, sideways = true)
        assertTrue(!turned.passes && !turned.fails)
    }

    @Test
    fun `search finds a notice by its names and number`() {
        fun find(query: String) = ExamNotice.all.filter { it.matches(query) }.map { it.id }
        assertEquals(listOf("ssc-cgl-2026"), find("CGL"))
        assertEquals(listOf("rrb-ntpc-2026"), find("cen 06/2026"))
        assertEquals(listOf("ssc-je-2026"), find("junior  engineer"))
        assertTrue(find("gate").isEmpty())
    }

    @Test
    fun `a PNG never passes`() {
        val rules = ExamForm.fileById("ibps/photo")!!
        assertTrue(FormCheck.of(rules, 40_000, PixelSize(200, 230), isJpeg = false).fails)
    }
}
