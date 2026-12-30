package app.formkit.core.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Indigo is the one colour for actions. White sheets sit on a cool grey page with a hairline border.
// Dynamic colour is deliberately not used, so the app looks the same on every phone.
// ThemeContrastTest checks every pair of text and background here against WCAG AA.

internal val LightColors = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEEEDFF),
    onPrimaryContainer = Color(0xFF3730A3),
    inversePrimary = Color(0xFFA8A2FF),
    secondary = Color(0xFF7C3AED),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEEEDFF),
    onSecondaryContainer = Color(0xFF3730A3),
    tertiary = Color(0xFF344054),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEDF0F6),
    onTertiaryContainer = Color(0xFF111827),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFF7F8FC),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE3E7EF),
    onSurfaceVariant = Color(0xFF596579),
    surfaceTint = Color(0xFF4F46E5),
    inverseSurface = Color(0xFF1D2435),
    inverseOnSurface = Color(0xFFF7F8FC),
    error = Color(0xFFCF3045),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDECEF),
    onErrorContainer = Color(0xFF97182B),
    outline = Color(0xFF7A869B),
    outlineVariant = Color(0xFFE3E7EF),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDDE1EA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF1F3F9),
    surfaceContainerHigh = Color(0xFFFFFFFF), // dialogs and sheets
    surfaceContainerHighest = Color(0xFFEBEEF5),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFA8A2FF),
    onPrimary = Color(0xFF17124F),
    primaryContainer = Color(0xFF2B2A5C),
    onPrimaryContainer = Color(0xFFDCD9FF),
    inversePrimary = Color(0xFF4F46E5),
    secondary = Color(0xFFC4A5FF),
    onSecondary = Color(0xFF2A1065),
    secondaryContainer = Color(0xFF2B2A5C),
    onSecondaryContainer = Color(0xFFDCD9FF),
    tertiary = Color(0xFFA8B3C7),
    onTertiary = Color(0xFF151A27),
    tertiaryContainer = Color(0xFF1D2435),
    onTertiaryContainer = Color(0xFFF7F8FC),
    background = Color(0xFF0C0F18),
    onBackground = Color(0xFFF7F8FC),
    surface = Color(0xFF0C0F18),
    onSurface = Color(0xFFF7F8FC),
    surfaceVariant = Color(0xFF2B3448),
    onSurfaceVariant = Color(0xFFA8B3C7),
    surfaceTint = Color(0xFFA8A2FF),
    inverseSurface = Color(0xFFF7F8FC),
    inverseOnSurface = Color(0xFF151A27),
    error = Color(0xFFFF7585),
    onError = Color(0xFF45000C),
    errorContainer = Color(0xFF43202B),
    onErrorContainer = Color(0xFFFFC2C9),
    outline = Color(0xFF6B7890),
    outlineVariant = Color(0xFF2B3448),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2B3448),
    surfaceDim = Color(0xFF0C0F18),
    surfaceContainerLowest = Color(0xFF080A11),
    surfaceContainerLow = Color(0xFF151A27),
    surfaceContainer = Color(0xFF1A2030),
    surfaceContainerHigh = Color(0xFF1D2435),
    surfaceContainerHighest = Color(0xFF252D41),
)

/** A colour for words and icons, and the pale wash it sits on. */
@Immutable
data class Tone(val ink: Color, val wash: Color)

/** What Material has no slot for: how a check went, and one colour per family of tools, used only on artwork, small labels and washes. */
@Immutable
data class FormKitColors(
    val success: Tone,
    val warning: Tone,
    val error: Tone,
    val photo: Tone,
    val signature: Tone,
    val pdf: Tone,
    val exam: Tone,
    val scan: Tone,
    val files: Tone,
)

internal val LightTones = FormKitColors(
    success = Tone(Color(0xFF087A55), Color(0xFFE6F6F0)),
    warning = Tone(Color(0xFF965200), Color(0xFFFFF4E2)),
    error = Tone(Color(0xFFC22A3F), Color(0xFFFDECEF)),
    photo = Tone(Color(0xFF4F46E5), Color(0xFFEEEDFF)),
    signature = Tone(Color(0xFFB45309), Color(0xFFFFF3E4)),
    pdf = Tone(Color(0xFF0369A1), Color(0xFFE6F4FB)),
    exam = Tone(Color(0xFF047857), Color(0xFFE5F6F0)),
    scan = Tone(Color(0xFF7C3AED), Color(0xFFF3EDFF)),
    files = Tone(Color(0xFF475569), Color(0xFFEEF1F6)),
)

internal val DarkTones = FormKitColors(
    success = Tone(Color(0xFF42D9A2), Color(0xFF14302F)),
    warning = Tone(Color(0xFFF5B95F), Color(0xFF352A20)),
    error = Tone(Color(0xFFFF7585), Color(0xFF3A1F2B)),
    photo = Tone(Color(0xFFA8A2FF), Color(0xFF26264D)),
    signature = Tone(Color(0xFFF7B267), Color(0xFF352A20)),
    pdf = Tone(Color(0xFF6CC5F5), Color(0xFF172F42)),
    exam = Tone(Color(0xFF55D6A6), Color(0xFF14302F)),
    scan = Tone(Color(0xFFC4A5FF), Color(0xFF2C2349)),
    files = Tone(Color(0xFFA8B3C7), Color(0xFF232B3D)),
)

val LocalTones = staticCompositionLocalOf { LightTones }
