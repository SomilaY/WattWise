package com.wattwise.designsystem.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

// Solid dot = measured. Hollow dot = estimated. The same visual language everywhere.
@Composable
fun MeasuredBadge(measured: Boolean, modifier: Modifier = Modifier) {
    if (measured) DataBadge("Measured", MaterialTheme.colorScheme.primary, modifier, filled = true)
    else DataBadge("Estimated", MaterialTheme.colorScheme.secondary, modifier, filled = false)
}