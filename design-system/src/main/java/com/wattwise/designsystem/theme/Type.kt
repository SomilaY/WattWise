package com.wattwise.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.wattwise.designsystem.R

// ---------------------------------------------------------------
// THE APP'S VOICE.
// The files in res/font/ are named generically (wattwise_font_light.ttf, ...).
// Today they hold Manrope. To try another font, replace those FIVE files and nothing here changes.
// ---------------------------------------------------------------
val WattWiseFontFamily = FontFamily(
    Font(R.font.wattwise_font_light, FontWeight.Light),
    Font(R.font.wattwise_font_regular, FontWeight.Normal),
    Font(R.font.wattwise_font_medium, FontWeight.Medium),
    Font(R.font.wattwise_font_semibold, FontWeight.SemiBold),
    Font(R.font.wattwise_font_bold, FontWeight.Bold),
)

// A tiny helper so the type scale below reads like a table.
//   size / line     = how big the text is, and how much vertical room each line gets
//   tracking        = tiny spacing between letters (big text looks better a touch tighter)
//   tabularFigures  = every digit takes the same width, so counting numbers don't wobble
private fun style(
    size: Int,
    line: Int,
    weight: FontWeight,
    tracking: Double = 0.0,
    tabularFigures: Boolean = false,
) = TextStyle(
    fontFamily = WattWiseFontFamily,
    fontWeight = weight,
    fontSize = size.sp,                       // sp = scales with the user's font-size setting
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
    fontFeatureSettings = if (tabularFigures) "tnum" else null,    // ignored harmlessly if the font lacks it
)

// ALL 15 Material styles are defined. Any style left out would quietly fall back to the
// phone's default font, and Material's own components (dialogs, text fields, date pickers,
// navigation labels) use some of the ones we don't call ourselves.
val WattWiseTypography = Typography(
    // Big, thin numbers: the countdown and headline figures
    displayLarge = style(56, 64, FontWeight.Light, tracking = -1.5, tabularFigures = true),
    displayMedium = style(44, 52, FontWeight.Light, tracking = -1.0, tabularFigures = true),
    displaySmall = style(36, 44, FontWeight.Light, tracking = -0.5, tabularFigures = true),

    // Screen and section headings: confident, slightly tight
    headlineLarge = style(32, 40, FontWeight.SemiBold, tracking = -0.5),
    headlineMedium = style(26, 34, FontWeight.SemiBold, tracking = -0.25),
    headlineSmall = style(24, 32, FontWeight.SemiBold, tracking = -0.25),

    // Card titles, and stat values (tabular so changing numbers stay steady)
    titleLarge = style(22, 28, FontWeight.SemiBold, tracking = -0.1, tabularFigures = true),
    titleMedium = style(16, 24, FontWeight.Medium, tracking = 0.1),
    titleSmall = style(14, 20, FontWeight.Medium, tracking = 0.1),

    // Reading text: a little extra line height makes paragraphs feel calm and airy
    bodyLarge = style(16, 26, FontWeight.Normal, tracking = 0.1),
    bodyMedium = style(14, 22, FontWeight.Normal, tracking = 0.1),
    bodySmall = style(12, 18, FontWeight.Normal, tracking = 0.2),

    // Buttons, chips, badges, axis labels
    labelLarge = style(14, 20, FontWeight.Medium, tracking = 0.2),
    labelMedium = style(12, 16, FontWeight.Medium, tracking = 0.3),
    labelSmall = style(11, 16, FontWeight.Medium, tracking = 0.4),
)