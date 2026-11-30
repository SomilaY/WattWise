package com.wattwise.designsystem.sheets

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

// Add mode: leave initialUnits and initialAt null. Edit mode: pass the existing values.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingSheet(
    onDismiss: () -> Unit,
    onSave: suspend (units: Double, at: Instant) -> Boolean,
    initialUnits: Double? = null,
    initialAt: Instant? = null,
) {
    val editing = initialAt != null
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var unitsText by rememberSaveable { mutableStateOf(initialUnits?.let { plainNumber(it) } ?: "") }
    var dateMillis by remember { mutableStateOf(if (initialAt != null) utcMidnightMillisOf(initialAt) else todayUtcMidnightMillis()) }
    var dateChanged by remember { mutableStateOf(false) }      // did the user pick a different date?
    var showPicker by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val units = parseLocalizedDecimal(unitsText)
    val valid = units != null && units in 0.0..5000.0

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 24.dp),
        ) {
            Text(if (editing) "Edit meter reading" else "Add a meter reading", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                "Enter the units your meter shows.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))

            DecimalField(
                label = "Units remaining",
                value = unitsText,
                onValueChange = { unitsText = it },
                modifier = Modifier.fillMaxWidth(),
                suffix = "kWh",
                error = if (unitsText.isNotBlank() && !valid) "Enter a value between 0 and 5000." else null,
            )
            Spacer(Modifier.height(8.dp))

            OutlinedButton(
                onClick = { showPicker = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                shape = RoundedCornerShape(16.dp),
            ) { Text("Date: ${formatPickedDate(dateMillis)}") }

            Spacer(Modifier.height(12.dp))
            InfoNote(
                if (editing) "Changing a reading changes your forecast."
                else "You can back-date a reading, for example last week's. Earlier readings help WattWise learn your usage faster."
            )

            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }

            Spacer(Modifier.height(20.dp))
            PremiumButton(
                text = if (saving) "Saving…" else if (editing) "Save changes" else "Save reading",
                enabled = valid && !saving,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val value = units ?: return@PremiumButton
                    // Editing without touching the date keeps the ORIGINAL timestamp, time of day included.
                    val at = if (initialAt != null && !dateChanged) initialAt else pickedInstant(dateMillis, Instant.now())
                    saving = true
                    error = null
                    scope.launch {
                        if (onSave(value, at)) {
                            sheetState.hide()
                            onDismiss()
                        } else {
                            saving = false
                            error = "We couldn't save that reading. Please try again."
                        }
                    }
                },
            )
        }
    }

    if (showPicker) {
        PastDatePickerDialog(
            initialMillis = dateMillis,
            onConfirm = { dateMillis = it; dateChanged = true },
            onDismiss = { showPicker = false },
        )
    }
}
