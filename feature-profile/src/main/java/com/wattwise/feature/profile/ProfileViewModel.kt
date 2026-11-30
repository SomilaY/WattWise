package com.wattwise.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wattwise.domain.model.UserSettings
import com.wattwise.domain.repository.AlertLogRepository
import com.wattwise.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    alertLogRepository: AlertLogRepository,
) : ViewModel() {
    val settings: StateFlow<UserSettings?> = settingsRepository.settings
        .map { it as UserSettings? }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val unreadAlerts: StateFlow<Int> = alertLogRepository.observeAlerts()
        .map { alerts -> alerts.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        viewModelScope.launch { settingsRepository.update(transform) }
    }
}
