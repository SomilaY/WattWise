package com.wattwise.widget

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.glance.material3.ColorProviders
import com.wattwise.designsystem.theme.DeepIndigo
import com.wattwise.designsystem.theme.ElectricBlue
import com.wattwise.designsystem.theme.ElectricBlueDeep
import com.wattwise.designsystem.theme.LightBackground
import com.wattwise.designsystem.theme.LightSurface
import com.wattwise.designsystem.theme.MidnightBlue
import com.wattwise.designsystem.theme.TextPrimaryDark
import com.wattwise.designsystem.theme.TextPrimaryLight
import com.wattwise.designsystem.theme.TextSecondaryDark
import com.wattwise.designsystem.theme.TextSecondaryLight

// A ColorProviders holds a LIGHT and a DARK palette. When the phone switches theme, the
// widget redraws with the other one. Same colours as the app, so it feels like one product.
val WattWiseGlanceColors = ColorProviders(
    light = lightColorScheme(
        primary = ElectricBlueDeep,
        onPrimary = Color.White,
        background = LightBackground,
        onBackground = TextPrimaryLight,
        surface = LightSurface,
        onSurface = TextPrimaryLight,
        onSurfaceVariant = TextSecondaryLight,
    ),
    dark = darkColorScheme(
        primary = ElectricBlue,
        onPrimary = DeepIndigo,
        background = DeepIndigo,
        onBackground = TextPrimaryDark,
        surface = MidnightBlue,
        onSurface = TextPrimaryDark,
        onSurfaceVariant = TextSecondaryDark,
    ),
)