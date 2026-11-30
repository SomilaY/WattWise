package com.wattwise.domain.engine

import com.wattwise.domain.model.Appliance
import com.wattwise.domain.model.DataKind
import com.wattwise.domain.model.Purchase
import com.wattwise.domain.model.Reading
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class EnergyEngine(
    // South African time by default. Tests pass UTC to keep dates simple.
    private val zone: ZoneId = ZoneId.of("Africa/Johannesburg"),
) {

    private companion object {
        const val SECONDS_PER_DAY = 86_400.0
        const val MIN_USABLE_RATE_KWH = 0.05   // Below this, "days remaining" is meaningless
    }

    // =============================================================
    // STEP A: Usage between consecutive readings
    // =============================================================
    // Usage between two consecutive readings, or null when the numbers don't make sense.
    // Rule: a purchase counts toward the stretch where a.time < purchase.time <= b.time
    // (a reading taken after a purchase already includes it).
    private fun usageBetween(a: Reading, b: Reading, purchases: List<Purchase>): Double? {
        if (!b.timestamp.isAfter(a.timestamp)) return null       // same moment: tells us nothing

        val unitsBought = purchases
            .filter { it.timestamp.isAfter(a.timestamp) && !it.timestamp.isAfter(b.timestamp) }
            .sumOf { it.unitsBought }

        val used = a.unitsRemaining + unitsBought - b.unitsRemaining
        return if (used < 0) null else used      // negative usage is impossible, so ignore this stretch
    }

    fun buildIntervals(readings: List<Reading>, purchases: List<Purchase>): List<UsageInterval> =
        readings.sortedBy { it.timestamp }.zipWithNext().mapNotNull { (a, b) ->
            usageBetween(a, b, purchases)?.let { used -> UsageInterval(a.timestamp, b.timestamp, used) }
        }

    // The ids of readings that are HIGHER than the one before them with no purchase to explain it.
    // The engine ignores those stretches, so History warns the user about them.
    fun inconsistentReadingIds(readings: List<Reading>, purchases: List<Purchase>): Set<Long> =
        readings.sortedBy { it.timestamp }.zipWithNext().mapNotNull { (a, b) ->
            if (b.timestamp.isAfter(a.timestamp) && usageBetween(a, b, purchases) == null) b.id else null
        }.toSet()

    // =============================================================
    // STEP B: Average daily consumption over the last N days
    // =============================================================
    // If an interval only partly falls inside the window, we count
    // only the matching share of its kWh and its days.
    fun averageDailyConsumption(
        intervals: List<UsageInterval>,
        now: Instant,
        windowDays: Int = 30,
    ): AverageUsage? {
        val windowStart = now.minus(Duration.ofDays(windowDays.toLong()))
        var totalKwh = 0.0
        var totalDays = 0.0

        for (interval in intervals) {
            val overlapStart = maxOf(interval.start, windowStart)
            val overlapEnd = minOf(interval.end, now)
            if (!overlapEnd.isAfter(overlapStart)) continue

            val overlapDays = Duration.between(overlapStart, overlapEnd).seconds / SECONDS_PER_DAY
            val share = overlapDays / interval.days
            totalKwh += interval.kwh * share
            totalDays += overlapDays
        }

        // Less than ~15 minutes of data? Not enough to say anything.
        if (totalDays < 0.01) return null
        return AverageUsage(kwhPerDay = totalKwh / totalDays, coveredDays = totalDays)
    }

    // =============================================================
    // STEP C: Turn intervals into a day-by-day series (also feeds charts later)
    // =============================================================
    // A 3-day interval of 30 kWh is spread evenly: 10 kWh on each day.
    // Spread days are labelled ESTIMATED, because we don't actually
    // know the day-by-day split, only the total.
    fun dailyUsage(intervals: List<UsageInterval>): List<DailyUsage> {
        val kwhByDay = sortedMapOf<LocalDate, Double>()
        val coveredSecondsByDay = mutableMapOf<LocalDate, Double>()
        val kindByDay = mutableMapOf<LocalDate, DataKind>()

        for (interval in intervals) {
            val totalSeconds = Duration.between(interval.start, interval.end).seconds.toDouble()
            if (totalSeconds <= 0) continue

            val kind = if (interval.days > 1.5) DataKind.ESTIMATED else DataKind.MEASURED
            val endZoned = interval.end.atZone(zone)
            var cursor = interval.start.atZone(zone)

            // Walk forward one calendar day at a time, slicing the interval.
            while (cursor.toInstant().isBefore(interval.end)) {
                val date = cursor.toLocalDate()
                val nextMidnight = date.plusDays(1).atStartOfDay(zone)
                val sliceEnd = if (nextMidnight.toInstant().isBefore(interval.end)) nextMidnight else endZoned
                val sliceSeconds = Duration.between(cursor, sliceEnd).seconds.toDouble()
                if (sliceSeconds <= 0) break

                kwhByDay.merge(date, interval.kwh * (sliceSeconds / totalSeconds), Double::plus)
                coveredSecondsByDay.merge(date, sliceSeconds, Double::plus)
                // If ANY contributing interval was spread out, the whole day is ESTIMATED.
                kindByDay.merge(date, kind) { old, new ->
                    if (old == DataKind.ESTIMATED || new == DataKind.ESTIMATED) DataKind.ESTIMATED else DataKind.MEASURED
                }
                cursor = sliceEnd
            }
        }

        return kwhByDay.map { (date, kwh) ->
            DailyUsage(
                date = date,
                kwh = kwh,
                kind = kindByDay.getValue(date),
                coverage = min((coveredSecondsByDay[date] ?: 0.0) / SECONDS_PER_DAY, 1.0),
            )
        }
    }

    // =============================================================
    // STEP D: The forecast (the Electricity Lifespan Countdown)
    // =============================================================
    fun forecast(
        readings: List<Reading>,
        purchases: List<Purchase>,
        appliances: List<Appliance>,
        now: Instant,
    ): Forecast {
        val latest = readings.maxByOrNull { it.timestamp }
            ?: return Forecast.Unavailable("Add your current meter reading to see your countdown.")

        val intervals = buildIntervals(readings, purchases)
        val measured = averageDailyConsumption(intervals, now)
        val applianceRate = appliances.sumOf { it.estimatedDailyKwh }

        // Prefer real history. Fall back to appliance guesses. Else give up honestly.
        val rate: Double
        val basis: RateBasis
        val coveredDays: Double
        when {
            measured != null -> {
                rate = measured.kwhPerDay; basis = RateBasis.READINGS; coveredDays = measured.coveredDays
            }
            applianceRate > 0 -> {
                rate = applianceRate; basis = RateBasis.APPLIANCE_ESTIMATE; coveredDays = 0.0
            }
            else -> return Forecast.Unavailable(
                "Add a second reading (or your appliances) so WattWise can learn your usage."
            )
        }

        if (rate < MIN_USABLE_RATE_KWH) {
            return Forecast.Unavailable("Your recorded usage is too low to predict a run-out date.")
        }

        // Units right now = last reading + purchases since - projected usage since.
        val boughtSince = purchases
            .filter { it.timestamp.isAfter(latest.timestamp) && !it.timestamp.isAfter(now) }
            .sumOf { it.unitsBought }
        val daysSince = max(0.0, Duration.between(latest.timestamp, now).seconds / SECONDS_PER_DAY)
        val unitsNow = max(0.0, latest.unitsRemaining + boughtSince - rate * daysSince)

        // How much does daily usage wobble? This sets the width of the range.
        val today = now.atZone(zone).toLocalDate()
        val recentFullDays = dailyUsage(intervals)
            .filter { it.isFullDay && it.date.isBefore(today) && it.date.isAfter(today.minusDays(31)) }
            .map { it.kwh }
        val rawSpread = if (recentFullDays.size >= 3) stdDev(recentFullDays, mean(recentFullDays)) else rate * 0.5
        val spread = max(rawSpread, rate * 0.05)     // Never claim perfect certainty

        val worstRate = rate + spread
        val bestRate = max(rate - spread, rate * 0.25)

        val daysRemaining = unitsNow / rate
        val range = (unitsNow / worstRate)..(unitsNow / bestRate)

        return Forecast.Available(
            lastMeasuredUnits = latest.unitsRemaining,
            lastReadingAt = latest.timestamp,
            estimatedUnitsNow = unitsNow,
            dailyRateKwh = rate,
            rateBasis = basis,
            daysRemaining = daysRemaining,
            daysRemainingRange = range,
            depletionAt = now.plusSeconds((daysRemaining * SECONDS_PER_DAY).toLong()),
            confidence = buildConfidence(basis, coveredDays, spread / rate, daysSince),
        )
    }

    // Confidence = 50% "how much history", 25% "how steady", 25% "how fresh".
    private fun buildConfidence(
        basis: RateBasis,
        coveredDays: Double,
        variability: Double,    // spread relative to the average
        readingAgeDays: Double,
    ): Confidence {
        if (basis == RateBasis.APPLIANCE_ESTIMATE) {
            return Confidence(
                level = ConfidenceLevel.LOW,
                score = 0.2,
                reasons = listOf("No meter history yet, so this uses your appliance list. Add readings to improve it."),
            )
        }

        val history = min(coveredDays / 14.0, 1.0)
        val steadiness = 1.0 - min(variability, 1.0)
        val freshness = 1.0 - min(readingAgeDays / 7.0, 1.0)
        val score = 0.5 * history + 0.25 * steadiness + 0.25 * freshness

        val reasons = buildList {
            add(
                if (coveredDays < 14) "Based on ${coveredDays.toInt()} days of readings (14+ days gives the best accuracy)"
                else "Based on ${coveredDays.toInt()} days of readings"
            )
            add(if (variability > 0.5) "Your daily usage varies a lot" else "Your daily usage is fairly steady")
            add(
                if (readingAgeDays >= 2) "Your last reading is ${readingAgeDays.toInt()} days old"
                else "Your last reading is recent"
            )
        }

        val level = when {
            score >= 0.7 -> ConfidenceLevel.HIGH
            score >= 0.4 -> ConfidenceLevel.MEDIUM
            else -> ConfidenceLevel.LOW
        }
        return Confidence(level, score, reasons)
    }

    // =============================================================
    // STEP E: Trend detection (this week vs last week)
    // =============================================================
    fun detectTrend(daily: List<DailyUsage>, today: LocalDate): TrendResult? {
        val full = daily.filter { it.isFullDay && it.date.isBefore(today) }
        val recent = full.filter { it.date in today.minusDays(7)..today.minusDays(1) }.map { it.kwh }
        val prior = full.filter { it.date in today.minusDays(14)..today.minusDays(8) }.map { it.kwh }

        // Need at least 4 solid days in each week to compare fairly.
        if (recent.size < 4 || prior.size < 4) return null

        val priorAvg = mean(prior)
        if (priorAvg < 0.01) return null

        val change = (mean(recent) - priorAvg) / priorAvg * 100.0
        val direction = when {
            change >= 10.0 -> TrendDirection.RISING
            change <= -10.0 -> TrendDirection.FALLING
            else -> TrendDirection.STABLE
        }
        return TrendResult(direction, change)
    }

    // =============================================================
    // STEP F: Anomaly detection (was yesterday unusual?)
    // =============================================================
    // We compare the latest complete day to the previous 4 weeks.
    // "z-score" = how many normal wobbles away from usual. Beyond 2 is unusual.
    fun detectAnomaly(daily: List<DailyUsage>, today: LocalDate): AnomalyResult? {
        val full = daily.filter { it.isFullDay && it.date.isBefore(today) }.sortedBy { it.date }
        if (full.size < 8) return null        // Not enough history to know what "normal" is

        val latest = full.last()
        val baseline = full.dropLast(1).takeLast(28).map { it.kwh }
        val baseMean = mean(baseline)
        // Floor the wobble at 10% of the mean so very steady homes don't trigger false alarms.
        val spread = max(stdDev(baseline, baseMean), baseMean * 0.1)
        if (spread < 1e-6) return null

        val z = (latest.kwh - baseMean) / spread
        val type = when {
            z >= 2.0 -> AnomalyType.SPIKE
            z <= -2.0 -> AnomalyType.UNUSUALLY_LOW
            else -> AnomalyType.NORMAL
        }
        return AnomalyResult(latest.date, latest.kwh, baseMean, z, type)
    }

    // =============================================================
    // STEP G: Money
    // =============================================================
    fun spendLast30Days(purchases: List<Purchase>, now: Instant): Double =
        purchases
            .filter { it.timestamp.isAfter(now.minus(Duration.ofDays(30))) && !it.timestamp.isAfter(now) }
            .sumOf { it.amountRand }

    // What you REALLY pay per kWh, from the last 90 days of purchases
    // (fixed charges and levies included). Falls back to the tariff the user typed in.
    fun effectiveCostPerKwh(purchases: List<Purchase>, now: Instant, fallback: Double): Double {
        val recent = purchases.filter {
            it.timestamp.isAfter(now.minus(Duration.ofDays(90))) && !it.timestamp.isAfter(now)
        }
        val kwh = recent.sumOf { it.unitsBought }
        return if (kwh > 0) recent.sumOf { it.amountRand } / kwh else fallback
    }

    // =============================================================
    // STEP H: Appliance ranking. Always ESTIMATED (hours are guesses).
    // =============================================================
    fun applianceBreakdown(appliances: List<Appliance>, costPerKwh: Double): List<ApplianceShare> {
        val total = appliances.sumOf { it.estimatedDailyKwh }
        if (total <= 0) return emptyList()
        return appliances
            .map {
                ApplianceShare(
                    appliance = it,
                    dailyKwh = it.estimatedDailyKwh,
                    sharePercent = it.estimatedDailyKwh / total * 100.0,
                    dailyCostRand = it.estimatedDailyKwh * costPerKwh,
                )
            }
            .sortedByDescending { it.dailyKwh }
    }

    // =============================================================
    // STEP I: "Today's usage so far"
    // =============================================================
    // Two parts added together:
    //   1. MEASURED: usage from readings that fall inside today.
    //   2. ESTIMATED: the time since the last reading, at your typical daily rate.
    // The tail is almost always present (nobody reads the meter every minute),
    // so today's number is usually labelled ESTIMATED. That's the honest label.
    fun todayUsage(
        intervals: List<UsageInterval>,
        lastReadingAt: Instant?,
        dailyRate: Double?,
        now: Instant,
    ): TodayUsage? {
        val startOfToday = now.atZone(zone).toLocalDate().atStartOfDay(zone).toInstant()

        var measuredKwh = 0.0
        var spreadOverManyDays = false
        for (interval in intervals) {
            val overlapStart = maxOf(interval.start, startOfToday)
            val overlapEnd = minOf(interval.end, now)
            if (!overlapEnd.isAfter(overlapStart)) continue     // this interval isn't in today

            // Only the share of the interval that falls inside today counts.
            val share = Duration.between(overlapStart, overlapEnd).seconds.toDouble() /
                Duration.between(interval.start, interval.end).seconds
            measuredKwh += interval.kwh * share
            if (interval.days > 1.5) spreadOverManyDays = true   // we only know the total, not today's slice
        }

        // From where does the "guess" start? After the last reading, or from midnight if that's older.
        val coveredUntil =
            if (lastReadingAt != null && lastReadingAt.isAfter(startOfToday)) lastReadingAt else startOfToday
        val tailDays = max(0.0, Duration.between(coveredUntil, now).seconds / SECONDS_PER_DAY)

        if (dailyRate == null && measuredKwh == 0.0) return null    // nothing to base a number on

        val kind = if (spreadOverManyDays || tailDays * 24.0 > 0.25) DataKind.ESTIMATED else DataKind.MEASURED
        return TodayUsage(measuredKwh + (dailyRate ?: 0.0) * tailDays, kind)
    }

    // =============================================================
    // STEP J: Mini-chart data
    // =============================================================

    // Last N days, one bar per day. A day with no data, or a partial or spread
    // day, is labelled ESTIMATED so the chart draws it "outlined".
    fun dailyChart(daily: List<DailyUsage>, today: LocalDate, days: Int = 14): List<ChartPoint> {
        val byDate = daily.associateBy { it.date }
        return (days - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val day = byDate[date]
            val measured = day != null && day.kind == DataKind.MEASURED && day.isFullDay
            ChartPoint(date, day?.kwh, if (measured) DataKind.MEASURED else DataKind.ESTIMATED)
        }
    }

    // Four 7-day windows that END YESTERDAY (today is still in progress).
    // Fewer than 4 days of data in a window = "not enough data", so no bar
    // rather than a misleadingly small one.
    fun weeklyUsageChart(daily: List<DailyUsage>, today: LocalDate, weeks: Int = 4): List<ChartPoint> {
        val byDate = daily.associateBy { it.date }
        return (weeks - 1 downTo 0).map { w ->
            val windowEnd = today.minusDays(1L + 7L * w)
            val present = (0L..6L).mapNotNull { byDate[windowEnd.minusDays(it)] }
            val complete = present.size == 7 && present.all { it.isFullDay && it.kind == DataKind.MEASURED }
            ChartPoint(
                endDate = windowEnd,
                value = if (present.size < 4) null else present.sumOf { it.kwh },
                kind = if (complete) DataKind.MEASURED else DataKind.ESTIMATED,
            )
        }
    }

    // Money spent in four 7-day windows ending today. Purchases are things the
    // user typed in, so they're always MEASURED, and "no purchases" is a real zero.
    fun weeklySpendChart(purchases: List<Purchase>, now: Instant, weeks: Int = 4): List<ChartPoint> {
        val today = now.atZone(zone).toLocalDate()
        return (weeks - 1 downTo 0).map { w ->
            val windowEnd = today.minusDays(7L * w)
            val windowStart = windowEnd.minusDays(6)
            val total = purchases
                .filter {
                    val date = it.timestamp.atZone(zone).toLocalDate()
                    !date.isBefore(windowStart) && !date.isAfter(windowEnd)
                }
                .sumOf { it.amountRand }
            ChartPoint(windowEnd, total, DataKind.MEASURED)
        }
    }

    // =============================================================
    // STEP K: Full chart series (Energy Intelligence screen)
    // =============================================================

    // The "windows" that make up one chart: (first day, last day), oldest first.
    //   7 days    -> 7 daily bars
    //   30 days   -> 30 daily bars
    //   90 days   -> 13 weekly bars (13 x 7 = 91 days)
    //   12 months -> 12 calendar-month bars (the current month ends at `endDate`)
    private fun bucketWindows(range: ChartRange, endDate: LocalDate): List<Pair<LocalDate, LocalDate>> =
        when (range) {
            ChartRange.SEVEN_DAYS -> (6 downTo 0).map { endDate.minusDays(it.toLong()).let { d -> d to d } }
            ChartRange.THIRTY_DAYS -> (29 downTo 0).map { endDate.minusDays(it.toLong()).let { d -> d to d } }
            ChartRange.NINETY_DAYS -> (12 downTo 0).map { w ->
                val last = endDate.minusDays(7L * w)
                last.minusDays(6) to last
            }
            ChartRange.TWELVE_MONTHS -> (11 downTo 0).map { m ->
                val month = YearMonth.from(endDate).minusMonths(m.toLong())
                month.atDay(1) to minOf(month.atEndOfMonth(), endDate)
            }
        }

    // Every date from start to end, inclusive.
    private fun datesIn(start: LocalDate, end: LocalDate): List<LocalDate> {
        val count = ChronoUnit.DAYS.between(start, end).toInt() + 1
        return (0 until count).map { start.plusDays(it.toLong()) }
    }

    private fun percentChange(current: Double, previous: Double): Double? =
        if (previous > 0.01) (current - previous) / previous * 100.0 else null

    // Usage bars. Windows END YESTERDAY because today is still in progress.
    fun usageSeries(daily: List<DailyUsage>, today: LocalDate, range: ChartRange): List<PeriodBucket> {
        val byDate = daily.associateBy { it.date }
        return bucketWindows(range, today.minusDays(1)).map { (start, end) ->
            val dates = datesIn(start, end)
            val present = dates.mapNotNull { byDate[it] }

            // Need at least HALF the days, otherwise a sum would badly under-count.
            val enough = present.isNotEmpty() && present.size * 2 >= dates.size
            val complete = present.size == dates.size && present.all { it.isFullDay && it.kind == DataKind.MEASURED }

            PeriodBucket(
                start = start,
                end = end,
                value = if (enough) present.sumOf { it.kwh } else null,
                kind = if (complete) DataKind.MEASURED else DataKind.ESTIMATED,
                daysWithData = present.size,
                totalDays = dates.size,
            )
        }
    }

    // Spending bars. Windows END TODAY so a purchase you just added shows up.
    // Purchases are numbers the user typed in, so they're always MEASURED,
    // and "no purchases" is a real zero rather than missing data.
    fun spendSeries(purchases: List<Purchase>, now: Instant, range: ChartRange): List<PeriodBucket> {
        val today = now.atZone(zone).toLocalDate()
        val byDate = purchases.groupBy { it.timestamp.atZone(zone).toLocalDate() }
        return bucketWindows(range, today).map { (start, end) ->
            val dates = datesIn(start, end)
            val total = dates.sumOf { date -> byDate[date]?.sumOf { it.amountRand } ?: 0.0 }
            PeriodBucket(start, end, total, DataKind.MEASURED, dates.size, dates.size)
        }
    }

    // Average kWh per day: the last N days vs the N days before that.
    // Averages (not totals) keep the comparison fair when some days are missing.
    fun usageComparison(daily: List<DailyUsage>, today: LocalDate, range: ChartRange): PeriodComparison? {
        val n = range.periodDays
        val byDate = daily.associateBy { it.date }
        val lastDay = today.minusDays(1)
        fun window(skipDays: Int) = (0 until n).mapNotNull { byDate[lastDay.minusDays((skipDays + it).toLong())] }

        val current = window(0)
        val previous = window(n)
        if (current.size * 2 < n || previous.size * 2 < n) return null   // not enough history to compare

        val currentAvg = current.sumOf { it.kwh } / current.size
        val previousAvg = previous.sumOf { it.kwh } / previous.size
        val measured = (current + previous).all { it.isFullDay && it.kind == DataKind.MEASURED }
        return PeriodComparison(currentAvg, previousAvg, percentChange(currentAvg, previousAvg),
            if (measured) DataKind.MEASURED else DataKind.ESTIMATED)
    }

    // Rand spent: the last N days vs the N days before (totals are fine here: purchases are exact).
    fun spendComparison(purchases: List<Purchase>, now: Instant, range: ChartRange): PeriodComparison? {
        val n = range.periodDays
        val today = now.atZone(zone).toLocalDate()
        fun total(skipDays: Int): Double {
            val end = today.minusDays(skipDays.toLong())
            val start = end.minusDays((n - 1).toLong())
            return purchases
                .filter {
                    val date = it.timestamp.atZone(zone).toLocalDate()
                    !date.isBefore(start) && !date.isAfter(end)
                }
                .sumOf { it.amountRand }
        }
        val current = total(0)
        val previous = total(n)
        if (current == 0.0 && previous == 0.0) return null      // nothing to compare
        return PeriodComparison(current, previous, percentChange(current, previous), DataKind.MEASURED)
    }

    // Headline numbers for whatever range is on screen.
    fun summarise(buckets: List<PeriodBucket>): RangeSummary? {
        val withValue = buckets.filter { it.value != null }
        if (withValue.isEmpty()) return null

        val total = withValue.sumOf { it.value ?: 0.0 }
        val days = withValue.sumOf { it.daysWithData }
        val allMeasured = withValue.size == buckets.size && withValue.all { it.kind == DataKind.MEASURED }
        return RangeSummary(
            totalKwh = total,
            averagePerDay = if (days > 0) total / days else 0.0,
            daysWithData = days,
            peak = withValue.maxByOrNull { it.value ?: 0.0 },
            kind = if (allMeasured) DataKind.MEASURED else DataKind.ESTIMATED,
        )
    }

    // =============================================================
    // STEP L: Calendar heatmap (13 weeks, Monday to Sunday columns)
    // =============================================================
    fun heatmap(daily: List<DailyUsage>, today: LocalDate, weeks: Int = 13): Heatmap {
        val byDate = daily.associateBy { it.date }

        // The Monday of this week, then step back to the first column.
        val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val firstMonday = thisMonday.minusWeeks((weeks - 1).toLong())

        val columns = (0 until weeks).map { w ->
            (0 until 7).map { d ->
                val date = firstMonday.plusWeeks(w.toLong()).plusDays(d.toLong())
                val day = byDate[date]
                val isFuture = !date.isBefore(today)       // today is still in progress, so it's blank too
                val measured = day != null && day.kind == DataKind.MEASURED && day.isFullDay
                HeatCell(
                    date = date,
                    kwh = if (isFuture) null else day?.kwh,
                    kind = if (measured) DataKind.MEASURED else DataKind.ESTIMATED,
                    isFuture = isFuture,
                )
            }
        }
        return Heatmap(columns, columns.flatten().mapNotNull { it.kwh }.maxOrNull() ?: 0.0)
    }

    // =============================================================
    // ONE-CALL SUMMARY for the dashboard (now with the new pieces)
    // =============================================================
    fun snapshot(
        readings: List<Reading>,
        purchases: List<Purchase>,
        appliances: List<Appliance>,
        configuredCostPerKwh: Double,
        now: Instant,
    ): EnergySnapshot {
        val intervals = buildIntervals(readings, purchases)
        val daily = dailyUsage(intervals)
        val today = now.atZone(zone).toLocalDate()
        val cost = effectiveCostPerKwh(purchases, now, configuredCostPerKwh)

        val forecast = forecast(readings, purchases, appliances, now)
        val average = averageDailyConsumption(intervals, now)
        val latest = readings.maxByOrNull { it.timestamp }

        // Prefer the forecast's rate, since it's the same one behind the countdown.
        val rate = (forecast as? Forecast.Available)?.dailyRateKwh ?: average?.kwhPerDay

        return EnergySnapshot(
            forecast = forecast,
            latestReading = latest,
            averageDailyKwh = average?.kwhPerDay,
            recentAverage = averageDailyConsumption(intervals, now, windowDays = 7),
            todayUsage = todayUsage(intervals, latest?.timestamp, rate, now),
            spendLast30DaysRand = spendLast30Days(purchases, now),
            costPerKwh = cost,
            trend = detectTrend(daily, today),
            anomaly = detectAnomaly(daily, today),
            applianceBreakdown = applianceBreakdown(appliances, cost),
            charts = MiniCharts(
                daily = dailyChart(daily, today),
                weeklyUsage = weeklyUsageChart(daily, today),
                weeklySpend = weeklySpendChart(purchases, now),
            ),
        )
    }

    // ---- tiny maths helpers ----
    private fun mean(values: List<Double>) = values.sum() / values.size

    private fun stdDev(values: List<Double>, mean: Double) =
        sqrt(values.sumOf { (it - mean) * (it - mean) } / values.size)
}