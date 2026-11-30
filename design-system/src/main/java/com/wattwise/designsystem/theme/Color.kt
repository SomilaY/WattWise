package com.wattwise.designsystem.theme

import androidx.compose.ui.graphics.Color

// Brand colors
val ElectricBlue = Color(0xFF4DA3FF)
val NeonCyan = Color(0xFF5DF5FF)
val DeepIndigo = Color(0xFF0D1220)
val MidnightBlue = Color(0xFF121A2A)
val EnergyGreen = Color(0xFF32E49A)
val SoftAmber = Color(0xFFFFC857)
val DepletionRed = Color(0xFFFF5C6C)

// Semantic status colors
val StatusHealthy = EnergyGreen
val StatusCaution = SoftAmber
val StatusCritical = DepletionRed

// Dark-theme text colors
val TextPrimaryDark = Color(0xFFF2F6FF)
val TextSecondaryDark = Color(0xFFA9B4CC)

// Light-theme colors
val LightBackground = Color(0xFFF5F8FF)
val LightSurface = Color(0xFFFFFFFF)
val TextPrimaryLight = Color(0xFF0D1220)
val TextSecondaryLight = Color(0xFF4A5570)
val ElectricBlueDeep = Color(0xFF1F6FD1)

// Colours for multi-slice charts (appliance breakdown). Soft, distinct hues from the brand family.
// Every slice is ALSO named in a list beside the chart, so colour is never the only clue.
val ChartPalette = listOf(
    ElectricBlue,
    NeonCyan,
    EnergyGreen,
    SoftAmber,
    Color(0xFFA78BFA),   // soft violet
    Color(0xFFF472B6),   // soft pink
    Color(0xFFFB923C),   // soft orange
    Color(0xFF94A3B8),   // slate
)
