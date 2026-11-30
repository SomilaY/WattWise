package com.wattwise.feature.appliances

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wattwise.domain.model.Appliance
import com.wattwise.domain.repository.ApplianceRepository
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

data class AppliancesUiState(
    val loaded: Boolean = false,
    val appliances: List<Appliance> = emptyList(),
    val costPerKwh: Double = 0.0,        // used for the "about R… a month" estimates
)

@HiltViewModel
class AppliancesViewModel @Inject constructor(
    private val applianceRepository: ApplianceRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<AppliancesUiState> = combine(
        applianceRepository.observeAppliances(),
        settingsRepository.settings,
    ) { appliances, settings ->
        AppliancesUiState(loaded = true, appliances = appliances, costPerKwh = settings.costPerKwh)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppliancesUiState())

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // Add or edit: the database replaces a row with the same id.
    suspend fun save(appliance: Appliance): Boolean = try {
        applianceRepository.save(appliance)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    fun delete(appliance: Appliance) = guarded("We couldn't delete that appliance.") { applianceRepository.delete(appliance.id) }
    fun restore(appliance: Appliance) = guarded("We couldn't restore that appliance.") { applianceRepository.save(appliance) }

    private fun guarded(errorMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _messages.tryEmit(errorMessage)
            }
        }
    }
}