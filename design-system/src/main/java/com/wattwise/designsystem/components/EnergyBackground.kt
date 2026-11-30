package com.wattwise.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.wattwise.designsystem.theme.WattWiseTheme

@Composable
fun EnergyBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glow = WattWiseTheme.extras.glow
    val blue = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                // Cyan glow, top-right
                val c1 = Offset(size.width * 0.9f, size.height * 0.05f)
                drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.18f), Color.Transparent), center = c1, radius = size.width * 0.8f), radius = size.width * 0.8f, center = c1)
                // Blue glow, bottom-left
                val c2 = Offset(size.width * 0.05f, size.height * 0.95f)
                drawCircle(Brush.radialGradient(listOf(blue.copy(alpha = 0.16f), Color.Transparent), center = c2, radius = size.width * 0.9f), radius = size.width * 0.9f, center = c2)
            },
        content = content,
    )
}