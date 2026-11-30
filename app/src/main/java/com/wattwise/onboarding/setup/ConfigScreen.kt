package com.wattwise.onboarding.setup

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.InfoNote
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)   // DatePicker is still marked experimental
@Composable
fun ConfigScreen(viewModel: SetupViewModel, onBack: () -> Unit, onContinue: () -> Unit) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    var showUnitsHelp by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    SetupScaffold(
        step = 4,
        title = "Your electricity",
        subtitle = if (draft.isPrepaid) "Tell us what your meter shows and what you pay. You can change all of this later."
        else "Tell us what you pay per kWh. You can change this later.",
        onBack = onBack,
        primaryLabel = "Continue",
        primaryEnabled = draft.isConfigValid,
        onPrimary = onContinue,
    ) {
        // ============ PREPAID-ONLY: the meter and the last purchase ============
        if (draft.isPrepaid) {
            SectionTitle("Your meter right now")
            DecimalField(
                label = "Units remaining",
                value = draft.currentUnits,
                onValueChange = { v -> viewModel.update { it.copy(currentUnits = v) } },
                suffix = "kWh",
                error = draft.unitsError,
                helper = "The number your meter shows right now",
            )
            TextButton(onClick = { showUnitsHelp = !showUnitsHelp }) {
                Text(if (showUnitsHelp) "Hide help" else "Where do I find this?")
            }
            AnimatedVisibility(showUnitsHelp) {
                InfoNote("Press the display button on your prepaid meter (or its separate keypad unit) until it shows the units remaining. Make sure the number is in kWh. Some meters can show rand instead, so check your meter's manual or your last token slip if unsure.")
            }

            Spacer(Modifier.height(20.dp))
            SectionTitle("Your last purchase (optional)")
            Text(
                "Both numbers are printed on your token slip or purchase receipt. They help us work out what you really pay per kWh.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            DecimalField(
                label = "Amount paid",
                value = draft.lastPurchaseAmount,
                onValueChange = { v -> viewModel.update { it.copy(lastPurchaseAmount = v) } },
                prefix = "R",
                error = draft.amountError,
            )
            Spacer(Modifier.height(8.dp))
            DecimalField(
                label = "Units received",
                value = draft.lastPurchaseUnits,
                onValueChange = { v -> viewModel.update { it.copy(lastPurchaseUnits = v) } },
                suffix = "kWh",
                error = draft.purchaseUnitsError ?: draft.purchasePairError,
            )

            // Only ask for the date once they've started entering a purchase.
            if (draft.hasPurchase) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("Purchase date: ${formatDate(draft.lastPurchaseDateMillis)}") }
            }
            Spacer(Modifier.height(24.dp))
        }

        // ============ BOTH METER TYPES: the tariff ============
        SectionTitle("Your tariff")
        DecimalField(
            label = "Cost per kWh",
            value = draft.costPerKwh,
            onValueChange = { v -> viewModel.update { it.copy(costPerKwh = v) } },
            prefix = "R",
            suffix = "/ kWh",
            error = draft.costError,
            helper = "Rand you pay for each kWh, for example 2.50",
            imeAction = ImeAction.Next,
        )

        // Offer the calculated rate when we can work it out from the last purchase.
        val suggested = draft.suggestedCostPerKwh
        if (suggested != null) {
            Spacer(Modifier.height(8.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Text("On your last purchase you paid about ${rand(suggested)} per kWh.", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "That can include VAT and fixed charges, so it may be higher than your municipality's advertised rate.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = {
                    // Locale.US forces a "." decimal, so the stored text is predictable.
                    viewModel.update { it.copy(costPerKwh = String.format(Locale.US, "%.2f", suggested)) }
                }) { Text("Use ${rand(suggested)}") }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = draft.tariffName,
            onValueChange = { text -> viewModel.update { it.copy(tariffName = text.take(60)) } },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Tariff name (optional)") },
            supportingText = { Text("Printed on your bill or token slip, for example Homelight or Residential Prepaid") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            shape = RoundedCornerShape(16.dp),
        )

        Spacer(Modifier.height(12.dp))
        InfoNote("Many municipalities charge more per kWh the more you use (called block or step tariffs). For now, enter your typical rate. You'll be able to fine-tune your tariff later.")
        Spacer(Modifier.height(16.dp))
    }

    // ============ The date picker dialog ============
    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = draft.lastPurchaseDateMillis,
            selectableDates = object : SelectableDates {
                // No future dates: you can't have already bought tomorrow's electricity.
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtcMidnightMillis()
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { picked -> viewModel.update { it.copy(lastPurchaseDateMillis = picked) } }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = pickerState) }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

// A number box that: shows a decimal keyboard, rejects letters as you type,
// and shows an error message underneath when the value is out of range.
@Composable
private fun DecimalField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    suffix: String? = null,
    error: String? = null,
    helper: String? = null,
    imeAction: ImeAction = ImeAction.Next,
) {
    OutlinedTextField(
        value = value,
        // sanitizeDecimal returns null for a bad keystroke, so it's simply ignored.
        onValueChange = { input -> sanitizeDecimal(input)?.let(onValueChange) },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        prefix = if (prefix != null) { { Text(prefix) } } else null,
        suffix = if (suffix != null) { { Text(suffix) } } else null,
        isError = error != null,
        supportingText = (error ?: helper)?.let { message -> { Text(message) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
        shape = RoundedCornerShape(16.dp),
    )
}

private fun rand(value: Double) = String.format(Locale.getDefault(), "R%.2f", value)

// Picker dates are "midnight UTC of that day", so read them back in UTC.
private fun formatDate(utcMillis: Long): String =
    Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))