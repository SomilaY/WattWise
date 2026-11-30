package com.wattwise.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.automirrored.rounded.Help
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.NavRow

@Composable
fun ProfileScreen(
    onOpenHousehold: () -> Unit,
    onOpenTariff: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAppliances: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenHelp: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val unreadAlerts by viewModel.unreadAlerts.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Profile", style = MaterialTheme.typography.headlineMedium)
        }
        item {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(settings?.municipality?.takeIf(String::isNotBlank) ?: "Your home", style = MaterialTheme.typography.titleLarge)
                    Text(
                        listOfNotNull(settings?.propertyType?.name?.lowercase()?.replaceFirstChar { it.uppercase() },
                            settings?.provider?.takeIf(String::isNotBlank)).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item { NavRow(icon = Icons.Rounded.Home, title = "Household", subtitle = "Your home and household details", onClick = onOpenHousehold) }
        item { NavRow(icon = Icons.Rounded.Receipt, title = "Tariff", subtitle = "Your electricity provider and rates", onClick = onOpenTariff) }
        item {
            NavRow(
                icon = Icons.Rounded.Notifications,
                title = "Notifications",
                subtitle = if (unreadAlerts > 0) "$unreadAlerts new · alerts and preferences" else "Alerts and preferences",
                onClick = onOpenNotifications,
            )
        }
        item { NavRow(icon = Icons.Rounded.Power, title = "Appliances", subtitle = "Manage your appliances", onClick = onOpenAppliances) }
        item { NavRow(icon = Icons.Rounded.History, title = "History", subtitle = "Meter readings and purchases", onClick = onOpenHistory) }
        item(key = "help") {
            NavRow(
                icon = Icons.AutoMirrored.Rounded.Help,
                title = "Help and FAQ",
                subtitle = "Answers to common questions",
                onClick = onOpenHelp,
            )
        }
    }
}
