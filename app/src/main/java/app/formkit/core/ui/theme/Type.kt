package app.formkit.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.formkit.R

// Seven styles, each with one job, and Material's fifteen slots mapped onto them so components that
// pick their own slot (dialogs, list items, buttons) stay on-scale:
//
//   Display   30  the one big line on Home
//   Headline  22  what a screen or tool is for
//   Title     18  card and section titles      (titleMedium/Small: 16, list rows and notes)
//   Body      16  reading text                 (bodyMedium 15: help under a title; bodySmall 13)
//   Label     15  buttons                      (labelMedium/Small: chips, badges, captions)
//
// Headings are tightened slightly; everything else keeps the font's spacing.
//
// Anek (SIL Open Font License, assets/licenses) is drawn in India as one family across Indian
// scripts, so Hindi and Kannada can match when they're translated. Only its Latin letters ship
// today, at about 58 KB a weight; anything else falls back to the system font. Static files, since
// Android 7 can't set a variable font's weight.

private val Anek = FontFamily(
    Font(R.font.anek_regular, FontWeight.Normal),
    Font(R.font.anek_medium, FontWeight.Medium),
    Font(R.font.anek_semibold, FontWeight.SemiBold),
    Font(R.font.anek_bold, FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = Anek,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
)

private val Display = style(30, 38, FontWeight.SemiBold, tracking = -0.4)
private val Headline = style(22, 28, FontWeight.SemiBold, tracking = -0.2)
private val Title = style(18, 24, FontWeight.SemiBold)
private val TitleSmall = style(16, 22, FontWeight.SemiBold)
private val Body = style(16, 24, FontWeight.Normal)
private val BodyMedium = style(15, 22, FontWeight.Normal)
private val BodySmall = style(13, 18, FontWeight.Normal)
private val Button = style(15, 20, FontWeight.SemiBold, tracking = 0.1)
private val Label = style(13, 18, FontWeight.Medium, tracking = 0.1)
private val LabelSmall = style(12, 16, FontWeight.Medium, tracking = 0.2)

internal val FormKitTypography = Typography(
    displayLarge = Display,
    displayMedium = Display,
    displaySmall = Display,
    headlineLarge = Headline,
    headlineMedium = Headline,
    headlineSmall = Headline,
    titleLarge = Title,
    titleMedium = TitleSmall,
    titleSmall = TitleSmall,
    bodyLarge = Body,
    bodyMedium = BodyMedium,
    bodySmall = BodySmall,
    labelLarge = Button,
    labelMedium = Label,
    labelSmall = LabelSmall,
)
