package com.wattwise.feature.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.DataBadge
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.motion.animateCountAsState
import com.wattwise.domain.engine.Forecast
import com.wattwise.domain.engine.RateBasis
import com.wattwise.domain.model.DataKind
import java.util.Locale

// One card's worth of content. `target == null` means "we can't show a number yet".
private data class Stat(
    val label: String,
    val target: Float?,
    val format: (Float) -> String,
    val caption: String,
    val kind: DataKind?,
)

private fun kwh(approx: Boolean = false): (Float) -> String =
    { (if (approx) "≈ " else "") + String.format(Locale.getDefault(), "%.1f kWh", it) }

@Composable
fun StatCardsGrid(state: DashboardUiState.Ready, modifier: Modifier = Modifier) {
    // Copy values into local variables first. The compiler can't "smart cast"
    // properties that live in another module, but it can with locals.
    val snapshot = state.snapshot
    val now = state.now
    val forecast = snapshot.forecast as? Forecast.Available
    val latest = snapshot.latestReading
    val today = snapshot.todayUsage
    val average = snapshot.averageDailyKwh

    // ---- 1. Remaining units: the fuel gauge ----
    val remaining = when {
        forecast != null -> Stat(
            "Remaining units", forecast.estimatedUnitsNow.toFloat(), kwh(approx = true),
            "Last reading ${formatKwh(forecast.lastMeasuredUnits)} · ${formatAgo(forecast.lastReadingAt, now)}",
            DataKind.ESTIMATED,
        )
        latest != null -> Stat(
            "Remaining units", latest.unitsRemaining.toFloat(), kwh(),
            "Entered ${formatAgo(latest.timestamp, now)}", DataKind.MEASURED,
        )
        else -> Stat("Remaining units", null, kwh(), "Add a meter reading", null)
    }

    // ---- 2. Today's usage: the trip meter ----
    val todayStat = if (today != null) {
        Stat("Today's usage", today.kwh.toFloat(), kwh(approx = today.kind == DataKind.ESTIMATED), "so far today", today.kind)
    } else {
        Stat("Today's usage", null, kwh(), "Needs another reading", null)
    }

    // ---- 3. Average daily usage ----
    // Real readings win. Otherwise fall back to the appliance-list rate, labelled Estimated.
    val applianceRate = forecast?.takeIf { it.rateBasis == RateBasis.APPLIANCE_ESTIMATE }?.dailyRateKwh
    val averageStat = when {
        average != null -> Stat("Daily average", average.toFloat(), kwh(), "per day · last 30 days", DataKind.MEASURED)
        applianceRate != null -> Stat("Daily average", applianceRate.toFloat(), kwh(approx = true), "per day · from your appliances", DataKind.ESTIMATED)
        else -> Stat("Daily average", null, kwh(), "Needs more readings", null)
    }

    // ---- 4. Spending: the stack of receipts ----
    val spendStat = Stat(
        label = "Spent",
        target = snapshot.spendLast30DaysRand.toFloat(),
        format = { String.format(Locale.getDefault(), "R%,.0f", it) },
        caption = if (snapshot.costPerKwh > 0) "last 30 days · R${String.format(Locale.getDefault(), "%.2f", snapshot.costPerKwh)}/kWh"
        else "last 30 days",
        kind = DataKind.MEASURED,     // purchases are numbers the user typed in
    )

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // IntrinsicSize.Min + fillMaxHeight makes both cards in a row as tall as the taller one.
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(remaining, Modifier.weight(1f).fillMaxHeight())
            StatCard(todayStat, Modifier.weight(1f).fillMaxHeight())
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(averageStat, Modifier.weight(1f).fillMaxHeight())
            StatCard(spendStat, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun StatCard(stat: Stat, modifier: Modifier = Modifier) {
    GlassCard(modifier, contentPadding = PaddingValues(16.dp)) {
        Text(stat.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))

        if (stat.target != null) {
            val value by animateCountAsState(stat.target)     // count up from 0, then glide when it changes
            Text(stat.format(value), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        } else {
            Text("—", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Text(
            stat.caption,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.weight(1f))            // pushes the badge to the bottom of the card
        if (stat.kind != null) {
            Spacer(Modifier.height(8.dp))
            KindBadge(stat.kind)
        }
    }
}

// Measured = solid dot. Estimated = hollow dot. Same language everywhere in the app.
@Composable
internal fun KindBadge(kind: DataKind) {
    when (kind) {
        DataKind.MEASURED -> DataBadge("Measured", MaterialTheme.colorScheme.primary, filled = true)
        DataKind.ESTIMATED -> DataBadge("Estimated", MaterialTheme.colorScheme.secondary, filled = false)
        DataKind.DEMO -> DataBadge("Demo", MaterialTheme.colorScheme.tertiary, filled = false)
    }
}