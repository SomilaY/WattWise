package com.wattwise.feature.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.IconButton
import com.wattwise.designsystem.notifications.rememberEnableNotifications
import com.wattwise.designsystem.notifications.rememberNotificationsEnabled
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.PremiumButton
import com.wattwise.designsystem.components.SkeletonBlock
import com.wattwise.designsystem.sheets.PurchaseSheet
import com.wattwise.designsystem.sheets.ReadingSheet
import com.wattwise.domain.engine.Forecast
import com.wattwise.domain.model.MeterType

@Composable
fun DashboardScreen(
    onOpenAppliances: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenNotifications: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val unreadAlerts by viewModel.unreadAlerts.collectAsStateWithLifecycle()
    val notificationsEnabled by rememberNotificationsEnabled()
    val enableNotifications = rememberEnableNotifications()
    var showAddReading by rememberSaveable { mutableStateOf(false) }
    var showAddPurchase by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") {
            val ready = state as? DashboardUiState.Ready
            DashboardHeader(
                subtitle = ready?.settings?.let { listOf(it.municipality, it.provider).filter(String::isNotBlank).joinToString(" · ") },
                showAdd = ready != null && ready.settings.meterType != MeterType.POSTPAID,
                unreadAlerts = unreadAlerts,
                onAddReading = { showAddReading = true },
                onOpenNotifications = onOpenNotifications,
            )
        }

        when (val s = state) {
            is DashboardUiState.Loading -> item(key = "loading") { DashboardSkeleton() }
            is DashboardUiState.Error -> item(key = "error") { ErrorCard(s.message, onRetry = viewModel::retry) }
            is DashboardUiState.Ready -> {
                item(key = "hero") { HeroSection(s, onAddReading = { showAddReading = true }) }

                if (s.settings.meterType != MeterType.POSTPAID) {
                    // Offer alerts once, politely: only if they're off and the user hasn't said "Not now".
                    if (!notificationsEnabled && !s.settings.alertsPromptDismissed) {
                        item(key = "alerts-prompt") {
                            AlertsPromptCard(onTurnOn = enableNotifications, onDismiss = viewModel::dismissAlertsPrompt)
                        }
                    }
                    item(key = "stats") { StatCardsGrid(s) }
                    item(key = "actions") {
                        QuickActions(
                            onAddPurchase = { showAddPurchase = true },
                            onAddReading = { showAddReading = true },
                            onAddAppliance = onOpenAppliances,
                            onViewForecasts = onOpenInsights,
                        )
                    }
                    item(key = "history") {
                        TextButton(onClick = onOpenHistory, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("View purchase and reading history")
                        }
                    }
                    item(key = "insights") { InsightsSection(s) }
                    item(key = "charts") { MiniChartsCard(s.snapshot.charts) }
                }
            }
        }
    }

    if (showAddReading) {
        ReadingSheet(
            onDismiss = { showAddReading = false },
            onSave = { units, at -> viewModel.addReading(units, at) },
        )
    }
    if (showAddPurchase) {
        PurchaseSheet(
            onDismiss = { showAddPurchase = false },
            onSave = { amount, units, at -> viewModel.addPurchase(amount, units, at) },
        )
    }
}

@Composable
private fun HeroSection(state: DashboardUiState.Ready, onAddReading: () -> Unit) {
    when {
        state.settings.meterType == MeterType.POSTPAID -> PostpaidCard()
        else -> when (val forecast = state.snapshot.forecast) {
            is Forecast.Available -> HeroCountdownCard(forecast, state.now)
            is Forecast.Unavailable -> HeroEmptyCard(forecast.reason, onAddReading)
        }
    }
}

@Composable
private fun DashboardHeader(
    subtitle: String?,
    showAdd: Boolean,
    unreadAlerts: Int,
    onAddReading: () -> Unit,
    onOpenNotifications: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                "Home",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },
            )
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // The bell, with a count badge when there's something new.
        IconButton(onClick = onOpenNotifications) {
            BadgedBox(badge = { if (unreadAlerts > 0) Badge { Text("$unreadAlerts") } }) {
                Icon(
                    Icons.Rounded.Notifications,
                    contentDescription = if (unreadAlerts > 0) "Notifications, $unreadAlerts unread" else "Notifications",
                )
            }
        }
        if (showAdd) {
            FilledTonalIconButton(onClick = onAddReading) {
                Icon(Icons.Rounded.Add, contentDescription = "Add meter reading")
            }
        }
    }
}

@Composable
private fun AlertsPromptCard(onTurnOn: () -> Unit, onDismiss: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        Text("Get helpful alerts", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "WattWise can let you know when your units are getting low or it's time for a new meter reading. Alerts are calm and infrequent, and you choose which ones you want.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        PremiumButton("Turn on alerts", onTurnOn, Modifier.fillMaxWidth())
        TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Not now") }
    }
}

// EMPTY STATE: no forecast yet. Say why, and offer the one action that fixes it.
@Composable
private fun HeroEmptyCard(reason: String, onAddReading: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
        Text("Electricity lifespan", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        Text(reason, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(20.dp))
        PremiumButton("Add a meter reading", onAddReading, Modifier.fillMaxWidth())
    }
}

@Composable
private fun PostpaidCard() {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
        Text("Postpaid tracking isn't available yet", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        Text(
            "The run-out countdown is built for prepaid meters, where your units count down. Support for postpaid meters needs a different approach, and it isn't available yet.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
        TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) { Text("Try again") }
    }
}

// LOADING STATE: the same shape as the real hero, so nothing jumps when data arrives.
@Composable
private fun DashboardSkeleton() {
    GlassCard(
        Modifier.fillMaxWidth().semantics { contentDescription = "Loading your dashboard" },
        contentPadding = PaddingValues(24.dp),
    ) {
        SkeletonBlock(Modifier.width(160.dp).height(20.dp))
        Spacer(Modifier.height(24.dp))
        SkeletonBlock(Modifier.size(220.dp).align(Alignment.CenterHorizontally), shape = CircleShape)
        Spacer(Modifier.height(24.dp))
        SkeletonBlock(Modifier.width(140.dp).height(24.dp).align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(12.dp))
        SkeletonBlock(Modifier.fillMaxWidth().height(16.dp))
        Spacer(Modifier.height(8.dp))
        SkeletonBlock(Modifier.fillMaxWidth(0.7f).height(16.dp))
    }
}