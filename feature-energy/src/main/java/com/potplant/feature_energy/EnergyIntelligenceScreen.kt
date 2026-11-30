package com.wattwise.feature.energy

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.charts.BarChart
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.InfoNote
import com.wattwise.designsystem.components.MeasuredBadge
import com.wattwise.designsystem.components.SkeletonBlock
import com.wattwise.designsystem.motion.animateCountAsState
import com.wattwise.designsystem.theme.WattWiseTheme
import com.wattwise.domain.engine.ChartRange
import com.wattwise.domain.engine.PeriodComparison
import com.wattwise.domain.engine.RangeSummary
import com.wattwise.domain.model.DataKind
import com.wattwise.domain.model.MeterType
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EnergyIntelligenceScreen(viewModel: InsightsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") {
            Column {
                Text(
                    "Insights",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    "Explore how your household uses electricity.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        when (val s = state) {
            is InsightsUiState.Loading -> item(key = "loading") { InsightsSkeleton() }

            is InsightsUiState.Error -> item(key = "error") {
                GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
                    Text(s.message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = viewModel::retry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Try again") }
                }
            }

            is InsightsUiState.Ready -> {
                val data = s.data
                if (data.settings.meterType == MeterType.POSTPAID) {
                    item(key = "postpaid") {
                        GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
                            Text("Postpaid insights aren't available yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "These charts are built from prepaid meter readings, where units count down.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    item(key = "range") { RangeChips(selected = data.range, onSelect = viewModel::setRange) }
                    item(key = "summary") { SummaryCard(data.summary, data.range) }
                    item(key = "usage") { UsageChartCard(data) }
                    item(key = "compare") { ComparisonRow(data) }
                    item(key = "spend") { SpendChartCard(data) }

                    // ---- Fixed-window tools (the time filter doesn't change these) ----
                    item(key = "forecast") { ForecastChartCard(data.snapshot.forecast, data.readings, data.now) }
                    item(key = "appliances") { ApplianceBreakdownCard(data.snapshot) }
                    item(key = "heatmap") { HeatmapCard(data.heatmap) }
                    item(key = "explainer") { ExplainerCard() }
                }
            }
        }
    }
}

// ---------------------------------------------------------------
// Time filter. Chips scroll sideways if the screen is narrow, and
// every chip carries its full text so TalkBack reads it properly.
// ---------------------------------------------------------------
@Composable
private fun RangeChips(selected: ChartRange, onSelect: (ChartRange) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChartRange.entries.forEach { range ->
            FilterChip(selected = range == selected, onClick = { onSelect(range) }, label = { Text(range.label()) })
        }
    }
}

// ---------------------------------------------------------------
// Headline numbers for the range
// ---------------------------------------------------------------
@Composable
private fun SummaryCard(summary: RangeSummary?, range: ChartRange) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Last ${range.label()}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (summary != null) MeasuredBadge(measured = summary.kind == DataKind.MEASURED)
        }
        Spacer(Modifier.height(12.dp))

        if (summary == null) {
            Text(
                "Not enough data yet. Add readings over a few days.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SummaryStat("Total", summary.totalKwh, Modifier.weight(1f))
                SummaryStat("Daily average", summary.averagePerDay, Modifier.weight(1f))
                SummaryStat("Peak ${range.bucketNoun()}", summary.peak?.value ?: 0.0, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, target: Double, modifier: Modifier = Modifier) {
    val value by animateCountAsState(target.toFloat())      // counts up from 0
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            String.format(Locale.getDefault(), "%.1f", value),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text("kWh", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------
// Usage chart
// ---------------------------------------------------------------
@Composable
private fun UsageChartCard(data: InsightsData) {
    val bars = remember(data.usage, data.range) { usageBars(data.usage, data.range) }
    // The selection resets when the range changes (a different set of bars).
    var selected by remember(data.range) { mutableStateOf<Int?>(null) }

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Electricity used", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        BarChart(
            bars = bars,
            selectedIndex = selected,
            onSelect = { selected = it },
            formatAxis = ::axisKwh,
            summary = chartSummary("Electricity used, last ${data.range.label()}", bars),
            emptyMessage = "Not enough data yet. Add readings over a few days.",
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Today is still in progress, so usage charts end yesterday.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------------------------------------------------------------
// Spending chart
// ---------------------------------------------------------------
@Composable
private fun SpendChartCard(data: InsightsData) {
    val bars = remember(data.spend, data.range) { spendBars(data.spend, data.range) }
    var selected by remember(data.range) { mutableStateOf<Int?>(null) }

    GlassCard(Modifier.fillMaxWidth()) {
        Text("Money spent on electricity", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        BarChart(
            bars = bars,
            selectedIndex = selected,
            onSelect = { selected = it },
            formatAxis = ::axisRand,
            summary = chartSummary("Money spent, last ${data.range.label()}", bars),
            emptyMessage = "No purchases in the last ${data.range.label()}.",
            showEstimatedLegend = false,        // purchases are always measured
        )
    }
}

// ---------------------------------------------------------------
// "This period vs the one before"
// ---------------------------------------------------------------
@Composable
private fun ComparisonRow(data: InsightsData) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ComparisonCard("Average per day", data.usageComparison, data.range, ::formatKwh, Modifier.weight(1f).fillMaxHeight())
            ComparisonCard("Spent", data.spendComparison, data.range, ::formatRand, Modifier.weight(1f).fillMaxHeight())
        }
        // Prepaid buying comes in lumps, so short-period spending comparisons can mislead.
        if (data.range == ChartRange.SEVEN_DAYS || data.range == ChartRange.THIRTY_DAYS) {
            InfoNote("Prepaid purchases come in lumps, so spending comparisons are most useful over longer periods.")
        }
    }
}

@Composable
private fun ComparisonCard(
    title: String,
    comparison: PeriodComparison?,
    range: ChartRange,
    format: (Double) -> String,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier, contentPadding = PaddingValues(16.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))

        if (comparison == null) {
            // EMPTY STATE: say what's missing.
            Text("Not enough history yet", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(format(comparison.current), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "vs ${format(comparison.previous)} in the previous ${range.label()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            ChangeChip(comparison.percentChange)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(8.dp))
            MeasuredBadge(measured = comparison.kind == DataKind.MEASURED)
        }
    }
}

// Arrow + percentage. Up is amber, down is green, and within 5% counts as steady.
@Composable
private fun ChangeChip(percent: Double?) {
    val extras = WattWiseTheme.extras
    if (percent == null) {
        Text("No change figure (nothing to compare against)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val (icon, color) = when {
        percent >= 5 -> Icons.Rounded.TrendingUp to extras.caution
        percent <= -5 -> Icons.Rounded.TrendingDown to extras.healthy
        else -> Icons.Rounded.TrendingFlat to MaterialTheme.colorScheme.secondary
    }
    val text = (if (percent >= 0) "+" else "") + "${percent.roundToInt()}%"
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = color)
        Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

// LOADING STATE: the same shapes as the real content, shimmering.
@Composable
private fun InsightsSkeleton() {
    Column(
        Modifier.semantics { contentDescription = "Loading your insights" },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkeletonBlock(Modifier.fillMaxWidth().height(36.dp), shape = CircleShape)
        SkeletonBlock(Modifier.fillMaxWidth().height(110.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(260.dp))
    }
}