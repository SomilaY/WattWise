package com.wattwise.feature.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.ActionTile

@Composable
fun QuickActions(
    onAddPurchase: () -> Unit,
    onAddReading: () -> Unit,
    onAddAppliance: () -> Unit,
    onViewForecasts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ActionTile(Icons.Rounded.AddCard, "Add purchase", onAddPurchase, Modifier.weight(1f).fillMaxHeight())
        ActionTile(Icons.Rounded.Speed, "Add reading", onAddReading, Modifier.weight(1f).fillMaxHeight())
        ActionTile(Icons.Rounded.Power, "Add appliance", onAddAppliance, Modifier.weight(1f).fillMaxHeight())
        ActionTile(Icons.Rounded.Insights, "Forecasts", onViewForecasts, Modifier.weight(1f).fillMaxHeight())
    }
}