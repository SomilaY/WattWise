package com.wattwise.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = DeepIndigo,
    secondary = NeonCyan,
    onSecondary = DeepIndigo,
    tertiary = EnergyGreen,
    secondaryContainer = ElectricBlue,
    onSecondaryContainer = DeepIndigo,
    primaryContainer = ElectricBlue,
    onPrimaryContainer = DeepIndigo,
    background = DeepIndigo,
    onBackground = TextPrimaryDark,
    surface = MidnightBlue,
    onSurface = TextPrimaryDark,
    onSurfaceVariant = TextSecondaryDark,
    error = DepletionRed,
)

private val LightColors = lightColorScheme(
    primary = ElectricBlueDeep,
    onPrimary = Color.White,
    secondary = ElectricBlue,
    tertiary = Color(0xFF12A36B),
    secondaryContainer = ElectricBlueDeep,
    onSecondaryContainer = Color.White,
    primaryContainer = ElectricBlueDeep,
    onPrimaryContainer = Color.White,
    background = LightBackground,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    onSurfaceVariant = TextSecondaryLight,
    error = Color(0xFFD93A4B),
)

data class WattWiseExtras(
    val glow: Color,
    val glassFill: Color,
    val glassStroke: Color,
    val healthy: Color,
    val caution: Color,
    val critical: Color,
)

private val DarkExtras = WattWiseExtras(
    glow = NeonCyan,
    glassFill = Color(0xFF18243A),
    glassStroke = Color(0x33FFFFFF),
    healthy = StatusHealthy,
    caution = StatusCaution,
    critical = StatusCritical,
)

private val LightExtras = WattWiseExtras(
    glow = ElectricBlue,
    glassFill = Color(0xB3FFFFFF),
    glassStroke = Color(0x1A0D1220),
    healthy = Color(0xFF12A36B),
    caution = Color(0xFFD99A00),
    critical = Color(0xFFD93A4B),
)

val LocalWattWiseExtras = staticCompositionLocalOf { DarkExtras }

object WattWiseTheme {
    val extras: WattWiseExtras
        @Composable get() = LocalWattWiseExtras.current
}

@Composable
fun WattWiseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val extras = if (darkTheme) DarkExtras else LightExtras

    CompositionLocalProvider(LocalWattWiseExtras provides extras) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = WattWiseTypography,
            content = content,
        )
    }
}
