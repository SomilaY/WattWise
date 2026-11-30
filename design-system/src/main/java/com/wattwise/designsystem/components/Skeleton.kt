package com.wattwise.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.motion.rememberReduceMotion

@Composable
fun SkeletonBlock(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
) {
    val reduceMotion = rememberReduceMotion()
    val base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val wave = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)

    // x slides from -1 to 2, which moves the bright band from off-left to off-right.
    val transition = rememberInfiniteTransition(label = "skeleton")
    val x by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "skeletonX",
    )

    Box(
        modifier
            .clip(shape)
            .background(base)
            .drawBehind {
                // Reduced motion: just the still grey block, no sweeping wave.
                if (!reduceMotion) {
                    drawRect(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, wave, Color.Transparent),
                            startX = size.width * x,
                            endX = size.width * (x + 0.6f),
                        )
                    )
                }
            }
    )
}