package com.wattwise.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.EnergyBackground
import com.wattwise.designsystem.motion.rememberReduceMotion
import com.wattwise.designsystem.theme.WattWiseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val reduceMotion = rememberReduceMotion()
    val blue = MaterialTheme.colorScheme.primary
    val cyan = MaterialTheme.colorScheme.secondary
    val glass = WattWiseTheme.extras.glassFill

    // Four "dials" that the animation turns from 0 to 1, one after another.
    val ring = remember { Animatable(0f) }       // the circle draws itself
    val bolt = remember { Animatable(0f) }       // the lightning bolt fades in
    val pulse = remember { Animatable(0f) }      // an energy wave rings outward
    val wordmark = remember { Animatable(0f) }   // the name fades in

    // The choreography. Total runtime is about 2 seconds (spec: 2-3 max).
    LaunchedEffect(Unit) {
        if (reduceMotion) {
            // No motion: show the finished logo briefly, then move on.
            ring.snapTo(1f); bolt.snapTo(1f); wordmark.snapTo(1f)
            delay(1200)
        } else {
            launch { ring.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
            delay(500)
            launch { bolt.animateTo(1f, tween(400)) }
            delay(300)
            launch { pulse.animateTo(1f, tween(900, easing = LinearOutSlowInEasing)) }
            launch { wordmark.animateTo(1f, tween(600)) }
            delay(1100)
        }
        onFinished()
    }

    EnergyBackground {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .semantics(mergeDescendants = true) { contentDescription = "WattWise" },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Canvas(Modifier.size(180.dp)) {
                val c = center
                val r = size.minDimension / 2f * 0.8f

                // Frosted glass disc behind the logo
                drawCircle(glass, radius = r)

                // The energy wave: one ring that expands and fades
                if (pulse.value > 0f && pulse.value < 1f) {
                    drawCircle(
                        color = cyan.copy(alpha = (1f - pulse.value) * 0.5f),
                        radius = r + r * 0.5f * pulse.value,
                        style = Stroke(3.dp.toPx()),
                    )
                }

                // The ring that draws itself around the disc
                drawArc(
                    brush = Brush.sweepGradient(listOf(blue, cyan, blue), center = c),
                    startAngle = -90f,
                    sweepAngle = 360f * ring.value,
                    useCenter = false,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                )

                // The lightning bolt, drawn on a 100x100 grid then scaled to fit
                val s = r * 1.1f / 100f
                val ox = c.x - 50f * s
                val oy = c.y - 50f * s
                val boltPath = Path().apply {
                    moveTo(ox + 58f * s, oy + 8f * s)
                    lineTo(ox + 30f * s, oy + 56f * s)
                    lineTo(ox + 48f * s, oy + 56f * s)
                    lineTo(ox + 40f * s, oy + 92f * s)
                    lineTo(ox + 72f * s, oy + 40f * s)
                    lineTo(ox + 54f * s, oy + 40f * s)
                    close()
                }
                drawPath(boltPath, Brush.linearGradient(listOf(cyan, blue)), alpha = bolt.value)
            }

            Spacer(Modifier.height(24.dp))

            // graphicsLayer lambda reads the animation without recomposing every frame
            Text(
                text = "WattWise",
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.graphicsLayer { alpha = wordmark.value },
            )
            Text(
                text = "Know your power.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { alpha = wordmark.value },
            )
        }
    }
}