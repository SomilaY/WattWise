package com.wattwise.domain.engine

import com.wattwise.domain.model.AlertCandidate
import com.wattwise.domain.model.AlertType
import com.wattwise.domain.model.MeterType
import com.wattwise.domain.model.Purchase
import com.wattwise.domain.model.Reading
import com.wattwise.domain.model.UserSettings
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// Answers one question: "Is there anything worth telling this person right now?"
// It never sends anything itself. It returns the alerts that are DUE, and the
// caller decides how to deliver them. That separation is what makes it testable.
class AlertEvaluator(
    private val zone: ZoneId = ZoneId.of("Africa/Johannesburg"),
) {
    companion object {
        const val HEADS_UP_DAYS = 7.0              // the early "heads-up" starts at 7 days left
        const val MIN_PURCHASES_FOR_PATTERN = 3    // need this many purchases to know your habit
        // Quiet hours (South African time). WattWise sends nothing between these hours.
        // TESTING AT NIGHT? Set QUIET_START_HOUR = 24 and QUIET_END_HOUR = 0, then put them back.
        const val QUIET_START_HOUR = 21
        const val QUIET_END_HOUR = 7
        private const val SECONDS_PER_DAY = 86_400.0
    }

    private fun plural(count: Int, word: String) = if (count == 1) "$count $word" else "$count ${word}s"

    // The user's usual number of days between purchases (the MEDIAN, so one odd gap doesn't skew it).
    // Null until there are enough purchases to see a pattern.
    fun typicalPurchaseGapDays(purchases: List<Purchase>): Double? {
        if (purchases.size < MIN_PURCHASES_FOR_PATTERN) return null
        val gaps = purchases.map { it.timestamp }.sorted()
            .zipWithNext { a, b -> Duration.between(a, b).seconds / SECONDS_PER_DAY }
            .filter { it > 0.5 }                  // two purchases on the same day aren't a "gap"
            .sorted()
        if (gaps.size < 2) return null
        val middle = gaps.size / 2
        return if (gaps.size % 2 == 1) gaps[middle] else (gaps[middle - 1] + gaps[middle]) / 2.0
    }

    fun evaluate(
        forecast: Forecast,
        anomaly: AnomalyResult?,
        latestReading: Reading?,
        purchases: List<Purchase>,
        settings: UserSettings,
        sentKeys: Set<String>,                    // alerts we already sent
        now: Instant,
    ): List<AlertCandidate> {
        // Postpaid meters don't count down, so these alerts make no sense for them.
        if (settings.meterType == MeterType.POSTPAID) return emptyList()

        val found = mutableListOf<AlertCandidate>()
        val lowDays = settings.lowDaysThreshold.toDouble()
        val today = now.atZone(zone).toLocalDate()
        val dateFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())

        // An "episode" = the period since your latest purchase. Buying electricity starts a
        // new episode, so a new low-electricity period is allowed to alert again.
        val episode = purchases.maxOfOrNull { it.timestamp.toEpochMilli() } ?: 0L

        // Only a countdown built from REAL READINGS is trusted. Never alarm anyone over a guess.
        val countdown = (forecast as? Forecast.Available)?.takeIf { it.rateBasis == RateBasis.READINGS }

        // ---------- Low electricity, and the earlier heads-up ----------
        // Exactly one of the three tiers applies at a time, so you never get two at once.
        if (countdown != null) {
            val days = countdown.daysRemaining
            when {
                days < 1.0 -> {
                    val hours = (days * 24.0).roundToInt()
                    found += AlertCandidate(
                        AlertType.LOW_ELECTRICITY, "LOW:$episode:urgent", "Electricity is almost out",
                        if (hours <= 0) "Your units are estimated to be nearly used up. Buying electricity soon will keep the power on."
                        else "Your units are estimated to last about ${plural(hours, "hour")} more. Buying electricity soon will keep the power on.",
                    )
                }
                days < lowDays -> found += AlertCandidate(
                    AlertType.LOW_ELECTRICITY, "LOW:$episode:warn", "Electricity is getting low",
                    "About ${plural(days.roundToInt(), "day")} of electricity left at your current pace (estimate). You may want to buy soon.",
                )
                days < HEADS_UP_DAYS && countdown.confidence.level != ConfidenceLevel.LOW -> found += AlertCandidate(
                    AlertType.PREDICTED_DEPLETION, "DEPLETION:$episode", "Heads-up on your electricity",
                    "At your current pace, your units are estimated to run out around ${countdown.depletionAt.atZone(zone).format(dateFormat)}.",
                )
            }
        }

        // ---------- Upcoming purchase: based on YOUR habit, not a fixed number ----------
        val lastPurchase = purchases.maxByOrNull { it.timestamp }
        val gap = typicalPurchaseGapDays(purchases)
        if (lastPurchase != null && gap != null && gap >= 2.0) {
            val since = Duration.between(lastPurchase.timestamp, now).seconds / SECONDS_PER_DAY
            // Not already low (the low alert covers that), and not nagging forever (stop after 2x the usual gap).
            val notAlreadyLow = countdown == null || countdown.daysRemaining >= lowDays
            if (since >= gap && since <= gap * 2 && notAlreadyLow) {
                found += AlertCandidate(
                    AlertType.UPCOMING_PURCHASE, "PURCHASE:$episode", "Time to think about topping up",
                    "You usually buy electricity about every ${plural(gap.roundToInt(), "day")}, and it's been ${plural(since.roundToInt(), "day")} since your last purchase." +
                            (countdown?.let { " Your units are estimated to last about ${plural(it.daysRemaining.roundToInt(), "more day")}." } ?: ""),
                )
            }
        }

        // ---------- Consumption spike: only a recent one is worth mentioning ----------
        if (anomaly != null && anomaly.type == AnomalyType.SPIKE && !anomaly.date.isBefore(today.minusDays(2))) {
            val label = if (anomaly.date == today.minusDays(1)) "Yesterday" else anomaly.date.format(dateFormat)
            found += AlertCandidate(
                AlertType.CONSUMPTION_SPIKE, "SPIKE:${anomaly.date}", "Usage was higher than usual",
                "$label you used ${String.format(Locale.getDefault(), "%.1f", anomaly.kwh)} kWh, about " +
                        "${String.format(Locale.getDefault(), "%.1f", anomaly.kwh - anomaly.baselineKwh)} kWh more than a typical day. " +
                        "If that's unexpected, it may be worth checking which appliances were running.",
            )
        }

        // ---------- Missing reading ----------
        if (latestReading != null) {
            val ageDays = Duration.between(latestReading.timestamp, now).seconds / SECONDS_PER_DAY
            if (ageDays >= settings.missingReadingDays) {
                found += AlertCandidate(
                    AlertType.MISSING_READING, "MISSING:${latestReading.timestamp.toEpochMilli()}", "Time for a new meter reading",
                    "Your last meter reading was ${plural(ageDays.toInt(), "day")} ago. A fresh one keeps your estimate accurate.",
                )
            }
        }

        // Drop anything switched off or already sent, then put the most important first.
        return found
            .filter { it.type !in settings.disabledAlertTypes && it.key !in sentKeys }
            .sortedBy { it.type.ordinal }
    }
}