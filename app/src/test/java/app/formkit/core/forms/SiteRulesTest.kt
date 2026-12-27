package app.formkit.core.forms

import app.formkit.core.imaging.PixelSize
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The website checks files against its own copy of the rules. A wrong number in either costs someone their application. */
class SiteRulesTest {

    private val site = Json.parseToJsonElement(File("../docs/site/rules.json").readText()).jsonObject
    private val exams = site.getValue("exams").jsonArray.map { it.jsonObject }

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content
    private fun JsonElement?.pixels(): PixelSize? = (this as? JsonArray)?.let { PixelSize(it[0].jsonPrimitive.int, it[1].jsonPrimitive.int) }

    @Test
    fun `the website and the app have the same rules`() {
        assertEquals(ExamForm.entries.map { it.id }.toSet(), exams.map { it.text("app") }.toSet())
        for (exam in exams) {
            val form = ExamForm.byId(exam.text("app"))!!
            assertEquals(exam.text("id"), !form.files.any { it.kind == FileKind.Photo }, exam.text("live") == "only")
            assertTrue(form.livePhoto)
            val (documents, pictures) = site.getValue("files").jsonObject.getValue(exam.text("files")).jsonArray.map { it.jsonObject }
                .partition { it.text("id") == "documents" }
            assertEquals(form.files.map { it.id }, pictures.map { "${form.id}/${it.text("id")}" })
            form.files.zip(pictures).forEach { (app, web) ->
                val px = web["px"] as? JsonObject
                assertEquals(app.id, listOf(app.minKb, app.maxKb), web.getValue("kb").jsonArray.map { it.jsonPrimitive.int })
                assertEquals(app.id, app.minSize, px?.get("min").pixels())
                assertEquals(app.id, app.maxSize, px?.get("max").pixels())
                if (px != null) assertEquals(app.id, app.size, px["make"].pixels())
                assertEquals(app.id, app.sizeIsPreferred, px?.get("preferred")?.jsonPrimitive?.boolean ?: false)
                assertEquals(app.id, "jpg", web.text("format"))
            }
            val limits = documents.singleOrNull()?.getValue("kb")?.jsonArray?.map { if (it is JsonNull) null else it.jsonPrimitive.int }
            assertEquals(form.id, form.documents?.let { listOf(it.minKb, it.maxKb) }, limits)
        }
    }

    @Test
    fun `every exam links to its official notice`() {
        val official = listOf(".gov.in", ".nic.in", "ibps.in", "sbi.bank.in")
        for (exam in exams) {
            val notice = exam.getValue("notice").jsonObject
            val host = java.net.URI(notice.text("url")).host
            assertTrue("${exam.text("id")}: $host", official.any { host.endsWith(it) })
            assertTrue(exam.text("id"), notice.text("date").startsWith("20") && notice.text("title").isNotBlank())
        }
    }
}
