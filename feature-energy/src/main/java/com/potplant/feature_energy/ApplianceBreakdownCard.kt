package com.wattwise.feature.energy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.charts.DonutChart
import com.wattwise.designsystem.charts.DonutSlice
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.InfoNote
import com.wattwise.designsystem.components.MeasuredBadge
import com.wattwise.designsystem.motion.animateCountAsState
import com.wattwise.designsystem.theme.ChartPalette
import com.wattwise.domain.engine.ApplianceShare
import com.wattwise.domain.engine.EnergySnapshot
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ApplianceBreakdownCard(snapshot: EnergySnapshot, modifier: Modifier = Modifier) {
    val breakdown = snapshot.applianceBreakdown                   // already sorted, biggest first
    val measuredAverage = snapshot.averageDailyKwh
    var selected by remember(breakdown.size) { mutableStateOf<Int?>(null) }

    GlassCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Which appliances use the most", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            MeasuredBadge(measured = false)         // appliance figures are ALWAYS estimates
        }
        Spacer(Modifier.height(12.dp))

        if (breakdown.isEmpty()) {
            // EMPTY STATE
            Text(
                "No appliances added yet. Add your appliances to see which ones use the most.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            val totalKwh = breakdown.sumOf { it.dailyKwh }
            val maxKwh = breakdown.maxOf { it.dailyKwh }
            val growth by animateCountAsState(1f, durationMillis = 900)       // bars slide out from 0 to full
            val picked = selected?.let { breakdown.getOrNull(it) }

            val slices = remember(breakdown) {
                breakdown.mapIndexed { i, share ->
                    DonutSlice(share.appliance.name, share.dailyKwh, ChartPalette[i % ChartPalette.size])
                }
            }

            DonutChart(
                slices = slices,
                selectedIndex = selected,
                onSelect = { selected = it },
                centerTitle = picked?.appliance?.name ?: String.format(Locale.getDefault(), "%.1f", totalKwh),
                centerSubtitle = if (picked != null) String.format(Locale.getDefault(), "%.1f kWh a day", picked.dailyKwh) else "kWh a day (est.)",
                summary = "Appliance breakdown, estimated. Biggest: ${breakdown.first().appliance.name}, " +
                        "${breakdown.first().sharePercent.roundToInt()} percent of your listed usage. Use the list below for every appliance.",
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(16.dp))

            // The ranked list: this is the accessible, readable version of the donut.
            breakdown.forEachIndexed { index, share ->
                ApplianceRow(
                    rank = index + 1,
                    share = share,
                    color = ChartPalette[index % ChartPalette.size],
                    maxKwh = maxKwh,
                    growth = growth,
                    selected = selected == index,
                    onClick = { selected = if (selected == index) null else index },
                )
                Spacer(Modifier.height(4.dp))
            }

            // ---- Reality check: do the appliances add up to what the meter says? ----
            if (measuredAverage != null && measuredAverage > 0.05) {
                val coverage = (totalKwh / measuredAverage * 100).roundToInt()
                Spacer(Modifier.height(8.dp))
                InfoNote(
                    when {
                        coverage < 60 -> "Your listed appliances add up to about $coverage% of your measured daily average, so some appliances may be missing from your list."
                        coverage <= 130 -> "Your listed appliances add up to about $coverage% of your measured daily average, which is a reasonable match."
                        else -> "Your listed appliances add up to about $coverage% of your measured daily average. That's more than your meter shows, so the hours or wattage may be set too high."
                    }
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Based on the power and hours per day you entered for each appliance. These are estimates, not measurements.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ApplianceRow(
    rank: Int,
    share: ApplianceShare,
    color: Color,
    maxKwh: Double,
    growth: Float,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) color.copy(alpha = 0.12f) else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text("$rank. ${share.appliance.name}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text("${share.sharePercent.roundToInt()}%", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))

        // The bar: a track, with a coloured fill sized relative to the biggest appliance.
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((share.dailyKwh / maxKwh * growth).toFloat().coerceIn(0f, 1f))
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            String.format(Locale.getDefault(), "%.1f kWh a day · about R%,.0f a month", share.dailyKwh, share.dailyCostRand * 30),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}