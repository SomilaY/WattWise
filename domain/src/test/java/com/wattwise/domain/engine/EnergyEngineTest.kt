package com.wattwise.domain.engine

import com.wattwise.domain.model.Appliance
import com.wattwise.domain.model.ApplianceType
import com.wattwise.domain.model.DataKind
import com.wattwise.domain.model.Purchase
import com.wattwise.domain.model.Reading
import com.wattwise.domain.model.AlertType
import com.wattwise.domain.model.MeterType
import com.wattwise.domain.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class EnergyEngineTest {

    // UTC keeps the dates in these tests easy to reason about.
    private val engine = EnergyEngine(ZoneOffset.UTC)

    private fun at(isoDate: String) = Instant.parse("${isoDate}T00:00:00Z")
    private fun reading(date: String, units: Double) = Reading(timestamp = at(date), unitsRemaining = units)
    private fun day(date: LocalDate, kwh: Double) = DailyUsage(date, kwh, DataKind.MEASURED, 1.0)

    @Test
    fun `usage between readings adds back purchases`() {
        // 100 kWh -> buy 20 -> 60 kWh left, so 100 + 20 - 60 = 60 kWh used over 2 days
        val readings = listOf(reading("2026-11-01", 100.0), reading("2026-11-03", 60.0))
        val purchases = listOf(Purchase(timestamp = at("2026-11-02"), amountRand = 60.0, unitsBought = 20.0))

        val intervals = engine.buildIntervals(readings, purchases)

        assertEquals(1, intervals.size)
        assertEquals(60.0, intervals[0].kwh, 0.001)

        val average = engine.averageDailyConsumption(intervals, now = at("2026-11-03"))
        assertNotNull(average)
        assertEquals(30.0, average!!.kwhPerDay, 0.001)
    }

    @Test
    fun `a reading higher than the one before it with no purchase is flagged`() {
        val readings = listOf(
            Reading(id = 1, timestamp = at("2026-11-01"), unitsRemaining = 100.0),
            Reading(id = 2, timestamp = at("2026-11-03"), unitsRemaining = 60.0),
            Reading(id = 3, timestamp = at("2026-11-05"), unitsRemaining = 90.0),    // went UP by 30 with no explanation
        )
        assertEquals(setOf(3L), engine.inconsistentReadingIds(readings, emptyList()))

        // Add the missing purchase (40 kWh on the 4th) and the rise makes sense: 60 + 40 - 90 = 10 used.
        val purchases = listOf(Purchase(timestamp = at("2026-11-04"), amountRand = 100.0, unitsBought = 40.0))
        assertEquals(emptySet<Long>(), engine.inconsistentReadingIds(readings, purchases))
    }

    @Test
    fun `forecast predicts run-out date from steady usage`() {
        // 100 -> 50 over 5 days = 10 kWh/day. 50 kWh left = 5 days to go.
        val readings = listOf(reading("2026-11-01", 100.0), reading("2026-11-06", 50.0))

        val result = engine.forecast(readings, emptyList(), emptyList(), now = at("2026-11-06"))

        assertTrue(result is Forecast.Available)
        result as Forecast.Available
        assertEquals(10.0, result.dailyRateKwh, 0.001)
        assertEquals(5.0, result.daysRemaining, 0.001)
        assertEquals(at("2026-11-11"), result.depletionAt)
        assertEquals(RateBasis.READINGS, result.rateBasis)
        assertTrue(result.confidence.reasons.isNotEmpty())
    }

    @Test
    fun `forecast is honest when there is no data`() {
        val result = engine.forecast(emptyList(), emptyList(), emptyList(), now = at("2026-11-06"))
        assertTrue(result is Forecast.Unavailable)
    }

    @Test
    fun `single reading falls back to appliances with low confidence`() {
        val kettle = Appliance(name = "Kettle", type = ApplianceType.KETTLE, watts = 2000, hoursPerDay = 1.0)
        val result = engine.forecast(listOf(reading("2026-11-06", 40.0)), emptyList(), listOf(kettle), now = at("2026-11-06"))

        result as Forecast.Available
        assertEquals(RateBasis.APPLIANCE_ESTIMATE, result.rateBasis)
        assertEquals(ConfidenceLevel.LOW, result.confidence.level)
        assertEquals(20.0, result.daysRemaining, 0.001)   // 40 kWh / 2 kWh per day
    }

    @Test
    fun `rising trend is detected`() {
        val today = LocalDate.of(2026, 11, 15)
        // Days Nov 1-7 at 10 kWh, Nov 8-14 at 15 kWh: that's +50%
        val daily = (1..14).map { day(LocalDate.of(2026, 11, it), if (it <= 7) 10.0 else 15.0) }

        val trend = engine.detectTrend(daily, today)

        assertNotNull(trend)
        assertEquals(TrendDirection.RISING, trend!!.direction)
        assertEquals(50.0, trend.percentChange, 0.001)
    }

    @Test
    fun `spike day is flagged as an anomaly`() {
        val today = LocalDate.of(2026, 11, 12)
        // Ten normal days (9.5 or 10.5 kWh), then a 30 kWh day
        val normal = (1..10).map { day(LocalDate.of(2026, 11, it), if (it % 2 == 0) 9.5 else 10.5) }
        val daily = normal + day(LocalDate.of(2026, 11, 11), 30.0)

        val anomaly = engine.detectAnomaly(daily, today)

        assertNotNull(anomaly)
        assertEquals(AnomalyType.SPIKE, anomaly!!.type)
    }

    @Test
    fun `anomaly needs enough history`() {
        val daily = (1..5).map { day(LocalDate.of(2026, 11, it), 10.0) }
        assertNull(engine.detectAnomaly(daily, LocalDate.of(2026, 11, 7)))
    }

    @Test
    fun `today usage adds an estimated tail after the last reading`() {
        // 10 kWh/day. Last reading was at midnight; it's now noon, so 12 hours of guessing = 5 kWh.
        val readings = listOf(reading("2026-11-01", 100.0), reading("2026-11-06", 50.0))
        val intervals = engine.buildIntervals(readings, emptyList())

        val today = engine.todayUsage(intervals, at("2026-11-06"), 10.0, Instant.parse("2026-11-06T12:00:00Z"))

        assertNotNull(today)
        assertEquals(5.0, today!!.kwh, 0.001)
        assertEquals(DataKind.ESTIMATED, today.kind)
    }

    @Test
    fun `today usage is measured when readings cover the day so far`() {
        // 3 kWh used between midnight and 06:00, and it is exactly 06:00 now.
        val readings = listOf(
            reading("2026-11-06", 50.0),
            Reading(timestamp = Instant.parse("2026-11-06T06:00:00Z"), unitsRemaining = 47.0),
        )
        val intervals = engine.buildIntervals(readings, emptyList())
        val now = Instant.parse("2026-11-06T06:00:00Z")

        val today = engine.todayUsage(intervals, now, 12.0, now)

        assertEquals(3.0, today!!.kwh, 0.001)
        assertEquals(DataKind.MEASURED, today.kind)
    }

    @Test
    fun `daily chart leaves gaps for days without data`() {
        val daily = listOf(DailyUsage(LocalDate.of(2026, 11, 14), 8.0, DataKind.MEASURED, 1.0))

        val chart = engine.dailyChart(daily, today = LocalDate.of(2026, 11, 15), days = 3)

        assertEquals(3, chart.size)
        assertNull(chart[0].value)                    // 13 Nov: no data
        assertEquals(8.0, chart[1].value!!, 0.001)    // 14 Nov
        assertEquals(DataKind.MEASURED, chart[1].kind)
        assertNull(chart[2].value)                    // 15 Nov: no data yet
    }

    @Test
    fun `weekly spend sums purchases into seven-day windows, oldest first`() {
        val purchases = listOf(
            Purchase(timestamp = at("2026-11-14"), amountRand = 100.0, unitsBought = 40.0),
            Purchase(timestamp = at("2026-11-10"), amountRand = 50.0, unitsBought = 20.0),
            Purchase(timestamp = at("2026-11-01"), amountRand = 200.0, unitsBought = 80.0),
        )

        val chart = engine.weeklySpendChart(purchases, now = at("2026-11-15"))

        // Windows: 22-28 Oct, 26 Oct-1 Nov... (oldest first) -> 0, 200, 0, 150
        assertEquals(listOf(0.0, 200.0, 0.0, 150.0), chart.map { it.value })
    }

    @Test
    fun `seven day series has one bar per day ending yesterday`() {
        // Days 8-14 Nov all used 10 kWh. Today is 15 Nov, so the window is exactly those 7 days.
        val daily = (8..14).map { day(LocalDate.of(2026, 11, it), 10.0) }

        val series = engine.usageSeries(daily, today = LocalDate.of(2026, 11, 15), range = ChartRange.SEVEN_DAYS)

        assertEquals(7, series.size)
        assertTrue(series.all { it.value == 10.0 && it.kind == DataKind.MEASURED && it.isComplete })
        assertEquals(LocalDate.of(2026, 11, 14), series.last().end)
    }

    @Test
    fun `weekly bar with too little data shows no value`() {
        // Last week (6-12 Nov) is complete. The week before has only 3 of 7 days: not enough to trust.
        val daily = (6..12).map { day(LocalDate.of(2026, 11, it), 10.0) } +
                (3..5).map { day(LocalDate.of(2026, 11, it), 10.0) }

        val series = engine.usageSeries(daily, today = LocalDate.of(2026, 11, 13), range = ChartRange.NINETY_DAYS)

        assertEquals(13, series.size)
        assertEquals(70.0, series.last().value!!, 0.001)
        assertNull(series[11].value)                      // 30 Oct - 5 Nov: only 3 days
        assertEquals(3, series[11].daysWithData)
    }

    @Test
    fun `twelve month series covers calendar months up to yesterday`() {
        val series = engine.usageSeries(emptyList(), today = LocalDate.of(2026, 11, 15), range = ChartRange.TWELVE_MONTHS)

        assertEquals(12, series.size)
        assertEquals(LocalDate.of(2025, 12, 1), series.first().start)
        assertEquals(LocalDate.of(2026, 11, 1), series.last().start)
        assertEquals(LocalDate.of(2026, 11, 14), series.last().end)     // current month stops at yesterday
        assertTrue(series.all { it.value == null })
    }

    @Test
    fun `usage comparison uses per-day averages`() {
        // Previous 7 days (1-7 Nov) averaged 10. Last 7 days (8-14 Nov) averaged 15.
        val daily = (1..7).map { day(LocalDate.of(2026, 11, it), 10.0) } +
                (8..14).map { day(LocalDate.of(2026, 11, it), 15.0) }

        val comparison = engine.usageComparison(daily, today = LocalDate.of(2026, 11, 15), range = ChartRange.SEVEN_DAYS)

        assertNotNull(comparison)
        assertEquals(15.0, comparison!!.current, 0.001)
        assertEquals(10.0, comparison.previous, 0.001)
        assertEquals(50.0, comparison.percentChange!!, 0.001)
    }

    @Test
    fun `heatmap lays out weeks Monday to Sunday and blanks today onward`() {
        // Wednesday 18 Nov 2026. This week's Monday is 16 Nov, so two columns = 9-15 Nov and 16-22 Nov.
        val today = LocalDate.of(2026, 11, 18)
        val daily = listOf(day(LocalDate.of(2026, 11, 10), 8.0))

        val heatmap = engine.heatmap(daily, today, weeks = 2)

        assertEquals(2, heatmap.weeks.size)
        assertTrue(heatmap.weeks.all { it.size == 7 })
        assertEquals(LocalDate.of(2026, 11, 9), heatmap.weeks[0][0].date)       // Monday
        assertEquals(8.0, heatmap.weeks[0][1].kwh!!, 0.001)                      // Tue 10 Nov
        assertTrue(heatmap.weeks[1][2].isFuture)                                 // Wed 18 Nov = today
        assertNull(heatmap.weeks[1][2].kwh)
        assertEquals(8.0, heatmap.maxKwh, 0.001)
    }

    @Test
    fun `spend comparison totals purchases in each period`() {
        val purchases = listOf(
            Purchase(timestamp = at("2026-11-10"), amountRand = 300.0, unitsBought = 120.0),   // last 7 days
            Purchase(timestamp = at("2026-11-03"), amountRand = 200.0, unitsBought = 80.0),    // the 7 days before
        )

        val comparison = engine.spendComparison(purchases, now = at("2026-11-15"), range = ChartRange.SEVEN_DAYS)

        assertEquals(300.0, comparison!!.current, 0.001)
        assertEquals(200.0, comparison.previous, 0.001)
        assertEquals(50.0, comparison.percentChange!!, 0.001)
    }

    // ---------- helpers for the alert tests ----------
    private val alerts = AlertEvaluator(ZoneOffset.UTC)
    private val prepaid = UserSettings(meterType = MeterType.PREPAID)

    // A countdown with the given days remaining. Only the fields the rules look at matter here.
    private fun countdown(
        days: Double,
        basis: RateBasis = RateBasis.READINGS,
        level: ConfidenceLevel = ConfidenceLevel.MEDIUM,
    ) = Forecast.Available(
        lastMeasuredUnits = 50.0,
        lastReadingAt = at("2026-11-01"),
        estimatedUnitsNow = days * 10,
        dailyRateKwh = 10.0,
        rateBasis = basis,
        daysRemaining = days,
        daysRemainingRange = (days * 0.8)..(days * 1.2),
        depletionAt = at("2026-11-02").plusSeconds((days * 86_400).toLong()),
        confidence = Confidence(level, 0.6, listOf("test")),
    )

    private fun due(
        forecast: Forecast,
        settings: UserSettings = prepaid,
        anomaly: AnomalyResult? = null,
        latest: Reading? = null,
        purchases: List<Purchase> = emptyList(),
        sent: Set<String> = emptySet(),
        now: Instant = at("2026-11-02"),
    ) = alerts.evaluate(forecast, anomaly, latest, purchases, settings, sent, now)

    @Test
    fun `low electricity warns once`() {
        val result = due(countdown(days = 2.0))

        assertEquals(listOf(AlertType.LOW_ELECTRICITY), result.map { it.type })
        assertEquals("LOW:0:warn", result.single().key)
        // Already sent? Then stay quiet.
        assertTrue(due(countdown(days = 2.0), sent = setOf("LOW:0:warn")).isEmpty())
    }

    @Test
    fun `under a day left gives one urgent alert instead of the warning`() {
        val result = due(countdown(days = 0.5))

        assertEquals(1, result.size)
        assertEquals("LOW:0:urgent", result.single().key)
    }

    @Test
    fun `heads-up at five days, but not on weak confidence`() {
        assertEquals(listOf(AlertType.PREDICTED_DEPLETION), due(countdown(days = 5.0)).map { it.type })
        assertTrue(due(countdown(days = 5.0, level = ConfidenceLevel.LOW)).isEmpty())
    }

    @Test
    fun `a guess from the appliance list never raises depletion alerts`() {
        assertTrue(due(countdown(days = 1.0, basis = RateBasis.APPLIANCE_ESTIMATE)).isEmpty())
    }

    @Test
    fun `switched-off alert types and postpaid meters stay quiet`() {
        val off = prepaid.copy(disabledAlertTypes = setOf(AlertType.LOW_ELECTRICITY))
        assertTrue(due(countdown(days = 2.0), settings = off).isEmpty())

        val postpaid = UserSettings(meterType = MeterType.POSTPAID)
        assertTrue(due(countdown(days = 2.0), settings = postpaid).isEmpty())
    }

    @Test
    fun `missing reading nudges only after the threshold`() {
        val latest = Reading(timestamp = at("2026-11-01"), unitsRemaining = 40.0)
        val none = Forecast.Unavailable("not enough data")

        // 4 days old (threshold is 3): nudge. 2 days old: nothing.
        assertEquals(listOf(AlertType.MISSING_READING), due(none, latest = latest, now = at("2026-11-05")).map { it.type })
        assertTrue(due(none, latest = latest, now = at("2026-11-03")).isEmpty())
    }

    @Test
    fun `a recent spike alerts but an old one does not`() {
        val none = Forecast.Unavailable("not enough data")
        val recent = AnomalyResult(LocalDate.of(2026, 11, 14), 20.0, 10.0, 5.0, AnomalyType.SPIKE)
        val old = recent.copy(date = LocalDate.of(2026, 11, 10))

        assertEquals(listOf(AlertType.CONSUMPTION_SPIKE), due(none, anomaly = recent, now = at("2026-11-15")).map { it.type })
        assertTrue(due(none, anomaly = old, now = at("2026-11-15")).isEmpty())
    }

    @Test
    fun `purchase reminder follows the user's own habit`() {
        // Bought every 10 days: 1 Oct, 11 Oct, 21 Oct. On 1 Nov it's been 11 days. That's past the usual gap.
        val purchases = listOf("2026-10-01", "2026-10-11", "2026-10-21").map {
            Purchase(timestamp = at(it), amountRand = 200.0, unitsBought = 80.0)
        }
        assertEquals(10.0, alerts.typicalPurchaseGapDays(purchases)!!, 0.001)

        val result = due(countdown(days = 20.0), purchases = purchases, now = at("2026-11-01"))
        assertEquals(listOf(AlertType.UPCOMING_PURCHASE), result.map { it.type })
    }

    @Test
    fun `lifespan level follows the traffic-light thresholds`() {
        assertEquals(LifespanLevel.HEALTHY, Lifespan.levelFor(10.0))
        assertEquals(LifespanLevel.HEALTHY, Lifespan.levelFor(7.0))       // exactly 7 counts as healthy
        assertEquals(LifespanLevel.CAUTION, Lifespan.levelFor(3.0))       // exactly 3 counts as caution
        assertEquals(LifespanLevel.CRITICAL, Lifespan.levelFor(2.99))
    }
}