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

    private fun JsonObject.looks(key: String) = getValue(key).jsonArray.map { it.jsonPrimitive.content }

    @Test
    fun `the website and the app have the same rules`() {
        assertEquals(ExamForm.entries.map { it.id }.toSet(), exams.map { it.text("app") }.toSet())
        for (exam in exams) {
            val form = ExamForm.byId(exam.text("app"))!!
            assertEquals(exam.text("id"), !form.files.any { it.kind == FileKind.Photo }, exam.text("live") == "only")
            assertTrue(form.livePhoto)
            val (documents, pictures) = site.getValue("files").jsonObject.getValue(exam.text("files")).jsonArray.map { it.jsonObject }
                .partition { it.text("format") == "pdf" }
            assertEquals(form.files.map { it.id }, pictures.map { "${form.id}/${it.text("id")}" })
            form.files.zip(pictures).forEach { (app, web) ->
                val px = web["px"] as? JsonObject
                assertEquals(app.id, listOf(app.minKb, app.maxKb), web.getValue("kb").jsonArray.map { it.jsonPrimitive.int })
                assertEquals(app.id, app.minSize, px?.get("min").pixels())
                assertEquals(app.id, app.maxSize, px?.get("max").pixels())
                if (px != null) assertEquals(app.id, app.size, px["make"].pixels())
                assertEquals(app.id, app.sizeIsPreferred, px?.get("preferred")?.jsonPrimitive?.boolean ?: false)
                assertEquals(app.id, "jpg", web.text("format"))
                assertEquals(app.id, app.must.map { it.site }, web.looks("must"))
                assertEquals(app.id, app.should.map { it.site }, web.looks("should"))
                assertEquals(app.id, app.named, web["named"]?.jsonPrimitive?.content)
                assertEquals(app.id, app.note != null, "note" in web)
            }
            assertEquals(form.documents.map { it.id }, documents.map { "${form.id}/${it.text("id")}" })
            form.documents.zip(documents).forEach { (app, web) ->
                assertEquals(app.id, listOf(app.minKb, app.maxKb), web.getValue("kb").jsonArray.map { if (it is JsonNull) null else it.jsonPrimitive.int })
                assertEquals(app.id, app.required, web.text("need") == "all")
                assertEquals(app.id, app.a4, web["page"]?.jsonPrimitive?.content == "a4")
                assertEquals(app.id, app.must.map { it.site }, web.looks("must"))
            }
        }
    }

    @Test
    fun `both say when the rules were last checked`() = assertEquals(ExamForm.CHECKED, site.text("checked"))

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

    @Test
    fun `both list the same notices`() {
        assertEquals(exams.map { it.text("id") }, ExamNotice.all.map { it.id })
        fun JsonObject.maybe(key: String) = getValue(key).let { if (it is JsonNull) null else it.jsonPrimitive.content }
        ExamNotice.all.zip(exams).forEach { (app, web) ->
            val notice = web.getValue("notice").jsonObject
            val verified = web.getValue("verified").jsonObject
            assertEquals(app.id, web.text("app"), app.form.id)
            assertEquals(app.id, listOf(web.text("name"), web.text("find")), listOf(app.name, app.find))
            assertEquals(app.id, listOf(notice.maybe("number"), notice.text("title"), notice.text("date"), notice.text("url")), listOf(app.number, app.title, app.date, app.url))
            assertEquals(app.id, verified.maybe("confirmed"), app.confirmed)
            assertEquals(app.id, ExamForm.CHECKED, verified.text("read"))
            assertEquals(app.id, "notes" in web, app.twoSignatureSizes)
        }
    }

    @Test
    fun `the words for what to check by eye are the same`() {
        val words = Json.parseToJsonElement(File("../docs/site/en.json").readText()).jsonObject
        val app = Regex("<string name=\"(look|note)_(\\w+)\">(.*)</string>").findAll(File("src/main/res/values/strings.xml").readText())
            .associate { "${it.groupValues[1]}_${it.groupValues[2]}" to it.groupValues[3].replace("\\'", "’").replace("&amp;", "&") }
        fun check(prefix: String, list: JsonObject) = list.forEach { (key, value) ->
            val name = "${prefix}_" + key.replace(Regex("[A-Z]")) { "_" + it.value.lowercase() }
            assertEquals(name, value.jsonPrimitive.content, app[name])
        }
        check("look", words.getValue("eyes").jsonObject)
        check("note", words.getValue("notes").jsonObject)
        assertEquals(words.getValue("eyes").jsonObject.keys, Look.entries.map { it.site }.toSet())
    }
}
