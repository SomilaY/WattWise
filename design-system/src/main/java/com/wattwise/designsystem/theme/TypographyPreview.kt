package com.wattwise.designsystem.theme

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

// Open this file in Android Studio's Split or Design view to see it rendered, no emulator needed.
@Preview(name = "Type scale (dark)", showBackground = true, backgroundColor = 0xFF0D1220, heightDp = 1100)
@Composable
private fun TypeScalePreview() {
    WattWiseTheme(darkTheme = true) {
        val t = MaterialTheme.typography
        val samples: List<Pair<String, TextStyle>> = listOf(
            "displayLarge" to t.displayLarge, "displayMedium" to t.displayMedium, "displaySmall" to t.displaySmall,
            "headlineLarge" to t.headlineLarge, "headlineMedium" to t.headlineMedium, "headlineSmall" to t.headlineSmall,
            "titleLarge" to t.titleLarge, "titleMedium" to t.titleMedium, "titleSmall" to t.titleSmall,
            "bodyLarge" to t.bodyLarge, "bodyMedium" to t.bodyMedium, "bodySmall" to t.bodySmall,
            "labelLarge" to t.labelLarge, "labelMedium" to t.labelMedium, "labelSmall" to t.labelSmall,
        )
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
            samples.forEach { (name, style) ->
                // The digits show off the numerals; the words show off the letterforms.
                Text("15 days · 42.5 kWh · $name", style = style, color = MaterialTheme.colorScheme.onBackground)
            }
        }
    }
}