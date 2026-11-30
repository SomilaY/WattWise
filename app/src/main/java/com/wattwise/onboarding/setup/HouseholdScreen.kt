package com.wattwise.onboarding.setup

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Cottage
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Villa
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.NumberStepper
import com.wattwise.designsystem.components.SelectionTile
import com.wattwise.domain.model.PropertyType

@Composable
fun HouseholdScreen(viewModel: SetupViewModel, onBack: () -> Unit, onContinue: () -> Unit) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()

    SetupScaffold(
        step = 5,
        title = "Tell us about your home",
        subtitle = "This personalises your profile. You can change it any time.",
        onBack = onBack,
        primaryLabel = "Continue",
        primaryEnabled = draft.isHouseholdValid,       // a property type is required
        onPrimary = onContinue,
    ) {
        Text("Property type", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(12.dp))

        // A 2x2 grid of illustrated tiles, built from two rows.
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PropertyTile(PropertyType.APARTMENT, draft.propertyType) { viewModel.update { d -> d.copy(propertyType = it) } }
            PropertyTile(PropertyType.HOUSE, draft.propertyType) { viewModel.update { d -> d.copy(propertyType = it) } }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PropertyTile(PropertyType.TOWNHOUSE, draft.propertyType) { viewModel.update { d -> d.copy(propertyType = it) } }
            PropertyTile(PropertyType.RURAL_HOME, draft.propertyType) { viewModel.update { d -> d.copy(propertyType = it) } }
        }

        Spacer(Modifier.height(24.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            NumberStepper(
                label = "Bedrooms",
                valueText = if (draft.bedrooms >= 6) "6+" else "${draft.bedrooms}",
                onDecrement = { viewModel.update { it.copy(bedrooms = (it.bedrooms - 1).coerceAtLeast(1)) } },
                onIncrement = { viewModel.update { it.copy(bedrooms = (it.bedrooms + 1).coerceAtMost(6)) } },
                canDecrement = draft.bedrooms > 1,
                canIncrement = draft.bedrooms < 6,
            )
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            NumberStepper(
                label = "People living here",
                valueText = if (draft.occupants >= 12) "12+" else "${draft.occupants}",
                onDecrement = { viewModel.update { it.copy(occupants = (it.occupants - 1).coerceAtLeast(1)) } },
                onIncrement = { viewModel.update { it.copy(occupants = (it.occupants + 1).coerceAtMost(12)) } },
                canDecrement = draft.occupants > 1,
                canIncrement = draft.occupants < 12,
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

// RowScope. so the tile can claim half the row with Modifier.weight(1f).
@Composable
private fun RowScope.PropertyTile(type: PropertyType, selected: PropertyType?, onSelect: (PropertyType) -> Unit) {
    SelectionTile(
        title = type.label(),
        icon = type.icon(),
        selected = selected == type,
        onClick = { onSelect(type) },
        modifier = Modifier.weight(1f),
    )
}

private fun PropertyType.label() = when (this) {
    PropertyType.APARTMENT -> "Apartment"
    PropertyType.HOUSE -> "House"
    PropertyType.TOWNHOUSE -> "Townhouse"
    PropertyType.RURAL_HOME -> "Rural home"
}

private fun PropertyType.icon(): ImageVector = when (this) {
    PropertyType.APARTMENT -> Icons.Rounded.Apartment
    PropertyType.HOUSE -> Icons.Rounded.Home
    PropertyType.TOWNHOUSE -> Icons.Rounded.Villa
    PropertyType.RURAL_HOME -> Icons.Rounded.Cottage
}