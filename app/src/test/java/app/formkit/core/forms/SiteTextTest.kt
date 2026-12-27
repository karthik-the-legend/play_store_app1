package app.formkit.core.forms

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The website's words, one file per language. A translation may change the words but never a rule. */
class SiteTextTest {

    private fun words(language: String) = Json.parseToJsonElement(File("../docs/site/$language.json").readText()).jsonObject

    private fun flat(element: JsonElement, path: String = ""): Map<String, String> = when (element) {
        is JsonObject -> element.entries.flatMap { (key, value) -> flat(value, "$path/$key").entries }.associate { it.toPair() }
        is JsonArray -> element.flatMapIndexed { i, value -> flat(value, "$path/$i").entries }.associate { it.toPair() }
        else -> mapOf(path to element.jsonPrimitive.content)
    }

    private val english = flat(words("en"))
    private val hindi = flat(words("hi")) - setOf("/needsReview", "/translationNote")

    @Test
    fun `Hindi has every string, with the same numbers and blanks`() {
        assertEquals(english.keys, hindi.keys)
        val fixed = Regex("""\{\w+\}|\d+(?:[,.]\d+)*""")
        for ((key, text) in english) {
            fun values(s: String) = fixed.findAll(s).map { it.value }.sorted().toList()
            assertEquals(key, values(text), values(hindi.getValue(key)))
        }
    }

    @Test
    fun `every page and script string has a Hindi translation with the same numbers`() {
        val translated = words("hi-site").mapValues { it.value.jsonPrimitive.content }
        assertTrue(translated.getValue("_note").startsWith("Needs review"))
        val number = Regex("""\{\w+\}|\d+(?:[,.]\d+)*""")
        fun values(s: String) = number.findAll(s).map { it.value }.sorted().toList()
        for ((english, hindi) in translated - "_note") assertEquals(english, values(english), values(hindi))

        val docs = File("../docs")
        val pages = docs.listFiles { f -> f.extension == "html" }!!.flatMap { file ->
            val body = file.readText().replace(Regex("""(?s)<(script|style|svg)\b.*?</\1>|<!--.*?-->"""), "")
            val text = Regex(""">([^<]+)<""").findAll(body).map { it.groupValues[1] }
            val named = Regex("""(?:alt|aria-label|placeholder)="([^"]+)"""").findAll(body).map { it.groupValues[1] }
            (text + named).map { it.replace("&amp;", "&").replace("&nbsp;", " ").trim().replace(Regex("\\s+"), " ") }.toList()
        }
        val scripts = File(docs, "site").listFiles { f -> f.extension == "js" }!!.flatMap { file ->
            Regex("""\bt\('((?:[^'\\]|\\.)*)'""").findAll(file.readText()).map { it.groupValues[1].replace("\\'", "'") }.toList()
        }
        assertTrue(pages.size > 300 && scripts.size > 60)
        // Names, sizes and exam lists read the same in both languages. The rest must be translated.
        val same = setOf(
            "FormKit", "GitHub", "Google Play Store", "IBPS Clerk 2026", "WebP", "karthikks1112@gmail.com",
            "Clerk, PO, RRB", "Clerk, PO", "CGL, CHSL, CPO (SI), JE, Stenographer", "NTPC Graduate, Station Master",
        )
        val missing = (pages + scripts).toSet().filter {
            Regex("[a-z]{3,}").containsMatchIn(it) && it !in translated && it !in same && !Regex("[\\u0900-\\u097F]").containsMatchIn(it)
        }
        assertEquals(emptyList<String>(), missing)
    }
}
