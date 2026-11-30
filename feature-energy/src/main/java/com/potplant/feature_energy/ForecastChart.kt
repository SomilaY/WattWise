package com.wattwise.feature.energy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.MeasuredBadge
import com.wattwise.domain.engine.Forecast
import com.wattwise.domain.model.Reading
import java.time.Duration
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val ForecastLeftPad = 44.dp

// ---------------------------------------------------------------
// The numbers behind the picture, separated from the drawing code.
// ---------------------------------------------------------------
internal data class ForecastModel(
    val past: List<Reading>,        // real meter readings in the window, oldest first
    val now: Instant,
    val unitsNow: Double,           // estimated units right now
    val daysRemaining: Double,      // central estimate
    val worstDays: Double,          // fastest the units could run out
    val bestDays: Double,           // slowest they could run out
    val windowStart: Instant,
    val windowEnd: Instant,
    val futureDays: Double,         // how far right the chart extends
    val maxUnits: Double,           // top of the y-axis
) {
    // Units left `daysFromNow` days ahead, if they reach zero after `daysToZero` days (a straight line down).
    fun unitsAt(daysFromNow: Double, daysToZero: Double): Double =
        if (daysToZero <= 0.0) 0.0 else (unitsNow * (1.0 - daysFromNow / daysToZero)).coerceAtLeast(0.0)
}

internal fun buildForecastModel(forecast: Forecast.Available, readings: List<Reading>, now: Instant): ForecastModel {
    val thirtyDaysAgo = now.minus(Duration.ofDays(30))
    val past = readings
        .filter { it.timestamp.isAfter(thirtyDaysAgo) && !it.timestamp.isAfter(now) }
        .sortedBy { it.timestamp }

    // Always show at least a day of history, even with a single reading.
    val windowStart = minOf(past.firstOrNull()?.timestamp ?: now, now.minus(Duration.ofDays(1)))

    val worst = forecast.daysRemainingRange.start
    val best = forecast.daysRemainingRange.endInclusive
    // Show a little beyond the best case, between 3 and 45 days ahead.
    val futureDays = (best * 1.1).coerceIn(3.0, 45.0)

    val tallest = max(past.maxOfOrNull { it.unitsRemaining } ?: 0.0, forecast.estimatedUnitsNow)
    return ForecastModel(
        past = past,
        now = now,
        unitsNow = forecast.estimatedUnitsNow,
        daysRemaining = forecast.daysRemaining,
        worstDays = worst,
        bestDays = best,
        windowStart = windowStart,
        windowEnd = now.plusSeconds((futureDays * 86_400).toLong()),
        futureDays = futureDays,
        maxUnits = max(tallest * 1.1, 1.0),
    )
}

private fun dayFormat() = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
private fun shortFormat() = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

// What the tooltip says at a given point along the x-axis (0 = left edge, 1 = right edge).
private fun describeAt(model: ForecastModel, fraction: Float): String {
    val span = Duration.between(model.windowStart, model.windowEnd).seconds
    val t = model.windowStart.plusSeconds((fraction * span).toLong())
    val date = t.atZone(DisplayZone).format(dayFormat())

    return if (!t.isAfter(model.now)) {
        // The PAST: show the nearest real reading, if there is one close by.
        val nearest = model.past.minByOrNull { abs(Duration.between(it.timestamp, t).seconds) }
        if (nearest == null || abs(Duration.between(nearest.timestamp, t).toHours()) > 36) {
            "$date · No reading near this date"
        } else {
            "${nearest.timestamp.atZone(DisplayZone).format(dayFormat())} · ${formatKwh(nearest.unitsRemaining)} · Measured"
        }
    } else {
        // The FUTURE: the central estimate plus the best-to-worst range.
        val days = Duration.between(model.now, t).seconds / 86_400.0
        val middle = model.unitsAt(days, model.daysRemaining)
        val low = model.unitsAt(days, model.worstDays)
        val high = model.unitsAt(days, model.bestDays)
        "$date · about ${formatKwh(middle)} left (range ${low.roundToInt()}–${high.roundToInt()} kWh) · Estimated"
    }
}

@Composable
fun ForecastChartCard(
    forecast: Forecast,
    readings: List<Reading>,
    now: Instant,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Units remaining forecast", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            MeasuredBadge(measured = false)
        }
        Spacer(Modifier.height(8.dp))

        when (forecast) {
            // EMPTY STATE: say what's missing.
            is Forecast.Unavailable -> Text(
                forecast.reason,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            is Forecast.Available -> ForecastChartBody(forecast, readings, now)
        }
    }
}

@Composable
private fun ForecastChartBody(forecast: Forecast.Available, readings: List<Reading>, now: Instant) {
    val model = remember(forecast, readings, now) { buildForecastModel(forecast, readings, now) }
    var selectedFraction by remember { mutableStateOf<Float?>(null) }

    val textMeasurer = rememberTextMeasurer()
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val dashed = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))

    // ---- One plain sentence, shown below and read by TalkBack ----
    val runOutDate = forecast.depletionAt.atZone(DisplayZone).format(dayFormat())
    val low = model.worstDays.roundToInt()
    val high = model.bestDays.roundToInt()
    val sentence = "At about ${String.format(Locale.getDefault(), "%.1f", forecast.dailyRateKwh)} kWh a day, your units are " +
            "estimated to run out around $runOutDate" +
            (if (low != high) " (between $low and $high days from now)." else ".")

    Text(
        text = selectedFraction?.let { describeAt(model, it) } ?: "Tap or drag across the chart to explore",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.heightIn(min = 40.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(240.dp)
            .semantics {
                contentDescription = "Units remaining forecast. Last meter reading ${formatKwh(forecast.lastMeasuredUnits)}. $sentence"
                customActions = listOf(
                    CustomAccessibilityAction("Move forward in time") {
                        selectedFraction = ((selectedFraction ?: 0f) + 0.1f).coerceAtMost(1f); true
                    },
                    CustomAccessibilityAction("Move back in time") {
                        selectedFraction = ((selectedFraction ?: 1f) - 0.1f).coerceAtLeast(0f); true
                    },
                )
            }
            .pointerInput(Unit) {
                val leftPx = ForecastLeftPad.toPx()
                detectTapGestures { tap ->
                    selectedFraction = ((tap.x - leftPx) / (size.width - leftPx)).coerceIn(0f, 1f)
                }
            }
            .pointerInput(Unit) {
                val leftPx = ForecastLeftPad.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { start -> selectedFraction = ((start.x - leftPx) / (size.width - leftPx)).coerceIn(0f, 1f) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        selectedFraction = ((change.position.x - leftPx) / (size.width - leftPx)).coerceIn(0f, 1f)
                    },
                )
            },
    ) {
        val leftPad = ForecastLeftPad.toPx()
        val topPad = 12.dp.toPx()
        val bottomPad = 28.dp.toPx()
        val plotW = size.width - leftPad
        val plotH = size.height - topPad - bottomPad
        val baseline = topPad + plotH
        val spanSeconds = Duration.between(model.windowStart, model.windowEnd).seconds.toDouble()

        // Three tiny converters: a time or an amount of units -> a position on screen.
        fun xAt(t: Instant): Float = leftPad + (Duration.between(model.windowStart, t).seconds / spanSeconds).toFloat() * plotW
        fun xDays(days: Double): Float = xAt(model.now.plusSeconds((days * 86_400).toLong()))
        fun yAt(units: Double): Float = baseline - (units / model.maxUnits).toFloat() * plotH

        // ---- Gridlines and y-axis labels ----
        listOf(0f, 0.5f, 1f).forEach { fraction ->
            val y = baseline - plotH * fraction
            drawLine(gridColor, Offset(leftPad, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            val label = textMeasurer.measure(axisKwh(model.maxUnits * fraction), labelStyle)
            drawText(label, topLeft = Offset(leftPad - label.size.width - 6.dp.toPx(), y - label.size.height / 2f))
        }

        // ---- The cone: the area between the best-case and worst-case lines ----
        val bestEndDays = min(model.bestDays, model.futureDays)       // clipped to the chart's right edge
        val worstEndDays = min(model.worstDays, model.futureDays)
        val nowPoint = Offset(xAt(model.now), yAt(model.unitsNow))
        val bestEnd = Offset(xDays(bestEndDays), yAt(model.unitsAt(bestEndDays, model.bestDays)))
        val worstEnd = Offset(xDays(worstEndDays), yAt(model.unitsAt(worstEndDays, model.worstDays)))

        val cone = Path().apply {
            moveTo(nowPoint.x, nowPoint.y)
            lineTo(bestEnd.x, bestEnd.y)
            if (model.worstDays <= model.futureDays) lineTo(bestEnd.x, baseline)   // worst case reaches zero inside the chart
            lineTo(worstEnd.x, worstEnd.y)
            close()
        }
        drawPath(cone, accent.copy(alpha = 0.15f))

        // ---- MEASURED history: a solid line through real meter readings ----
        if (model.past.isNotEmpty()) {
            val line = Path()
            model.past.forEachIndexed { i, reading ->
                val p = Offset(xAt(reading.timestamp), yAt(reading.unitsRemaining))
                if (i == 0) line.moveTo(p.x, p.y) else line.lineTo(p.x, p.y)
            }
            drawPath(line, primary, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            model.past.forEach { reading ->
                drawCircle(primary, 3.5.dp.toPx(), Offset(xAt(reading.timestamp), yAt(reading.unitsRemaining)))
            }

            // From the last real reading to "now" is an ESTIMATE (it includes any purchase since), so it's dashed.
            val last = model.past.last()
            drawLine(accent, Offset(xAt(last.timestamp), yAt(last.unitsRemaining)), nowPoint, strokeWidth = 2.5.dp.toPx(), pathEffect = dashed)
        }

        // ---- ESTIMATED future: a dashed line down to zero ----
        val centreEndDays = min(model.daysRemaining, model.futureDays)
        val centreEnd = Offset(xDays(centreEndDays), yAt(model.unitsAt(centreEndDays, model.daysRemaining)))
        drawLine(accent, nowPoint, centreEnd, strokeWidth = 2.5.dp.toPx(), pathEffect = dashed)

        // The estimated run-out point (a hollow ring = estimated)
        if (model.daysRemaining <= model.futureDays) {
            drawCircle(accent, radius = 6.dp.toPx(), center = Offset(xDays(model.daysRemaining), baseline), style = Stroke(2.dp.toPx()))
        }

        // ---- A faint vertical line at "now" ----
        drawLine(gridColor.copy(alpha = 0.35f), Offset(nowPoint.x, topPad), Offset(nowPoint.x, baseline), strokeWidth = 1.dp.toPx(), pathEffect = dashed)

        // ---- The selection line ----
        selectedFraction?.let { f ->
            val x = leftPad + f * plotW
            drawLine(accent, Offset(x, topPad), Offset(x, baseline), strokeWidth = 1.5.dp.toPx())
        }

        // ---- X-axis labels: start, "Now", end ----
        val dateStyle = labelStyle
        val nowLabel = textMeasurer.measure("Now", dateStyle)
        drawText(nowLabel, topLeft = Offset(nowPoint.x - nowLabel.size.width / 2f, baseline + 6.dp.toPx()))

        // Skip the start label if "now" is so close to the left edge that they'd overlap.
        if (nowPoint.x - leftPad > 64.dp.toPx()) {
            val start = textMeasurer.measure(model.windowStart.atZone(DisplayZone).format(shortFormat()), dateStyle)
            drawText(start, topLeft = Offset(leftPad, baseline + 6.dp.toPx()))
        }
        val end = textMeasurer.measure(model.windowEnd.atZone(DisplayZone).format(shortFormat()), dateStyle)
        drawText(end, topLeft = Offset(size.width - end.size.width, baseline + 6.dp.toPx()))
    }

    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MeasuredBadge(measured = true)
        MeasuredBadge(measured = false)
    }
    Spacer(Modifier.height(8.dp))
    Text(sentence, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    Spacer(Modifier.height(4.dp))
    Text(
        "The solid line is your meter readings. The dashed line and shaded area are estimates, and the shaded area shows the best-to-worst case.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}