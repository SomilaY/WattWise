package com.wattwise.feature.appliances

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.MeasuredBadge
import com.wattwise.designsystem.components.PremiumButton
import com.wattwise.designsystem.components.SkeletonBlock
import com.wattwise.domain.model.Appliance
import kotlinx.coroutines.launch
import java.util.Locale

private sealed interface SheetTarget {
    data object Add : SheetTarget
    data class Edit(val appliance: Appliance) : SheetTarget
}

@Composable
fun AppliancesScreen(viewModel: AppliancesViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var sheet by remember { mutableStateOf<SheetTarget?>(null) }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    // Biggest energy user first, which makes this list a ranking too.
    val sorted = remember(state.appliances) { state.appliances.sortedByDescending { it.estimatedDailyKwh } }

    fun delete(appliance: Appliance) {
        viewModel.delete(appliance)
        scope.launch {
            val result = snackbar.showSnackbar("${appliance.name} deleted", actionLabel = "Undo", withDismissAction = true, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) viewModel.restore(appliance)
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Appliances",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            "What's plugged in at home.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FilledTonalIconButton(onClick = { sheet = SheetTarget.Add }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add appliance")
                    }
                }
            }

            when {
                !state.loaded -> item(key = "loading") { SkeletonBlock(Modifier.fillMaxWidth().height(110.dp)) }

                sorted.isEmpty() -> item(key = "empty") {
                    // EMPTY STATE
                    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
                        Text("No appliances yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Add your main appliances so WattWise can estimate which ones use the most electricity.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        PremiumButton("Add an appliance", { sheet = SheetTarget.Add }, Modifier.fillMaxWidth())
                    }
                }

                else -> {
                    item(key = "total") { TotalCard(sorted, state.costPerKwh) }
                    items(sorted, key = { it.id }) { appliance ->
                        ApplianceCard(
                            appliance = appliance,
                            costPerKwh = state.costPerKwh,
                            onEdit = { sheet = SheetTarget.Edit(appliance) },
                            onDelete = { delete(appliance) },
                        )
                    }
                }
            }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    when (val open = sheet) {
        SheetTarget.Add -> ApplianceSheet(
            initial = null, costPerKwh = state.costPerKwh,
            onDismiss = { sheet = null }, onSave = viewModel::save,
        )
        is SheetTarget.Edit -> ApplianceSheet(
            initial = open.appliance, costPerKwh = state.costPerKwh,
            onDismiss = { sheet = null }, onSave = viewModel::save,
        )
        null -> Unit
    }
}

@Composable
private fun TotalCard(appliances: List<Appliance>, costPerKwh: Double) {
    val totalKwh = appliances.sumOf { it.estimatedDailyKwh }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("All appliances", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            MeasuredBadge(measured = false)        // always an estimate
        }
        Spacer(Modifier.height(8.dp))
        Text(
            String.format(Locale.getDefault(), "%.1f kWh a day", totalKwh),
            style = MaterialTheme.typography.titleLarge,
        )
        if (costPerKwh > 0) {
            Text(
                String.format(Locale.getDefault(), "about R%,.0f a month at R%.2f per kWh", totalKwh * 30 * costPerKwh, costPerKwh),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Calculated from the power and hours per day you entered. These are estimates, not measurements.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ApplianceCard(appliance: Appliance, costPerKwh: Double, onEdit: () -> Unit, onDelete: () -> Unit) {
    val hours = appliance.hoursPerDay.let { if (it % 1.0 == 0.0) "${it.toInt()} h" else "$it h" }
    val quantity = if (appliance.quantity > 1) " · ×${appliance.quantity}" else ""

    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(appliance.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "${appliance.watts} W · $hours a day$quantity",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    String.format(Locale.getDefault(), "%.1f kWh a day", appliance.estimatedDailyKwh) +
                            if (costPerKwh > 0) String.format(Locale.getDefault(), " · about R%,.0f a month", appliance.estimatedDailyKwh * 30 * costPerKwh) else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                MeasuredBadge(measured = false)
            }
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Edit ${appliance.name}") }
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, contentDescription = "Delete ${appliance.name}") }
        }
    }
}