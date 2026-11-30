package com.wattwise.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.InfoNote
import com.wattwise.designsystem.components.NavRow
import com.wattwise.designsystem.components.NumberStepper
import com.wattwise.designsystem.components.PremiumButton
import com.wattwise.designsystem.components.SkeletonBlock
import com.wattwise.designsystem.notifications.rememberEnableNotifications
import com.wattwise.designsystem.notifications.rememberNotificationsEnabled
import com.wattwise.designsystem.notifications.rememberOpenNotificationSettings
import com.wattwise.domain.engine.AlertEvaluator
import com.wattwise.domain.model.AlertRecord
import com.wattwise.domain.model.AlertType
import com.wattwise.domain.model.UserSettings
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.Instant

@Composable
fun NotificationCentreScreen(onBack: () -> Unit, viewModel: NotificationsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val notificationsEnabled by rememberNotificationsEnabled()
    val enableNotifications = rememberEnableNotifications()
    val openSystemSettings = rememberOpenNotificationSettings()

    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableStateOf(0) }               // 0 = Recent, 1 = Preferences
    var confirmClear by remember { mutableStateOf(false) }
    val now = remember { Instant.now() }                             // for "5 min ago" labels

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }

    // Mark alerts as read once they've been on screen for a moment, so the unread
    // dots get seen first. Re-runs if new unread alerts arrive while the screen is open.
    val hasUnread = state.alerts.any { !it.isRead }
    LaunchedEffect(tab, hasUnread) {
        if (tab == 0 && hasUnread) {
            delay(1_500)
            viewModel.markAllRead()
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---- Header ----
            item(key = "header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
                    Text(
                        "Notifications",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    if (tab == 0 && state.alerts.isNotEmpty()) {
                        TextButton(onClick = { confirmClear = true }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Clear all") }
                    }
                }
            }

            // ---- "Notifications are off" banner (only when they are) ----
            if (!notificationsEnabled) {
                item(key = "banner") {
                    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                        Text("Notifications are turned off", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Alerts still appear in this list, but WattWise can't send them to your phone.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(16.dp))
                        PremiumButton("Turn on notifications", enableNotifications, Modifier.fillMaxWidth())
                    }
                }
            }

            // ---- Recent | Preferences ----
            item(key = "tabs") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Recent") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Preferences") })
                }
            }

            if (!state.loaded) {
                item(key = "loading") { SkeletonBlock(Modifier.fillMaxWidth().height(110.dp)) }
            } else if (tab == 0) {
                // ============ RECENT ============
                if (state.alerts.isEmpty()) {
                    item(key = "empty") {
                        GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {
                            Text("No alerts right now", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "WattWise will let you know when your units are getting low, when it's time for a new meter reading, or when usage is unusually high. Nothing needs your attention at the moment.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(state.alerts, key = { it.id }) { alert ->
                        AlertCard(alert, now, onDismiss = { viewModel.dismiss(alert) })
                    }
                }
            } else {
                // ============ PREFERENCES ============
                val settings = state.settings
                if (settings != null) {
                    item(key = "types") { AlertTypesCard(settings, viewModel::setAlertEnabled) }
                    item(key = "thresholds") { ThresholdsCard(settings, viewModel::setLowDays, viewModel::setMissingReadingDays) }
                    item(key = "quiet") {
                        InfoNote(
                            "WattWise doesn't send alerts between ${AlertEvaluator.QUIET_START_HOUR}:00 and 0${AlertEvaluator.QUIET_END_HOUR}:00. " +
                                    "Anything due overnight is sent in the morning."
                        )
                    }
                    item(key = "system") {
                        NavRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Sound and display",
                            subtitle = "Choose how each kind of alert looks and sounds",
                            onClick = openSystemSettings,
                        )
                    }
                }
            }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp))
    }

    // "Clear all" asks first, and explains what it does (and doesn't) do.
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all alerts?") },
            text = { Text("They'll be hidden from this list. WattWise won't send the same alerts again.") },
            confirmButton = { TextButton(onClick = { confirmClear = false; viewModel.clearAll() }) { Text("Clear all") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
}

// ---------------------------------------------------------------
// One alert in the list
// ---------------------------------------------------------------
private fun AlertType.icon(): ImageVector = when (this) {
    AlertType.LOW_ELECTRICITY -> Icons.Rounded.Bolt
    AlertType.PREDICTED_DEPLETION -> Icons.Rounded.Schedule
    AlertType.UPCOMING_PURCHASE -> Icons.Rounded.AddCard
    AlertType.CONSUMPTION_SPIKE -> Icons.Rounded.TrendingUp
    AlertType.MISSING_READING -> Icons.Rounded.Speed
}

private fun ago(from: Instant, now: Instant): String {
    val minutes = Duration.between(from, now).toMinutes().coerceAtLeast(0)
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 48 * 60 -> "${minutes / 60} h ago"
        else -> "${minutes / (24 * 60)} days ago"
    }
}

@Composable
private fun AlertCard(alert: AlertRecord, now: Instant, onDismiss: () -> Unit) {
    val accent = MaterialTheme.colorScheme.secondary

    GlassCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 4.dp)) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.size(44.dp).background(accent.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(alert.type.icon(), contentDescription = null, tint = accent) }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // The unread dot. The word "New" is there too, so it isn't colour alone.
                    if (!alert.isRead) {
                        Box(Modifier.size(8.dp).background(accent, CircleShape))
                    }
                    Text(
                        alert.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!alert.isRead) {
                        Text("New", style = MaterialTheme.typography.labelLarge, color = accent)
                    }
                }
                Text(alert.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(ago(alert.createdAt, now), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Dismiss alert: ${alert.title}")
            }
        }
    }
}

// ---------------------------------------------------------------
// Preferences: one switch per alert type
// ---------------------------------------------------------------
private data class AlertTypeInfo(val type: AlertType, val title: String, val description: String)

private val alertTypeInfos = listOf(
    AlertTypeInfo(AlertType.LOW_ELECTRICITY, "Low electricity", "When your units are getting low or almost out."),
    AlertTypeInfo(AlertType.PREDICTED_DEPLETION, "Predicted run-out", "An early heads-up when your units are estimated to run out within a week."),
    AlertTypeInfo(AlertType.UPCOMING_PURCHASE, "Top-up reminders", "When it's about the time you usually buy electricity."),
    AlertTypeInfo(AlertType.CONSUMPTION_SPIKE, "Usage spikes", "When a day's usage was much higher than usual."),
    AlertTypeInfo(AlertType.MISSING_READING, "Meter reading reminders", "When your last meter reading is getting old."),
)

@Composable
private fun AlertTypesCard(settings: UserSettings, onChange: (AlertType, Boolean) -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Which alerts do you want?", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        alertTypeInfos.forEachIndexed { index, info ->
            val enabled = info.type !in settings.disabledAlertTypes
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

            // The WHOLE row is the toggle target (48dp+), and TalkBack reads it as a switch.
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .toggleable(value = enabled, role = Role.Switch, onValueChange = { onChange(info.type, it) })
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(info.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(info.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = enabled, onCheckedChange = null)       // the Row handles the click
            }
        }
    }
}

// ---------------------------------------------------------------
// Preferences: how sensitive the alerts are
// ---------------------------------------------------------------
@Composable
private fun ThresholdsCard(
    settings: UserSettings,
    onLowDays: (Int) -> Unit,
    onMissingDays: (Int) -> Unit,
) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text("How sensitive?", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))

        NumberStepper(
            label = "Low electricity under",
            valueText = "${settings.lowDaysThreshold} days",
            onDecrement = { onLowDays(settings.lowDaysThreshold - 1) },
            onIncrement = { onLowDays(settings.lowDaysThreshold + 1) },
            canDecrement = settings.lowDaysThreshold > 2,
            canIncrement = settings.lowDaysThreshold < 7,
        )
        Text(
            "You'll be told when fewer than this many days of electricity are estimated to remain.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

        NumberStepper(
            label = "Reading reminder after",
            valueText = "${settings.missingReadingDays} days",
            onDecrement = { onMissingDays(settings.missingReadingDays - 1) },
            onIncrement = { onMissingDays(settings.missingReadingDays + 1) },
            canDecrement = settings.missingReadingDays > 2,
            canIncrement = settings.missingReadingDays < 14,
        )
        Text(
            "You'll be nudged when your last meter reading is this old.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}