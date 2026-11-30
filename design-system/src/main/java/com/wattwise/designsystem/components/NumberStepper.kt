package com.wattwise.designsystem.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun NumberStepper(
    label: String,
    valueText: String,                  // what to display, e.g. "3" or "1.5 h"
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    canDecrement: Boolean = true,
    canIncrement: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current

    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))

        FilledTonalIconButton(
            onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onDecrement() },
            enabled = canDecrement,
        ) { Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label") }

        Text(
            text = valueText,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 64.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )

        FilledTonalIconButton(
            onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onIncrement() },
            enabled = canIncrement,
        ) { Icon(Icons.Rounded.Add, contentDescription = "Increase $label") }
    }
}