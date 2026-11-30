package com.wattwise.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.EnergyBackground
import com.wattwise.designsystem.motion.rememberReduceMotion
import com.wattwise.designsystem.theme.WattWiseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

@Composable
fun SetupCompleteScreen(onFinished: () -> Unit) {
    val reduceMotion = rememberReduceMotion()
    val haptics = LocalHapticFeedback.current
    val blue = MaterialTheme.colorScheme.primary
    val cyan = MaterialTheme.colorScheme.secondary
    val glass = WattWiseTheme.extras.glassFill

    // Four dials, each turning from 0 to 1 in turn.
    val ring = remember { Animatable(0f) }    // circle draws itself
    val tick = remember { Animatable(0f) }    // check mark draws itself
    val text = remember { Animatable(0f) }    // headline fades in
    val burst = remember { Animatable(0f) }   // light sweeps across the screen

    // The choreography, about 2.3 seconds in total.
    LaunchedEffect(Unit) {
        if (reduceMotion) {
            ring.snapTo(1f); tick.snapTo(1f); text.snapTo(1f)
            delay(1500)
        } else {
            ring.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)   // the "success" thump
            launch { text.animateTo(1f, tween(500)) }
            tick.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
            delay(500)
            burst.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
        onFinished()
    }

    EnergyBackground {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .semantics(mergeDescendants = true) { contentDescription = "Setup complete. Opening your dashboard." },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.size(160.dp)) {
                val c = center
                val r = size.minDimension / 2f * 0.85f

                drawCircle(glass, radius = r)

                // Ring draws itself clockwise from the top.
                drawArc(
                    brush = Brush.sweepGradient(listOf(blue, cyan, blue), center = c),
                    startAngle = -90f,
                    sweepAngle = 360f * ring.value,
                    useCenter = false,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2, r * 2),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                )

                // The tick is a 3-point path. PathMeasure lets us draw only the
                // first X% of it, which makes it look like it's being written.
                val tickPath = Path().apply {
                    moveTo(c.x - r * 0.35f, c.y + r * 0.02f)
                    lineTo(c.x - r * 0.08f, c.y + r * 0.30f)
                    lineTo(c.x + r * 0.38f, c.y - r * 0.25f)
                }
                val measure = PathMeasure().apply { setPath(tickPath, false) }
                val partial = Path()
                measure.getSegment(0f, measure.length * tick.value, partial, true)
                drawPath(
                    path = partial,
                    color = Color.White,
                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            Spacer(Modifier.height(24.dp))
            Text(
                "You're all set",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = text.value },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Opening your dashboard…",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = text.value },
            )
        }

        // The light burst: a glowing wave expanding from the centre past the screen edges.
        Canvas(Modifier.fillMaxSize()) {
            if (burst.value > 0f) {
                val radius = hypot(size.width, size.height) * burst.value
                drawCircle(cyan.copy(alpha = 0.30f * (1f - burst.value)), radius = radius)
                drawCircle(cyan.copy(alpha = 0.80f * (1f - burst.value)), radius = radius, style = Stroke(4.dp.toPx()))
            }
        }
    }
}