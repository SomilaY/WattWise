package com.wattwise.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.motion.rememberReduceMotion

@Composable
fun EnergyPulse(
    modifier: Modifier = Modifier,
    diameter: Dp = 64.dp,     // NOT called "size": inside Canvas that would clash with DrawScope.size
) {
    val reduceMotion = rememberReduceMotion()
    val color = MaterialTheme.colorScheme.secondary
    val transition = rememberInfiniteTransition(label = "pulse")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "pulseProgress",
    )

    Canvas(
        modifier = modifier
            .size(diameter)
            .semantics { contentDescription = "Loading" },    // TalkBack reads this
    ) {
        val maxRadius = size.minDimension / 2f
        val coreRadius = maxRadius * 0.18f

        drawCircle(color, radius = coreRadius)                // the glowing core

        // Two rings, half a cycle apart, expanding and fading as they go.
        val ringPhases = if (reduceMotion) listOf(0.5f) else listOf(progress, (progress + 0.5f) % 1f)
        ringPhases.forEach { p ->
            drawCircle(
                color = color.copy(alpha = (1f - p) * 0.6f),
                radius = coreRadius + (maxRadius - coreRadius) * p,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
    }
}