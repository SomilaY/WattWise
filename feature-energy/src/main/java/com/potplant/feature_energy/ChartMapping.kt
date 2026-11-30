package com.wattwise.feature.energy

import com.wattwise.designsystem.charts.ChartBar
import com.wattwise.domain.engine.ChartRange
import com.wattwise.domain.engine.PeriodBucket
import com.wattwise.domain.model.DataKind
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun ChartRange.label() = when (this) {
    ChartRange.SEVEN_DAYS -> "7 days"
    ChartRange.THIRTY_DAYS -> "30 days"
    ChartRange.NINETY_DAYS -> "90 days"
    ChartRange.TWELVE_MONTHS -> "12 months"
}

// What one bar represents, for headings like "Peak week".
internal fun ChartRange.bucketNoun() = when (this) {
    ChartRange.SEVEN_DAYS, ChartRange.THIRTY_DAYS -> "day"
    ChartRange.NINETY_DAYS -> "week"
    ChartRange.TWELVE_MONTHS -> "month"
}

private val locale: Locale get() = Locale.getDefault()
private fun fmt(pattern: String) = DateTimeFormatter.ofPattern(pattern, locale)

// The short label under a bar.
private fun axisLabel(range: ChartRange, b: PeriodBucket): String = when (range) {
    ChartRange.SEVEN_DAYS -> b.start.format(fmt("EEE"))
    ChartRange.THIRTY_DAYS -> b.start.format(fmt("d"))
    ChartRange.NINETY_DAYS -> b.start.format(fmt("d MMM"))
    ChartRange.TWELVE_MONTHS -> b.start.format(fmt("MMM"))
}

// "Tue 18 Nov", "3 Nov – 9 Nov", or "Nov 2026"
private fun period(range: ChartRange, b: PeriodBucket): String = when (range) {
    ChartRange.SEVEN_DAYS, ChartRange.THIRTY_DAYS -> b.end.format(fmt("EEE d MMM"))
    ChartRange.NINETY_DAYS -> "${b.start.format(fmt("d MMM"))} – ${b.end.format(fmt("d MMM"))}"
    ChartRange.TWELVE_MONTHS -> b.start.format(fmt("MMM yyyy"))
}

// The sentence shown (and read aloud) when a bar is selected. It is open about
// measured vs estimated, and about bars that don't cover all their days.
private fun tooltip(range: ChartRange, b: PeriodBucket, valueText: (Double) -> String): String {
    val value = b.value
    val parts = mutableListOf(period(range, b))
    if (value == null) {
        parts += if (b.daysWithData > 0) "Not enough data (${b.daysWithData} of ${b.totalDays} days)" else "No data"
    } else {
        parts += valueText(value)
        parts += if (b.kind == DataKind.MEASURED) "Measured" else "Estimated"
        if (!b.isComplete) parts += "${b.daysWithData} of ${b.totalDays} days have data"
    }
    return parts.joinToString(" · ")
}

internal fun usageBars(buckets: List<PeriodBucket>, range: ChartRange): List<ChartBar> =
    buckets.map { ChartBar(axisLabel(range, it), it.value, it.kind != DataKind.MEASURED, tooltip(range, it, ::formatKwh)) }

internal fun spendBars(buckets: List<PeriodBucket>, range: ChartRange): List<ChartBar> =
    buckets.map { ChartBar(axisLabel(range, it), it.value, it.kind != DataKind.MEASURED, tooltip(range, it, ::formatRand)) }

// One sentence for screen readers.
internal fun chartSummary(title: String, bars: List<ChartBar>): String {
    val withData = bars.count { it.value != null }
    val highest = bars.filter { it.value != null }.maxByOrNull { it.value ?: 0.0 }
    return "$title. $withData of ${bars.size} bars have data." +
            (if (highest != null) " Highest: ${highest.tooltip}." else "") +
            " Use the next and previous bar actions to hear each bar."
}

internal fun axisKwh(value: Double): String = if (value >= 10) String.format(locale, "%.0f", value) else String.format(locale, "%.1f", value)
internal fun axisRand(value: Double): String = String.format(locale, "R%,.0f", value)