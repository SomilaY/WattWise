package com.wattwise.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wattwise.domain.engine.EnergyEngine
import com.wattwise.domain.engine.EnergySnapshot
import com.wattwise.domain.model.DataKind
import com.wattwise.domain.model.Purchase
import com.wattwise.domain.model.Reading
import com.wattwise.domain.model.UserSettings
import com.wattwise.domain.repository.ApplianceRepository
import com.wattwise.domain.repository.PurchaseRepository
import com.wattwise.domain.repository.ReadingRepository
import com.wattwise.domain.repository.SettingsRepository
import com.wattwise.domain.repository.AlertLogRepository
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

// ---------------------------------------------------------------
// THE PLATE: everything the dashboard screen can possibly show.
// Exactly one of these at a time, so the screen can't end up in an
// impossible combination such as "loading AND error".
// ---------------------------------------------------------------
sealed interface DashboardUiState {
    data object Loading : DashboardUiState
    data class Ready(
        val settings: UserSettings,
        val snapshot: EnergySnapshot,
        val now: Instant,
        val readingCount: Int,
    ) : DashboardUiState
    data class Error(val message: String) : DashboardUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val readingRepository: ReadingRepository,
    private val purchaseRepository: PurchaseRepository,
    private val applianceRepository: ApplianceRepository,
    private val alertLogRepository: AlertLogRepository,
    private val engine: EnergyEngine,
    private val clock: Clock,
) : ViewModel() {

    // Bumping this number restarts the whole pipeline. That's how "Try again" works.
    private val retryTrigger = MutableStateFlow(0)

    // Emits "now" immediately, then once a minute.
    private fun ticker(): Flow<Instant> = flow {
        while (true) {
            emit(clock.instant())
            delay(60_000)
        }
    }

    private fun buildState(): Flow<DashboardUiState> = combine(
        settingsRepository.settings,
        readingRepository.observeReadings(),
        purchaseRepository.observePurchases(),
        applianceRepository.observeAppliances(),
        ticker(),
    ) { settings, readings, purchases, appliances, now ->
        // Whenever ANY ingredient changes, the chef re-cooks the snapshot.
        val plate: DashboardUiState = DashboardUiState.Ready(
            settings = settings,
            snapshot = engine.snapshot(readings, purchases, appliances, settings.costPerKwh, now),
            now = now,
            readingCount = readings.size,
        )
        plate
    }
        .flowOn(Dispatchers.Default)     // heavy maths runs OFF the main thread: no jank
        .catch { emit(DashboardUiState.Error("We couldn't load your data.")) }

    val uiState: StateFlow<DashboardUiState> = retryTrigger
        .flatMapLatest { buildState() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),   // stop work 5s after the screen leaves
            initialValue = DashboardUiState.Loading,
        )

    fun retry() = retryTrigger.update { it + 1 }

    // The number on the bell.
    val unreadAlerts: StateFlow<Int> = alertLogRepository.observeAlerts()
        .map { alerts -> alerts.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    // "Not now" on the alerts card: never show it again.
    fun dismissAlertsPrompt() {
        viewModelScope.launch { settingsRepository.update { it.copy(alertsPromptDismissed = true) } }
    }

    // Returns true if saved. The sheet uses the answer to show success or an error.
    suspend fun addReading(units: Double, at: Instant): Boolean = try {
        readingRepository.add(Reading(timestamp = at, unitsRemaining = units, kind = DataKind.MEASURED))
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }

    // Same pattern as addReading: true = saved, false = something went wrong.
    suspend fun addPurchase(amountRand: Double, units: Double, at: Instant): Boolean = try {
        purchaseRepository.add(
            Purchase(timestamp = at, amountRand = amountRand, unitsBought = units, kind = DataKind.MEASURED)
        )
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }
}