package com.wattwise.feature.appliances

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.InfoNote
import com.wattwise.designsystem.components.NumberStepper
import com.wattwise.designsystem.components.PremiumButton
import com.wattwise.domain.model.Appliance
import com.wattwise.domain.model.ApplianceType
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplianceSheet(
    initial: Appliance?,                      // null = adding, otherwise editing this one
    costPerKwh: Double,
    onDismiss: () -> Unit,
    onSave: suspend (Appliance) -> Boolean,
) {
    val editing = initial != null
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var type by remember { mutableStateOf(initial?.type ?: ApplianceType.KETTLE) }
    var name by remember { mutableStateOf(initial?.name ?: ApplianceType.KETTLE.displayName) }
    var nameTouched by remember { mutableStateOf(editing) }       // once the user types a name, we stop overwriting it
    var wattsText by remember { mutableStateOf((initial?.watts ?: ApplianceType.KETTLE.typicalWatts).toString()) }
    var hours by remember { mutableStateOf(initial?.hoursPerDay ?: ApplianceType.KETTLE.typicalHoursPerDay) }
    var quantity by remember { mutableStateOf(initial?.quantity ?: 1) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val watts = wattsText.toIntOrNull()
    val wattsValid = watts != null && watts in 1..20000
    val valid = name.isNotBlank() && wattsValid

    // The live estimate, using the domain's own formula.
    val dailyKwh = if (watts != null) {
        Appliance(name = name, type = type, watts = watts, hoursPerDay = hours, quantity = quantity).estimatedDailyKwh
    } else 0.0

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 24.dp),
        ) {
            Text(if (editing) "Edit appliance" else "Add an appliance", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))

            // ---- Type chips ----
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ApplianceType.entries.forEach { option ->
                    FilterChip(
                        selected = type == option,
                        onClick = {
                            type = option
                            if (!editing) {
                                // Adding: start from this type's typical values.
                                wattsText = option.typicalWatts.toString()
                                hours = option.typicalHoursPerDay
                                if (!nameTouched) name = option.displayName
                            }
                        },
                        label = { Text(option.displayName) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(40); nameTouched = true },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Name") },
                supportingText = { Text("For example “Bedroom TV”") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )
            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = wattsText,
                onValueChange = { text -> if (text.length <= 5 && text.all { it.isDigit() }) wattsText = text },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Power") },
                suffix = { Text("W") },
                isError = !wattsValid,
                supportingText = { Text(if (wattsValid) "Check the label on your appliance for the exact figure" else "Enter a value from 1 to 20000") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
            )
            Spacer(Modifier.height(4.dp))

            NumberStepper(
                label = "Hours per day",
                valueText = if (hours % 1.0 == 0.0) "${hours.toInt()} h" else "$hours h",
                onDecrement = { hours = (hours - 0.5).coerceAtLeast(0.5) },
                onIncrement = { hours = (hours + 0.5).coerceAtMost(24.0) },
                canDecrement = hours > 0.5,
                canIncrement = hours < 24.0,
            )
            NumberStepper(
                label = "How many",
                valueText = "$quantity",
                onDecrement = { quantity = (quantity - 1).coerceAtLeast(1) },
                onIncrement = { quantity = (quantity + 1).coerceAtMost(10) },
                canDecrement = quantity > 1,
                canIncrement = quantity < 10,
            )

            // Honest labelling: a calculation from the user's own guesses, not a measurement.
            Spacer(Modifier.height(8.dp))
            val monthly = if (costPerKwh > 0) " · about ${String.format(Locale.getDefault(), "R%,.0f", dailyKwh * 30 * costPerKwh)} a month" else ""
            Text(
                "About ${String.format(Locale.getDefault(), "%.1f", dailyKwh)} kWh a day$monthly (estimate)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary,
            )
            if (type == ApplianceType.FRIDGE) {
                Spacer(Modifier.height(8.dp))
                InfoNote("A fridge switches on and off, so “hours per day” counts hours at full power. 8 is a common starting point.")
            }

            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(20.dp))
            PremiumButton(
                text = if (saving) "Saving…" else if (editing) "Save changes" else "Add appliance",
                enabled = valid && !saving,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val w = watts ?: return@PremiumButton
                    saving = true
                    error = null
                    scope.launch {
                        val ok = onSave(
                            Appliance(
                                id = initial?.id ?: 0,         // same id = replace; 0 = brand new
                                name = name.trim(),
                                type = type,
                                watts = w,
                                hoursPerDay = hours,
                                quantity = quantity,
                            )
                        )
                        if (ok) {
                            sheetState.hide()
                            onDismiss()
                        } else {
                            saving = false
                            error = "We couldn't save that appliance. Please try again."
                        }
                    }
                },
            )
        }
    }
}