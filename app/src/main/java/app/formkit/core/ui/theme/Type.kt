package app.formkit.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.formkit.R

// Plus Jakarta Sans for headings, Inter for everything people read or press, and IBM Plex Mono for
// measurements that are compared line by line. All three are under the SIL Open Font License
// (assets/licenses). Only their Latin letters ship; anything else falls back to the phone's font.
// Static files, since Android 7 can't set a variable font's weight.
//
//   displayLarge   32/40  welcome           displayMedium  36/42  a result's size
//   displaySmall   28/36  Home              headline       26/34  what a screen is for
//   titleLarge     20/28  sections          titleMedium    17/24  tools and rows
//   bodyLarge      16/24  reading           bodySmall      14/21  help
//   labelLarge     16/24  buttons           labelMedium    14/20  chips and badges

private val Jakarta = FontFamily(
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

private val Mono = FontFamily(Font(R.font.plex_mono_medium, FontWeight.Medium))

private fun style(family: FontFamily, size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
)

private val Headline = style(Jakarta, 26, 34, FontWeight.Bold, tracking = -0.4)

internal val FormKitTypography = Typography(
    displayLarge = style(Jakarta, 32, 40, FontWeight.ExtraBold, tracking = -0.6),
    displayMedium = style(Jakarta, 36, 42, FontWeight.Bold, tracking = -0.8),
    displaySmall = style(Jakarta, 28, 36, FontWeight.ExtraBold, tracking = -0.5),
    headlineLarge = Headline,
    headlineMedium = Headline,
    headlineSmall = Headline,
    titleLarge = style(Jakarta, 20, 28, FontWeight.Bold, tracking = -0.2),
    titleMedium = style(Inter, 17, 24, FontWeight.SemiBold, tracking = -0.1),
    titleSmall = style(Inter, 16, 22, FontWeight.SemiBold),
    bodyLarge = style(Inter, 16, 24, FontWeight.Normal),
    bodyMedium = style(Inter, 15, 22, FontWeight.Normal),
    bodySmall = style(Inter, 14, 21, FontWeight.Normal),
    labelLarge = style(Inter, 16, 24, FontWeight.SemiBold),
    labelMedium = style(Inter, 14, 20, FontWeight.Medium),
    labelSmall = style(Inter, 12, 16, FontWeight.Medium),
)

/** For numbers set side by side: sizes, pixels and limits in a comparison. */
val MeasureStyle = style(Mono, 14, 20, FontWeight.Medium)
