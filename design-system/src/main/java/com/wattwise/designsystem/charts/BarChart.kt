package com.wattwise.designsystem.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.MeasuredBadge
import com.wattwise.designsystem.motion.rememberReduceMotion
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

// The chart knows nothing about electricity. It just draws bars described by this.
data class ChartBar(
    val label: String,         // x-axis label (the chart thins them out if there are many)
    val value: Double?,        // null = no data
    val estimated: Boolean,    // true = drawn outlined
    val tooltip: String,       // shown when selected, and read aloud by TalkBack
)

private val LeftPad = 44.dp      // room for the y-axis labels

// Round a maximum UP to a friendly number so the gridlines read well (12.3 -> 15, 87 -> 100).
private fun niceMax(value: Double): Double {
    if (value <= 0.0) return 1.0
    val magnitude = 10.0.pow(floor(log10(value)))
    val fraction = value / magnitude
    val nice = listOf(1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0).first { it >= fraction }
    return nice * magnitude
}

@Composable
fun BarChart(
    bars: List<ChartBar>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
    formatAxis: (Double) -> String,
    summary: String,                         // one sentence for TalkBack
    emptyMessage: String,
    modifier: Modifier = Modifier,
    hint: String = "Tap or drag across the chart for details",
    showEstimatedLegend: Boolean = true,
    plotHeight: Dp = 180.dp,
) {
    val reduceMotion = rememberReduceMotion()
    val haptics = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()

    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)

    val n = bars.size
    val hasData = bars.any { (it.value ?: 0.0) > 0.0 }
    val maxValue = niceMax(bars.mapNotNull { it.value }.maxOrNull() ?: 0.0)

    // Bars grow up from the baseline whenever the data changes (e.g. you switch filters).
    val growth = remember { Animatable(0f) }
    LaunchedEffect(bars) {
        if (reduceMotion) growth.snapTo(1f)
        else {
            growth.snapTo(0f)
            growth.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
    }

    // The gesture handlers below live a long time, so they must read the LATEST values.
    // rememberUpdatedState gives them a window onto the current selection and callback.
    val latestSelected by rememberUpdatedState(selectedIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val select: (Int?) -> Unit = { index ->
        if (index != latestSelected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        latestOnSelect(index)
    }

    Column(modifier) {
        // ---- Tooltip line. A live region, so TalkBack announces it when it changes. ----
        Text(
            text = if (hasData) (selectedIndex?.let { bars[it].tooltip } ?: hint) else "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .heightIn(min = 40.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )

        if (!hasData) {
            // ---- EMPTY STATE ----
            Box(Modifier.fillMaxWidth().height(plotHeight), contentAlignment = Alignment.Center) {
                Text(
                    emptyMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(plotHeight + 36.dp)
                    .semantics {
                        contentDescription = summary
                        // Lets TalkBack users step through the bars one by one.
                        customActions = listOf(
                            CustomAccessibilityAction("Next bar") {
                                select(((latestSelected ?: -1) + 1).coerceAtMost(n - 1)); true
                            },
                            CustomAccessibilityAction("Previous bar") {
                                select(((latestSelected ?: n) - 1).coerceAtLeast(0)); true
                            },
                        )
                    }
                    // Tap a bar to select it. Tap it again to clear.
                    .pointerInput(n) {
                        val leftPx = LeftPad.toPx()
                        detectTapGestures { tap ->
                            val slot = (size.width - leftPx) / n
                            val index = ((tap.x - leftPx) / slot).toInt().coerceIn(0, n - 1)
                            select(if (index == latestSelected) null else index)
                        }
                    }
                    // Drag a finger across the chart to scrub through the bars.
                    .pointerInput(n) {
                        val leftPx = LeftPad.toPx()
                        fun indexAt(x: Float) = (((x - leftPx) / ((size.width - leftPx) / n)).toInt()).coerceIn(0, n - 1)
                        detectHorizontalDragGestures(
                            onDragStart = { start -> select(indexAt(start.x)) },
                            onHorizontalDrag = { change, _ -> change.consume(); select(indexAt(change.position.x)) },
                        )
                    },
            ) {
                val leftPad = LeftPad.toPx()
                val topPad = 8.dp.toPx()
                val bottomPad = 28.dp.toPx()
                val plotW = size.width - leftPad
                val plotH = size.height - topPad - bottomPad
                val baseline = topPad + plotH

                // ---- Gridlines and y-axis labels at 0, half, and max ----
                listOf(0f, 0.5f, 1f).forEach { fraction ->
                    val y = baseline - plotH * fraction
                    drawLine(gridColor, Offset(leftPad, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    val label = textMeasurer.measure(formatAxis(maxValue * fraction), labelStyle)
                    drawText(label, topLeft = Offset(leftPad - label.size.width - 6.dp.toPx(), y - label.size.height / 2f))
                }

                val slot = plotW / n
                val barWidth = min(slot * 0.62f, 28.dp.toPx())
                val corner = CornerRadius(min(barWidth / 2f, 6.dp.toPx()))
                val labelStep = max(1, ceil(n / 8.0).toInt())       // show roughly 8 x-axis labels at most

                bars.forEachIndexed { i, bar ->
                    val x = leftPad + slot * i + (slot - barWidth) / 2f

                    // Highlight behind the selected bar
                    if (selectedIndex == i) {
                        drawRoundRect(accent.copy(alpha = 0.12f), Offset(leftPad + slot * i, topPad), Size(slot, plotH), CornerRadius(8.dp.toPx()))
                    }

                    val value = bar.value
                    if (value == null || value <= 0.0) {
                        // No data (or a true zero): a tiny dot on the baseline.
                        drawCircle(gridColor, radius = 2.dp.toPx(), center = Offset(x + barWidth / 2f, baseline - 4.dp.toPx()))
                    } else {
                        val h = max((value / maxValue).toFloat() * plotH * growth.value, 2.dp.toPx())
                        val topLeft = Offset(x, baseline - h)
                        val barSize = Size(barWidth, h)
                        if (!bar.estimated) {
                            // Solid gradient = measured
                            drawRoundRect(Brush.verticalGradient(listOf(accent, primary), startY = baseline - h, endY = baseline), topLeft, barSize, corner)
                        } else {
                            // Faint fill + outline = estimated
                            drawRoundRect(primary.copy(alpha = 0.18f), topLeft, barSize, corner)
                            drawRoundRect(primary, topLeft, barSize, corner, style = Stroke(1.5.dp.toPx()))
                        }
                        if (selectedIndex == i) {
                            drawRoundRect(accent, topLeft, barSize, corner, style = Stroke(2.dp.toPx()))
                        }
                    }

                    // x-axis label (thinned so they never overlap)
                    if (i % labelStep == 0) {
                        val label = textMeasurer.measure(bar.label, labelStyle)
                        drawText(label, topLeft = Offset(leftPad + slot * i + slot / 2f - label.size.width / 2f, baseline + 6.dp.toPx()))
                    }
                }
            }
        }

        // ---- Legend ----
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MeasuredBadge(measured = true)
            if (showEstimatedLegend) MeasuredBadge(measured = false)
        }
    }
}