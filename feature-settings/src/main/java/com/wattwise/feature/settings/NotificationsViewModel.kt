package com.wattwise.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wattwise.domain.model.AlertRecord
import com.wattwise.domain.model.AlertType
import com.wattwise.domain.model.UserSettings
import com.wattwise.domain.repository.AlertLogRepository
import com.wattwise.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotificationsUiState(
    val loaded: Boolean = false,
    val alerts: List<AlertRecord> = emptyList(),      // newest first, dismissed ones hidden
    val settings: UserSettings? = null,
)

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val alertLogRepository: AlertLogRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<NotificationsUiState> = combine(
        alertLogRepository.observeAlerts(),
        settingsRepository.settings,
    ) { alerts, settings ->
        NotificationsUiState(loaded = true, alerts = alerts, settings = settings)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationsUiState())

    // One-off error messages for the screen's snackbar.
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // ---- The inbox ----
    fun markAllRead() = guarded(null) { alertLogRepository.markAllRead() }
    fun dismiss(alert: AlertRecord) = guarded("We couldn't dismiss that alert.") { alertLogRepository.archive(alert.id) }
    fun clearAll() = guarded("We couldn't clear your alerts.") { alertLogRepository.archiveAll() }

    // ---- Preferences (each change saves immediately) ----
    fun setAlertEnabled(type: AlertType, enabled: Boolean) = guarded("We couldn't save that change.") {
        settingsRepository.update { s ->
            s.copy(disabledAlertTypes = if (enabled) s.disabledAlertTypes - type else s.disabledAlertTypes + type)
        }
    }

    fun setLowDays(days: Int) = guarded("We couldn't save that change.") {
        settingsRepository.update { it.copy(lowDaysThreshold = days.coerceIn(2, 7)) }
    }

    fun setMissingReadingDays(days: Int) = guarded("We couldn't save that change.") {
        settingsRepository.update { it.copy(missingReadingDays = days.coerceIn(2, 14)) }
    }

    // errorMessage == null means "fail silently" (used for the automatic mark-as-read).
    private fun guarded(errorMessage: String?, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (errorMessage != null) _messages.tryEmit(errorMessage)
            }
        }
    }
}