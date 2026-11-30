package com.wattwise.domain.engine

import com.wattwise.domain.model.Appliance
import com.wattwise.domain.model.DataKind
import java.time.Instant
import java.time.LocalDate
import com.wattwise.domain.model.Reading


// ---------------------------------------------------------------
// CONFIDENCE: how much the engine trusts its own prediction.
// Like the car saying "range is approximate" right after a cold start.
// ---------------------------------------------------------------
enum class ConfidenceLevel { LOW, MEDIUM, HIGH }

data class Confidence(
    val level: ConfidenceLevel,
    val score: Double,            // 0.0 to 1.0
    val reasons: List<String>,    // Plain-English "why", shown to the user
)

// How much electricity was used between two meter readings.
data class UsageInterval(
    val start: Instant,
    val end: Instant,
    val kwh: Double,
) {
    val days: Double
        get() = java.time.Duration.between(start, end).seconds / 86_400.0
}

// Usage for one calendar day.
data class DailyUsage(
    val date: LocalDate,
    val kwh: Double,
    val kind: DataKind,      // MEASURED if from a short interval, ESTIMATED if spread over many days
    val coverage: Double,    // 0.0-1.0: how much of this day our readings actually cover
) {
    // The first and last days of a reading period are usually partial.
    // Statistics (trends, anomalies) only trust days that are essentially complete.
    val isFullDay: Boolean get() = coverage >= 0.95
}

data class AverageUsage(
    val kwhPerDay: Double,
    val coveredDays: Double,  // How many days of history this average is based on
)

enum class TrendDirection { RISING, FALLING, STABLE }

data class TrendResult(
    val direction: TrendDirection,
    val percentChange: Double,   // e.g. +18.0 means "18% higher than the week before"
)

enum class AnomalyType { SPIKE, UNUSUALLY_LOW, NORMAL }

data class AnomalyResult(
    val date: LocalDate,
    val kwh: Double,
    val baselineKwh: Double,     // What a "normal" day looks like for this household
    val zScore: Double,          // How many "normal wobbles" away from usual
    val type: AnomalyType,
)

// One row of the "which appliance costs most" ranking.
data class ApplianceShare(
    val appliance: Appliance,
    val dailyKwh: Double,
    val sharePercent: Double,
    val dailyCostRand: Double,
)

// Where the daily-usage rate came from. The UI uses this to
// show a "Measured" or "Estimated" badge.
enum class RateBasis { READINGS, APPLIANCE_ESTIMATE }

// ---------------------------------------------------------------
// FORECAST: either we can predict, or we honestly say we can't.
// "Unavailable" is what powers the friendly empty states.
// ---------------------------------------------------------------
sealed interface Forecast {

    data class Unavailable(val reason: String) : Forecast

    data class Available(
        val lastMeasuredUnits: Double,
        val lastReadingAt: Instant,
        val estimatedUnitsNow: Double,        // ESTIMATE, not a meter value
        val dailyRateKwh: Double,
        val rateBasis: RateBasis,
        val daysRemaining: Double,
        val daysRemainingRange: ClosedFloatingPointRange<Double>,  // best case..worst case, shown as a range
        val depletionAt: Instant,
        val confidence: Confidence,
    ) : Forecast
}

// Everything the dashboard needs, in one package.
data class EnergySnapshot(
    val forecast: Forecast,
    val latestReading: Reading?,
    val averageDailyKwh: Double?,          // 30-day average
    val recentAverage: AverageUsage?,      // 7-day average (powers the "forecast could shift" insight)
    val todayUsage: TodayUsage?,
    val spendLast30DaysRand: Double,
    val costPerKwh: Double,
    val trend: TrendResult?,
    val anomaly: AnomalyResult?,
    val applianceBreakdown: List<ApplianceShare>,
    val charts: MiniCharts,
)

// How much was used "so far today", plus whether that's measured or estimated.
// How much was used "so far today", plus whether that's measured or estimated.
data class TodayUsage(val kwh: Double, val kind: DataKind)

// One bar in a chart. value == null means "no data for this period".
data class ChartPoint(
    val endDate: LocalDate,      // the last day this bar covers
    val value: Double?,
    val kind: DataKind,
)

data class MiniCharts(
    val daily: List<ChartPoint>,          // last 14 days, oldest first
    val weeklyUsage: List<ChartPoint>,    // four 7-day windows ending yesterday, oldest first
    val weeklySpend: List<ChartPoint>,    // four 7-day windows ending today, oldest first
)

// The four time filters. periodDays drives the "this period vs the one before" comparison.
enum class ChartRange(val periodDays: Int) {
    SEVEN_DAYS(7),
    THIRTY_DAYS(30),
    NINETY_DAYS(90),
    TWELVE_MONTHS(365),
}

// One bar: a day, a week, or a month. The same shape serves usage AND spending.
data class PeriodBucket(
    val start: LocalDate,
    val end: LocalDate,              // last day covered (inclusive)
    val value: Double?,              // null = not enough data for this bar
    val kind: DataKind,              // MEASURED only if every day was fully measured
    val daysWithData: Int,
    val totalDays: Int,
) {
    val isComplete: Boolean get() = daysWithData == totalDays
}

// "This period vs the one before it."
data class PeriodComparison(
    val current: Double,
    val previous: Double,
    val percentChange: Double?,      // null when the previous period was zero (can't divide by it)
    val kind: DataKind,
)

// Headline numbers for the selected range.
data class RangeSummary(
    val totalKwh: Double,
    val averagePerDay: Double,
    val daysWithData: Int,
    val peak: PeriodBucket?,
    val kind: DataKind,
)

// One square on the heatmap.
data class HeatCell(
    val date: LocalDate,
    val kwh: Double?,          // null = no data
    val kind: DataKind,
    val isFuture: Boolean,     // today and later: drawn as blank
)

// weeks = columns (oldest first), each with 7 cells (Monday to Sunday).
data class Heatmap(
    val weeks: List<List<HeatCell>>,
    val maxKwh: Double,        // the darkest square, which sets the colour scale
)
