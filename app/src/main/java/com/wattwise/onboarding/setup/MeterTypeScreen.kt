package com.wattwise.onboarding.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.components.InfoNote
import com.wattwise.designsystem.components.SelectionCard
import com.wattwise.domain.model.MeterType

@Composable
fun MeterTypeScreen(viewModel: SetupViewModel, onBack: () -> Unit, onContinue: () -> Unit) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()

    SetupScaffold(
        step = 1,
        title = "How do you pay for electricity?",
        subtitle = "This tells WattWise how to track your units.",
        onBack = onBack,
        primaryLabel = "Continue",
        primaryEnabled = draft.meterType != null,     // can't continue until one is chosen
        onPrimary = onContinue,
    ) {
        SelectionCard(
            title = "Prepaid",
            subtitle = "You buy units in advance, and your meter counts down.",
            selected = draft.meterType == MeterType.PREPAID,
            onClick = { viewModel.update { it.copy(meterType = MeterType.PREPAID) } },
            leading = { MeterIcon(Icons.Rounded.Bolt) },
        )
        Spacer(Modifier.height(12.dp))
        SelectionCard(
            title = "Postpaid",
            subtitle = "You get a bill each month for what you used.",
            selected = draft.meterType == MeterType.POSTPAID,
            onClick = { viewModel.update { it.copy(meterType = MeterType.POSTPAID) } },
            leading = { MeterIcon(Icons.Rounded.ReceiptLong) },
        )

        // Honest about what postpaid users will and won't get.
        if (draft.meterType == MeterType.POSTPAID) {
            Spacer(Modifier.height(16.dp))
            InfoNote("With postpaid you'll see your usage and spending. The run-out countdown is designed for prepaid meters, where units count down.")
        }
    }
}

// Round glowing badge behind each icon.
@Composable
private fun MeterIcon(icon: ImageVector) {
    Box(
        modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
    }
}