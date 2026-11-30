package com.wattwise.designsystem.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.MeasuredBadge

// One square. intensity runs 0..1 (how dark); null means "no data".
data class HeatmapCell(
    val intensity: Float?,
    val estimated: Boolean,
    val tooltip: String,
    val visible: Boolean,       // false = leave the square blank (e.g. the future)
)

@Composable
fun HeatmapGrid(
    weeks: List<List<HeatmapCell>>,                // columns, each with 7 cells (Monday to Sunday)
    selected: Pair<Int, Int>?,                     // (column, row)
    onSelect: (Pair<Int, Int>?) -> Unit,
    rowLabels: List<String>,                       // 7 labels; blank ones are skipped
    summary: String,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val accent = MaterialTheme.colorScheme.secondary
    val primary = MaterialTheme.colorScheme.primary
    val emptyColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val columns = weeks.size

    // For TalkBack: every visible square in reading order, so "next day" has somewhere to go.
    val visibleCells = remember(weeks) {
        buildList { weeks.forEachIndexed { w, column -> column.forEachIndexed { d, cell -> if (cell.visible) add(w to d) } } }
    }

    val latestSelected by rememberUpdatedState(selected)
    val latestOnSelect by rememberUpdatedState(onSelect)

    Column(modifier) {
        Text(
            text = selected?.let { weeks[it.first][it.second].tooltip } ?: "Tap a day for details",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.heightIn(min = 40.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val labelWidth = 32.dp
            val cellSize = (maxWidth - labelWidth) / columns       // squares: width = height

            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(cellSize * 7)
                    .semantics {
                        contentDescription = summary
                        customActions = listOf(
                            CustomAccessibilityAction("Next day") {
                                val at = visibleCells.indexOf(latestSelected)
                                latestOnSelect(visibleCells.getOrNull((at + 1).coerceAtMost(visibleCells.lastIndex))); true
                            },
                            CustomAccessibilityAction("Previous day") {
                                val at = visibleCells.indexOf(latestSelected).let { if (it < 0) visibleCells.size else it }
                                latestOnSelect(visibleCells.getOrNull((at - 1).coerceAtLeast(0))); true
                            },
                        )
                    }
                    .pointerInput(weeks) {
                        val labelPx = labelWidth.toPx()
                        detectTapGestures { tap ->
                            val cellPx = (size.width - labelPx) / columns
                            val col = ((tap.x - labelPx) / cellPx).toInt()
                            val row = (tap.y / cellPx).toInt()
                            if (col in 0 until columns && row in 0 until 7 && weeks[col][row].visible) {
                                val tapped = col to row
                                latestOnSelect(if (tapped == latestSelected) null else tapped)   // tap again to clear
                            }
                        }
                    },
            ) {
                val labelPx = labelWidth.toPx()
                val cellPx = (size.width - labelPx) / columns
                val gap = 3.dp.toPx()
                val corner = CornerRadius(4.dp.toPx())

                // Weekday labels down the left side
                rowLabels.forEachIndexed { row, text ->
                    if (text.isNotBlank()) {
                        val label = textMeasurer.measure(text, labelStyle)
                        drawText(label, topLeft = Offset(0f, row * cellPx + (cellPx - label.size.height) / 2f))
                    }
                }

                weeks.forEachIndexed { col, column ->
                    column.forEachIndexed { row, cell ->
                        if (!cell.visible) return@forEachIndexed          // blank: the future
                        val topLeft = Offset(labelPx + col * cellPx, row * cellPx)
                        val squareSize = Size(cellPx - gap, cellPx - gap)

                        val intensity = cell.intensity
                        if (intensity == null) {
                            drawRoundRect(emptyColor, topLeft, squareSize, corner)           // no data
                        } else {
                            drawRoundRect(accent.copy(alpha = 0.18f + 0.82f * intensity), topLeft, squareSize, corner)
                            // Outlined = estimated (same language as the bar charts)
                            if (cell.estimated) {
                                drawRoundRect(primary.copy(alpha = 0.55f), topLeft, squareSize, corner, style = Stroke(1.dp.toPx()))
                            }
                        }
                        if (selected == col to row) {
                            drawRoundRect(accent, topLeft, squareSize, corner, style = Stroke(2.5.dp.toPx()))
                        }
                    }
                }
            }
        }

        // ---- Legend: the colour scale, then measured vs estimated ----
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { level ->
                Box(Modifier.size(14.dp).clip(RoundedCornerShape(3.dp)).background(accent.copy(alpha = 0.18f + 0.82f * level)))
            }
            Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MeasuredBadge(measured = true)
            MeasuredBadge(measured = false)
        }
    }
}