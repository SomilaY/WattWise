package com.wattwise.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.theme.WattWiseTheme
import com.wattwise.domain.engine.AnomalyType
import com.wattwise.domain.engine.Forecast
import com.wattwise.domain.engine.RateBasis
import com.wattwise.domain.engine.TrendDirection
import com.wattwise.domain.model.DataKind
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class Insight(
    val icon: ImageVector,
    val tint: Color,
    val title: String,
    val body: String,
)

private fun daysText(days: Double) = if (days >= 99.5) "99+" else days.roundToInt().toString()

// @Composable only because it reads theme colours.
@Composable
internal fun buildInsights(state: DashboardUiState.Ready): List<Insight> {
    val extras = WattWiseTheme.extras
    val neutral = MaterialTheme.colorScheme.secondary
    val snapshot = state.snapshot

    // Local copies, so the compiler can smart-cast (see StatCards).
    val trend = snapshot.trend
    val anomaly = snapshot.anomaly
    val forecast = snapshot.forecast as? Forecast.Available
    val recent = snapshot.recentAverage
    val overall = snapshot.averageDailyKwh
    val yesterday = state.now.atZone(DisplayZone).toLocalDate().minusDays(1)

    return buildList {
        // ---- Week-on-week trend ----
        if (trend != null) {
            val pct = abs(trend.percentChange).roundToInt()
            add(
                when (trend.direction) {
                    TrendDirection.RISING -> Insight(Icons.Rounded.TrendingUp, extras.caution,
                        "Usage is up $pct%", "You used about $pct% more per day over the last 7 days than in the 7 days before.")
                    TrendDirection.FALLING -> Insight(Icons.Rounded.TrendingDown, extras.healthy,
                        "Usage is down $pct%", "You used about $pct% less per day over the last 7 days than in the 7 days before.")
                    TrendDirection.STABLE -> Insight(Icons.Rounded.TrendingFlat, neutral,
                        "Usage is steady", "Your daily usage is within 10% of the week before.")
                }
            )
        }

        // ---- A day that stood out. "Normal" days don't need a card. ----
        if (anomaly != null && anomaly.type != AnomalyType.NORMAL) {
            val dayLabel = if (anomaly.date == yesterday) "Yesterday"
            else anomaly.date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
            val higher = anomaly.type == AnomalyType.SPIKE
            add(
                Insight(
                    icon = if (higher) Icons.Rounded.Bolt else Icons.Rounded.Eco,
                    tint = if (higher) extras.caution else extras.healthy,
                    title = if (higher) "Higher than usual" else "Lower than usual",
                    body = "$dayLabel you used ${formatKwh(anomaly.kwh)}. A typical day for you is about ${formatKwh(anomaly.baselineKwh)}.",
                )
            )
        }

        // ---- "Your estimate could shift": last 7 days' pace vs the 30-day pace ----
        if (forecast != null && forecast.rateBasis == RateBasis.READINGS &&
            recent != null && recent.coveredDays >= 3 &&
            overall != null && overall > 0.05 && recent.kwhPerDay > 0.05
        ) {
            val change = (recent.kwhPerDay - overall) / overall
            if (abs(change) >= 0.10) {
                val daysAtRecentPace = forecast.estimatedUnitsNow / recent.kwhPerDay
                if (daysAtRecentPace.roundToInt() != forecast.daysRemaining.roundToInt()) {
                    add(
                        Insight(
                            icon = Icons.Rounded.Schedule,
                            tint = if (daysAtRecentPace < forecast.daysRemaining) extras.caution else extras.healthy,
                            title = "Your estimate could shift",
                            body = "At your last 7 days' pace, your units would last about ${daysText(daysAtRecentPace)} days instead of ${daysText(forecast.daysRemaining)}.",
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun InsightsSection(state: DashboardUiState.Ready, modifier: Modifier = Modifier) {
    val insights = buildInsights(state)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Insights",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )
        if (insights.isEmpty()) {
            // EMPTY STATE: honest about why there's nothing here yet.
            GlassCard(Modifier.fillMaxWidth()) {
                Text(
                    "Insights appear as WattWise learns your usage. Keep adding readings over a week or two.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            insights.forEach { InsightCard(it) }
        }
    }
}

@Composable
private fun InsightCard(insight: Insight) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                Modifier.size(44.dp).background(insight.tint.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(insight.icon, contentDescription = null, tint = insight.tint) }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(insight.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(insight.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                // Daily figures are spread between readings, so insights are always estimates.
                KindBadge(DataKind.ESTIMATED)
            }
        }
    }
}