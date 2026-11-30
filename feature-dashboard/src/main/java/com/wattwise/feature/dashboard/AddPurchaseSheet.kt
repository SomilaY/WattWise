package com.wattwise.feature.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.InfoNote
import com.wattwise.designsystem.components.PremiumButton
import com.wattwise.designsystem.input.DecimalField
import com.wattwise.designsystem.input.parseLocalizedDecimal
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPurchaseSheet(
    onDismiss: () -> Unit,
    onSave: suspend (amountRand: Double, units: Double, at: Instant) -> Boolean,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var amountText by rememberSaveable { mutableStateOf("") }
    var unitsText by rememberSaveable { mutableStateOf("") }
    var dateMillis by remember { mutableStateOf(todayUtcMidnightMillis()) }
    var showPicker by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val amount = parseLocalizedDecimal(amountText)
    val units = parseLocalizedDecimal(unitsText)
    val amountOk = amount != null && amount in 1.0..20000.0
    val unitsOk = units != null && units in 1.0..5000.0
    val valid = amountOk && unitsOk

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 24.dp),
        ) {
            Text("Add a purchase", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "Both numbers are printed on your token slip or purchase receipt.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))

            DecimalField(
                label = "Amount paid",
                value = amountText,
                onValueChange = { amountText = it },
                modifier = Modifier.fillMaxWidth(),
                prefix = "R",
                error = if (amountText.isNotBlank() && !amountOk) "Enter the rand amount, for example 200." else null,
                imeAction = androidx.compose.ui.text.input.ImeAction.Next,
            )
            Spacer(Modifier.height(8.dp))
            DecimalField(
                label = "Units received",
                value = unitsText,
                onValueChange = { unitsText = it },
                modifier = Modifier.fillMaxWidth(),
                suffix = "kWh",
                error = if (unitsText.isNotBlank() && !unitsOk) "Enter the kWh you received, for example 80." else null,
                // When both are valid, show what this purchase worked out to per kWh.
                helper = if (valid) "That's about ${String.format(Locale.getDefault(), "R%.2f", amount!! / units!!)} per kWh" else null,
            )
            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = { showPicker = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp),
            ) { Text("Date: ${formatPickedDate(dateMillis)}") }

            Spacer(Modifier.height(12.dp))
            InfoNote("Your estimated remaining units go up by the units you add. You can back-date a purchase if you forgot to log it.")

            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(20.dp))
            PremiumButton(
                text = if (saving) "Saving…" else "Save purchase",
                enabled = valid && !saving,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val a = amount ?: return@PremiumButton
                    val u = units ?: return@PremiumButton
                    saving = true
                    error = null
                    scope.launch {
                        val ok = onSave(a, u, pickedInstant(dateMillis, Instant.now()))
                        if (ok) {
                            sheetState.hide()
                            onDismiss()
                        } else {
                            saving = false
                            error = "We couldn't save that purchase. Please try again."
                        }
                    }
                },
            )
        }
    }

    if (showPicker) {
        PastDatePickerDialog(initialMillis = dateMillis, onConfirm = { dateMillis = it }, onDismiss = { showPicker = false })
    }
}