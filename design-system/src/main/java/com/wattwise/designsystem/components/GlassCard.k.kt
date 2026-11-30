package com.wattwise.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.theme.WattWiseTheme

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val extras = WattWiseTheme.extras
    val shape = RoundedCornerShape(cornerRadius)

    Column(
        modifier = modifier
            // Soft glow underneath (the colored shadow shows on Android 9+)
            .shadow(12.dp, shape, ambientColor = extras.glow.copy(alpha = 0.25f), spotColor = extras.glow.copy(alpha = 0.25f))
            .clip(shape)
            // Fill fades from lighter (top) to fainter (bottom), like light on glass
            .background(Brush.verticalGradient(listOf(extras.glassFill, extras.glassFill.copy(alpha = extras.glassFill.alpha * 0.5f))))
            // Edge: bright at the top, fading to nothing. This is the "edge glow".
            .border(1.dp, Brush.verticalGradient(listOf(extras.glassStroke, Color.Transparent)), shape)
            .padding(contentPadding),
        content = content,
    )
}