package com.wattwise.designsystem.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.motion.rememberReduceMotion
import kotlin.math.atan2
import kotlin.math.hypot

data class DonutSlice(val label: String, val value: Double, val color: Color)

@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
    centerTitle: String,
    centerSubtitle: String,
    summary: String,                         // TalkBack reads this. The list beside the chart carries the detail.
    modifier: Modifier = Modifier,
    diameter: Dp = 200.dp,
) {
    val reduceMotion = rememberReduceMotion()
    val haptics = LocalHapticFeedback.current

    // The ring "opens" from 0 to full whenever the slices change.
    val growth = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        if (reduceMotion) growth.snapTo(1f)
        else {
            growth.snapTo(0f)
            growth.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
    }

    val total = slices.sumOf { it.value }.coerceAtLeast(0.000001)

    // The tap handler is long-lived, so it reads the LATEST selection through these.
    val latestSelected by rememberUpdatedState(selectedIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)

    Box(
        modifier = modifier
            .size(diameter)
            .clearAndSetSemantics { contentDescription = summary }
            .pointerInput(slices) {
                val stroke = 28.dp.toPx()
                val inset = 22.dp.toPx()
                detectTapGestures { tap ->
                    val centre = Offset(size.width / 2f, size.height / 2f)
                    val dx = tap.x - centre.x
                    val dy = tap.y - centre.y
                    val distance = hypot(dx, dy)

                    // Only taps ON the ring count. Tapping the hole or outside clears the selection.
                    val ringRadius = size.width / 2f - inset
                    if (distance < ringRadius - stroke / 2f - 6.dp.toPx() || distance > ringRadius + 24.dp.toPx()) {
                        latestOnSelect(null)
                        return@detectTapGestures
                    }

                    // Angle in degrees, measured clockwise from 12 o'clock.
                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                    if (angle < 0f) angle += 360f

                    var start = 0f
                    slices.forEachIndexed { index, slice ->
                        val sweep = (slice.value / total * 360.0).toFloat()
                        if (angle >= start && angle < start + sweep) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            latestOnSelect(if (index == latestSelected) null else index)
                            return@detectTapGestures
                        }
                        start += sweep
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 28.dp.toPx()
            val inset = 22.dp.toPx()                    // leaves room for the selected slice to bulge out
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val gap = if (slices.size > 1) 2f else 0f   // a small gap between slices

            var start = -90f                            // start at 12 o'clock
            slices.forEachIndexed { index, slice ->
                val fullSweep = (slice.value / total * 360.0).toFloat()
                val sweep = ((fullSweep - gap) * growth.value).coerceAtLeast(0f)
                val isSelected = selectedIndex == index
                // With something selected, the others fade back.
                val alpha = if (selectedIndex == null || isSelected) 1f else 0.45f

                drawArc(
                    color = slice.color.copy(alpha = alpha),
                    startAngle = start + gap / 2f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = if (isSelected) stroke + 8.dp.toPx() else stroke),
                )
                start += fullSweep
            }
        }

        // The text in the hole
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 40.dp)) {
            Text(
                centerTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
            Text(
                centerSubtitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}