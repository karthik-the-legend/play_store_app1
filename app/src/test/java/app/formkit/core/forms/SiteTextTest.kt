package app.formkit.core.forms

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The website is in English only, like the app. */
class SiteTextTest {

    @Test
    fun `no page, script or style has another language in it`() {
        val files = File("../docs").walk().onEnter { it.name != "vendor" }
            .filter { it.extension in setOf("html", "js", "mjs", "json", "css", "md") }.toList()
        assertTrue(files.size > 20)
        val indian = Regex("[\\u0900-\\u0D7F]")
        assertEquals(emptyList<String>(), files.filter { indian.containsMatchIn(it.readText()) || "lang=hi" in it.readText() }.map { it.path })
    }
}
