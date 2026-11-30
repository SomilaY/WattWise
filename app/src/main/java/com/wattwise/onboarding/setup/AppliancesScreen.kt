package com.wattwise.onboarding.setup

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.components.EnergyPulse
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.NumberStepper
import com.wattwise.designsystem.components.SelectionCard
import com.wattwise.domain.model.Appliance
import com.wattwise.domain.model.ApplianceType
import java.util.Locale

@Composable
fun AppliancesScreen(viewModel: SetupViewModel, onBack: () -> Unit, onFinished: () -> Unit) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val saveState by viewModel.saveState.collectAsStateWithLifecycle()
    val saving = saveState is SaveState.Saving

    // When saving succeeds, move on. (LaunchedEffect runs once per state change.)
    LaunchedEffect(saveState) { if (saveState is SaveState.Done) onFinished() }

    // Block the system back gesture mid-save, so we can't leave a half-finished flow.
    BackHandler(enabled = saving) { }

    SetupScaffold(
        step = 6,
        title = "What's plugged in?",
        subtitle = "Add your main appliances so WattWise can estimate which ones use the most. This step is optional.",
        onBack = if (saving) null else onBack,
        primaryLabel = if (saving) "Saving…" else "Finish setup",
        primaryEnabled = !saving,
        onPrimary = { viewModel.finish(includeAppliances = true) },
        secondaryLabel = "Skip this step",
        onSecondary = { viewModel.finish(includeAppliances = false) },   // skipping discards ticked appliances
    ) {
        ApplianceType.entries.filter { it != ApplianceType.OTHER }.forEach { type ->
            val selected = type in draft.appliances

            SelectionCard(
                title = type.displayName,
                subtitle = "Typically around ${type.typicalWatts} W",
                selected = selected,
                role = Role.Checkbox,      // several can be ticked, so it's a checkbox not a radio button
                onClick = { viewModel.toggleAppliance(type) },
            )

            // The editor panel slides open under a ticked appliance.
            AnimatedVisibility(selected) {
                draft.appliances[type]?.let { appliance ->
                    ApplianceEditor(type, appliance) { viewModel.updateAppliance(type, it) }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        // ---- Save status: loading and error states ----
        if (saving) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
                EnergyPulse(diameter = 48.dp)       // our pulse replaces a spinner
            }
        }
        (saveState as? SaveState.Error)?.let { error ->
            Text(error.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ApplianceEditor(type: ApplianceType, appliance: ApplianceDraft, onChange: (ApplianceDraft) -> Unit) {
    // The watts box keeps its own text, so the user can clear it while retyping.
    var wattsText by remember(type) { mutableStateOf(appliance.watts.toString()) }
    val wattsValid = wattsText.toIntOrNull()?.let { it in 1..20000 } ?: false

    // Build a real domain Appliance just to reuse its estimate formula.
    val dailyKwh = Appliance(
        name = type.displayName, type = type, watts = appliance.watts,
        hoursPerDay = appliance.hoursPerDay, quantity = appliance.quantity,
    ).estimatedDailyKwh

    GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        NumberStepper(
            label = "How many",
            valueText = "${appliance.quantity}",
            onDecrement = { onChange(appliance.copy(quantity = (appliance.quantity - 1).coerceAtLeast(1))) },
            onIncrement = { onChange(appliance.copy(quantity = (appliance.quantity + 1).coerceAtMost(6))) },
            canDecrement = appliance.quantity > 1,
            canIncrement = appliance.quantity < 6,
        )
        NumberStepper(
            label = "Hours per day",
            valueText = formatHours(appliance.hoursPerDay),
            onDecrement = { onChange(appliance.copy(hoursPerDay = (appliance.hoursPerDay - 0.5).coerceAtLeast(0.5))) },
            onIncrement = { onChange(appliance.copy(hoursPerDay = (appliance.hoursPerDay + 0.5).coerceAtMost(24.0))) },
            canDecrement = appliance.hoursPerDay > 0.5,
            canIncrement = appliance.hoursPerDay < 24.0,
        )
        if (type == ApplianceType.FRIDGE) {
            Text(
                "A fridge switches on and off, so this counts hours at full power. 8 is a common starting point.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = wattsText,
            onValueChange = { text ->
                // Digits only, max 5 characters.
                if (text.length <= 5 && text.all { it.isDigit() }) {
                    wattsText = text
                    // Only push a VALID number back to the draft.
                    text.toIntOrNull()?.takeIf { it in 1..20000 }?.let { onChange(appliance.copy(watts = it)) }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Power") },
            suffix = { Text("W") },
            isError = !wattsValid,
            supportingText = { Text(if (wattsValid) "Check the label on your appliance for the exact figure" else "Enter a value from 1 to 20000") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(16.dp),
        )

        // Honest labelling: this is a calculation from guesses, not a measurement.
        Spacer(Modifier.height(8.dp))
        Text(
            "About ${String.format(Locale.getDefault(), "%.1f", dailyKwh)} kWh per day (estimate)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
        )
    }
}

private fun formatHours(hours: Double): String =
    if (hours % 1.0 == 0.0) "${hours.toInt()} h" else "$hours h"