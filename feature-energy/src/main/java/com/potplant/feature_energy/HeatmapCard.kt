package com.wattwise.feature.energy

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.charts.HeatmapCell
import com.wattwise.designsystem.charts.HeatmapGrid
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.domain.engine.Heatmap
import com.wattwise.domain.model.DataKind
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HeatmapCard(heatmap: Heatmap, modifier: Modifier = Modifier) {
    var selected by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    // Translate the engine's cells into the chart's neutral cell type.
    val cells = remember(heatmap) {
        val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
        heatmap.weeks.map { week ->
            week.map { cell ->
                val kwh = cell.kwh
                HeatmapCell(
                    // 0..1 darkness relative to your busiest day
                    intensity = if (kwh == null || heatmap.maxKwh <= 0.0) null else (kwh / heatmap.maxKwh).toFloat().coerceIn(0f, 1f),
                    estimated = cell.kind != DataKind.MEASURED,
                    tooltip = cell.date.format(dayFormat) + " · " +
                            if (kwh == null) "No data"
                            else "${formatKwh(kwh)} · ${if (cell.kind == DataKind.MEASURED) "Measured" else "Estimated"}",
                    visible = !cell.isFuture,
                )
            }
        }
    }

    val allCells = heatmap.weeks.flatten()
    val daysWithData = allCells.count { it.kwh != null }
    val busiest = allCells.filter { it.kwh != null }.maxByOrNull { it.kwh ?: 0.0 }
    val summary = "Usage calendar for the last ${heatmap.weeks.size} weeks. $daysWithData days have data." +
            (busiest?.let { " Busiest day: ${it.date.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault()))}, ${formatKwh(it.kwh ?: 0.0)}." } ?: "") +
            " Use the next and previous day actions to hear each day."

    // Mon, Wed, Fri labels (the others are blank so the labels don't crowd)
    val rowLabels = (0..6).map { if (it % 2 == 0) DayOfWeek.of(it + 1).getDisplayName(TextStyle.SHORT, Locale.getDefault()) else "" }

    GlassCard(modifier.fillMaxWidth()) {
        Text("Your usage calendar", style = MaterialTheme.typography.titleMedium)
        Text(
            "Last ${heatmap.weeks.size} weeks. Darker squares are higher-usage days.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        if (daysWithData == 0) {
            // EMPTY STATE
            Text(
                "Your calendar fills in as you add readings.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            HeatmapGrid(
                weeks = cells,
                selected = selected,
                onSelect = { selected = it },
                rowLabels = rowLabels,
                summary = summary,
            )
        }
    }
}