package app.formkit.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG AA: 4.5 to 1 for words, 3 to 1 for the edge of a control. */
class ThemeContrastTest {

    private fun contrast(a: Color, b: Color): Double {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    private fun check(name: String, scheme: ColorScheme, tones: FormKitColors) {
        val paper = listOf(scheme.background, scheme.surfaceContainerLow, scheme.surfaceContainer, scheme.surfaceContainerHigh)
        val all = with(tones) { listOf(success, warning, error, photo, signature, pdf, exam, scan, files) }
        val words = buildList {
            for (p in paper) listOf(scheme.onSurface, scheme.onSurfaceVariant, scheme.primary, scheme.error).forEach { add(it to p) }
            add(scheme.onPrimary to scheme.primary)
            add(scheme.onPrimaryContainer to scheme.primaryContainer)
            add(scheme.onSecondaryContainer to scheme.secondaryContainer)
            add(scheme.onTertiaryContainer to scheme.tertiaryContainer)
            add(scheme.onError to scheme.error)
            add(scheme.onErrorContainer to scheme.errorContainer)
            add(scheme.inverseOnSurface to scheme.inverseSurface)
            for (tone in all) {
                add(tone.ink to tone.wash)
                add(tone.ink to scheme.surfaceContainerLow)
                add(scheme.onSurface to tone.wash)
            }
        }
        val low = words.filter { contrast(it.first, it.second) < 4.5 }
        assertTrue("$name: " + low.joinToString { "${it.first} on ${it.second} ${contrast(it.first, it.second)}" }, low.isEmpty())
        val edges = paper.map { contrast(scheme.outline, it) }
        assertTrue("$name outline $edges", edges.all { it >= 3 })
    }

    @Test fun light() = check("light", LightColors, LightTones)

    @Test fun dark() = check("dark", DarkColors, DarkTones)
}
