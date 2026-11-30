package com.wattwise.feature.energy

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.wattwise.designsystem.sheets.PurchaseSheet
import com.wattwise.designsystem.sheets.ReadingSheet
import com.wattwise.designsystem.theme.WattWiseTheme
import com.wattwise.domain.model.DataKind
import com.wattwise.domain.model.Purchase
import com.wattwise.domain.model.Reading
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

// Which sheet (if any) is open.
private sealed interface HistorySheet {
    data object AddPurchase : HistorySheet
    data object AddReading : HistorySheet
    data class EditPurchase(val purchase: Purchase) : HistorySheet
    data class EditReading(val reading: Reading) : HistorySheet
}

@Composable
fun HistoryScreen(onBack: () -> Unit, viewModel: HistoryViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(0) }            // 0 = Purchases, 1 = Readings
    var sheet by remember { mutableStateOf<HistorySheet?>(null) }

    // Errors from the ViewModel pop up as snackbars.
    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    // ---- Delete with UNDO. The row disappears at once; Undo puts it back. ----
    fun deletePurchase(purchase: Purchase) {
        viewModel.deletePurchase(purchase)
        scope.launch {
            val result = snackbar.showSnackbar("Purchase deleted", actionLabel = "Undo", withDismissAction = true, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) viewModel.restorePurchase(purchase)
        }
    }
    fun deleteReading(reading: Reading) {
        viewModel.deleteReading(reading)
        scope.launch {
            val result = snackbar.showSnackbar("Reading deleted", actionLabel = "Undo", withDismissAction = true, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) viewModel.restoreReading(reading)
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---- Header ----
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                    Text(
                        "History",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    FilledTonalIconButton(onClick = { sheet = if (tab == 0) HistorySheet.AddPurchase else HistorySheet.AddReading }) {
                        Icon(Icons.Rounded.Add, contentDescription = if (tab == 0) "Add purchase" else "Add reading")
                    }
                }
            }

            // ---- Purchases | Readings ----
            item(key = "tabs") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Purchases (${state.purchases.size})") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Readings (${state.readings.size})") })
                }
            }

            if (!state.loaded) {
                item(key = "loading") { SkeletonBlock(Modifier.fillMaxWidth().height(110.dp)) }
            } else if (tab == 0) {
                // ================= PURCHASES =================
                if (state.purchases.isEmpty()) {
                    item(key = "empty-p") {
                        EmptyHistory("No purchases yet", "Add a purchase from your token slip to track what you spend.", "Add a purchase") {
                            sheet = HistorySheet.AddPurchase
                        }
                    }
                } else {
                    item(key = "summary") { PurchaseSummary(state.purchases) }
                    items(state.purchases, key = { "p-${it.id}" }) { purchase ->
                        PurchaseCard(
                            purchase = purchase,
                            onEdit = { sheet = HistorySheet.EditPurchase(purchase) },
                            onDelete = { deletePurchase(purchase) },
                        )
                    }
                }
            } else {
                // ================= READINGS =================
                if (state.readings.isEmpty()) {
                    item(key = "empty-r") {
                        EmptyHistory("No readings yet", "Add a meter reading so WattWise can learn how fast you use electricity.", "Add a reading") {
                            sheet = HistorySheet.AddReading
                        }
                    }
                } else {
                    items(state.readings, key = { "r-${it.id}" }) { reading ->
                        ReadingCard(
                            reading = reading,
                            flagged = reading.id in state.flaggedReadingIds,
                            onEdit = { sheet = HistorySheet.EditReading(reading) },
                            onDelete = { deleteReading(reading) },
                        )
                    }
                }
            }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }

    // ---- The add/edit sheets. Edit passes the existing values in and keeps the same id. ----
    when (val open = sheet) {
        HistorySheet.AddPurchase -> PurchaseSheet(
            onDismiss = { sheet = null },
            onSave = { amount, units, at ->
                viewModel.savePurchase(Purchase(timestamp = at, amountRand = amount, unitsBought = units, kind = DataKind.MEASURED))
            },
        )
        HistorySheet.AddReading -> ReadingSheet(
            onDismiss = { sheet = null },
            onSave = { units, at ->
                viewModel.saveReading(Reading(timestamp = at, unitsRemaining = units, kind = DataKind.MEASURED))
            },
        )
        is HistorySheet.EditPurchase -> PurchaseSheet(
            onDismiss = { sheet = null },
            initialAmount = open.purchase.amountRand,
            initialUnits = open.purchase.unitsBought,
            initialAt = open.purchase.timestamp,
            onSave = { amount, units, at ->
                viewModel.savePurchase(open.purchase.copy(amountRand = amount, unitsBought = units, timestamp = at))
            },
        )
        is HistorySheet.EditReading -> ReadingSheet(
            onDismiss = { sheet = null },
            initialUnits = open.reading.unitsRemaining,
            initialAt = open.reading.timestamp,
            onSave = { units, at ->
                viewModel.saveReading(open.reading.copy(unitsRemaining = units, timestamp = at))
            },
        )
        null -> Unit
    }
}

// ---------------------------------------------------------------
// Pieces
// ---------------------------------------------------------------
private val purchaseDate: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())
private val readingDate: DateTimeFormatter get() = DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm", Locale.getDefault())

@Composable
private fun EmptyHistory(title: String, body: String, actionLabel: String, onAction: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        PremiumButton(actionLabel, onAction, Modifier.fillMaxWidth())
    }
}

@Composable
private fun PurchaseSummary(purchases: List<Purchase>) {
    val totalRand = purchases.sumOf { it.amountRand }
    val totalKwh = purchases.sumOf { it.unitsBought }
    val perKwh = if (totalKwh > 0) totalRand / totalKwh else 0.0

    GlassCard(Modifier.fillMaxWidth()) {
        Text("All purchases", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SummaryColumn("Spent", formatRand(totalRand), Modifier.weight(1f))
            SummaryColumn("Received", formatKwh(totalKwh), Modifier.weight(1f))
            SummaryColumn("Average", String.format(Locale.getDefault(), "R%.2f / kWh", perKwh), Modifier.weight(1f))
        }
    }
}

@Composable
private fun SummaryColumn(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun PurchaseCard(purchase: Purchase, onEdit: () -> Unit, onDelete: () -> Unit) {
    val date = purchase.timestamp.atZone(DisplayZone).format(purchaseDate)

    // Less padding on the right, because the icon buttons bring their own 48dp touch area.
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(date, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatRand(purchase.amountRand), style = MaterialTheme.typography.titleLarge)
                Text(
                    "${formatKwh(purchase.unitsBought)} · ${String.format(Locale.getDefault(), "R%.2f", purchase.effectiveCostPerKwh)} per kWh",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                MeasuredBadge(measured = purchase.kind == DataKind.MEASURED)
            }
            // Descriptions say WHICH item, so TalkBack users know what they're about to change.
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Edit purchase from $date") }
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, contentDescription = "Delete purchase from $date") }
        }
    }
}

@Composable
private fun ReadingCard(reading: Reading, flagged: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val date = reading.timestamp.atZone(DisplayZone).format(readingDate)

    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(date, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatKwh(reading.unitsRemaining), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                MeasuredBadge(measured = reading.kind == DataKind.MEASURED)
            }
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, contentDescription = "Edit reading from $date") }
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, contentDescription = "Delete reading from $date") }
        }

        // The warning: this reading is higher than the one before it, and nothing explains the rise.
        if (flagged) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.padding(end = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = WattWiseTheme.extras.caution)
                Text(
                    "This reading is higher than the one before it, and no purchase explains the difference. WattWise ignores this stretch. Check this reading or the one before it, or add the missing purchase.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}