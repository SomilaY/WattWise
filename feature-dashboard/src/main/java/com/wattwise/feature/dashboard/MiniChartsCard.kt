package com.wattwise.feature.dashboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.DataBadge
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.motion.rememberReduceMotion
import com.wattwise.domain.engine.ChartPoint
import com.wattwise.domain.engine.MiniCharts
import com.wattwise.domain.model.DataKind
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private enum class ChartTab(val label: String, val title: String) {
    DAILY("Daily", "Daily usage, last 14 days"),
    WEEKLY("Weekly", "Weekly usage, last 4 weeks"),
    SPENDING("Spending", "Spending, last 4 weeks"),
}

@Composable
fun MiniChartsCard(charts: MiniCharts, modifier: Modifier = Modifier) {
    // Stored as a plain Int so it survives rotation.
    var tabIndex by rememberSaveable { mutableStateOf(0) }
    val tab = ChartTab.entries[tabIndex]
    val points = when (tab) {
        ChartTab.DAILY -> charts.daily
        ChartTab.WEEKLY -> charts.weeklyUsage
        ChartTab.SPENDING -> charts.weeklySpend
    }
    // Which bar is selected (reset when you switch tabs).
    var selected by remember(tab) { mutableStateOf<Int?>(null) }

    val hasData = points.any { (it.value ?: 0.0) > 0.0 }

    GlassCard(modifier.fillMaxWidth()) {
        // ---- Tabs ----
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChartTab.entries.forEachIndexed { index, t ->
                FilterChip(selected = index == tabIndex, onClick = { tabIndex = index }, label = { Text(t.label) })
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(tab.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)

        // The tooltip line: shows details for the tapped bar.
        Text(
            text = selected?.let { describe(tab, points[it]) } ?: if (hasData) "Tap a bar for details" else "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.heightIn(min = 24.dp),
        )
        Spacer(Modifier.height(8.dp))

        if (!hasData) {
            // EMPTY STATE
            Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                Text(
                    when (tab) {
                        ChartTab.SPENDING -> "No purchases in the last 4 weeks"
                        else -> "Not enough data yet. Add readings over a few days."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            MiniBarChart(points = points, selected = selected, onSelect = { selected = it }, summary = summarise(tab, points))

            // X-axis labels, one per bar.
            Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                points.forEachIndexed { i, p ->
                    Text(
                        text = axisLabel(tab, i, points.size, p),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                }
            }
        }

        // ---- Legend ----
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DataBadge("Measured", MaterialTheme.colorScheme.primary, filled = true)
            if (tab != ChartTab.SPENDING) DataBadge("Estimated", MaterialTheme.colorScheme.secondary, filled = false)
        }
    }
}

@Composable
private fun MiniBarChart(
    points: List<ChartPoint>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    summary: String,
) {
    val reduceMotion = rememberReduceMotion()
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.secondary
    val axisColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
    val maxValue = (points.mapNotNull { it.value }.maxOrNull() ?: 0.0).coerceAtLeast(0.001)

    // Bars grow up from the baseline whenever the data changes (e.g. you switch tabs).
    val growth = remember { Animatable(0f) }
    LaunchedEffect(points) {
        if (reduceMotion) growth.snapTo(1f)
        else {
            growth.snapTo(0f)
            growth.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
    }

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(140.dp)
            .semantics { contentDescription = summary }      // TalkBack reads a summary of the chart
            .pointerInput(points) {
                // Tapping anywhere selects the bar whose slot you touched.
                detectTapGestures { tap ->
                    val slot = size.width.toFloat() / points.size
                    onSelect((tap.x / slot).toInt().coerceIn(0, points.size - 1))
                }
            },
    ) {
        val slot = size.width / points.size
        val barWidth = slot * 0.58f
        val corner = CornerRadius(minOf(barWidth / 2f, 6.dp.toPx()))
        val baselineY = size.height

        drawLine(axisColor, Offset(0f, baselineY), Offset(size.width, baselineY), strokeWidth = 1.dp.toPx())

        points.forEachIndexed { i, point ->
            val x = slot * i + (slot - barWidth) / 2f

            // Highlight behind the selected bar
            if (selected == i) {
                drawRoundRect(accent.copy(alpha = 0.10f), Offset(slot * i, 0f), Size(slot, size.height), CornerRadius(8.dp.toPx()))
            }

            val value = point.value
            if (value == null || value <= 0.0) {
                // No data (or a true zero): just a tiny dot on the baseline.
                drawCircle(axisColor.copy(alpha = 0.35f), radius = 2.dp.toPx(), center = Offset(x + barWidth / 2f, baselineY - 4.dp.toPx()))
            } else {
                val barHeight = maxOf((value / maxValue).toFloat() * (size.height - 8.dp.toPx()) * growth.value, 2.dp.toPx())
                val topLeft = Offset(x, baselineY - barHeight)
                val barSize = Size(barWidth, barHeight)

                if (point.kind == DataKind.MEASURED) {
                    // Solid gradient bar = measured
                    drawRoundRect(Brush.verticalGradient(listOf(accent, primary), startY = baselineY - barHeight, endY = baselineY), topLeft, barSize, corner)
                } else {
                    // Faint fill + outline = estimated
                    drawRoundRect(primary.copy(alpha = 0.18f), topLeft, barSize, corner)
                    drawRoundRect(primary, topLeft, barSize, corner, style = Stroke(1.5.dp.toPx()))
                }
            }
        }
    }
}

// ---------- Text helpers ----------
private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

private fun describe(tab: ChartTab, point: ChartPoint): String {
    val kind = if (point.kind == DataKind.MEASURED) "Measured" else "Estimated"
    val value = point.value
    return when (tab) {
        ChartTab.DAILY -> "${point.endDate.format(dayFormat)} · " +
                (if (value == null) "No data" else "${String.format(Locale.getDefault(), "%.1f", value)} kWh · $kind")
        ChartTab.WEEKLY -> "7 days to ${point.endDate.format(dayFormat)} · " +
                (if (value == null) "Not enough data" else "${String.format(Locale.getDefault(), "%.1f", value)} kWh · $kind")
        ChartTab.SPENDING -> "7 days to ${point.endDate.format(dayFormat)} · " +
                String.format(Locale.getDefault(), "R%,.0f", value ?: 0.0)
    }
}

private fun axisLabel(tab: ChartTab, index: Int, count: Int, point: ChartPoint): String = when (tab) {
    ChartTab.DAILY -> point.endDate.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
    else -> {
        val weeksAgo = count - 1 - index
        if (weeksAgo == 0) "Last 7d" else "${weeksAgo * 7}–${weeksAgo * 7 + 7}d"
    }
}

private fun summarise(tab: ChartTab, points: List<ChartPoint>): String {
    val best = points.filter { it.value != null }.maxByOrNull { it.value ?: 0.0 }
    val withData = points.count { it.value != null }
    val highest = if (best == null) "" else " Highest: ${describe(tab, best)}."
    return "${tab.title}. $withData of ${points.size} bars have data.$highest Tap to hear details of a bar."
}