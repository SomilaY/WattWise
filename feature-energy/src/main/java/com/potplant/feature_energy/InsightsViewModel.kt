package com.wattwise.feature.energy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wattwise.domain.engine.ChartRange
import com.wattwise.domain.engine.EnergyEngine
import com.wattwise.domain.engine.EnergySnapshot
import com.wattwise.domain.engine.Heatmap
import com.wattwise.domain.engine.PeriodBucket
import com.wattwise.domain.engine.PeriodComparison
import com.wattwise.domain.engine.RangeSummary
import com.wattwise.domain.model.Reading
import com.wattwise.domain.model.UserSettings
import com.wattwise.domain.repository.ApplianceRepository
import com.wattwise.domain.repository.PurchaseRepository
import com.wattwise.domain.repository.ReadingRepository
import com.wattwise.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

// Everything the Energy Intelligence screen can show.
data class InsightsData(
    val settings: UserSettings,
    val range: ChartRange,
    val now: Instant,
    // ---- driven by the time filter ----
    val usage: List<PeriodBucket>,
    val spend: List<PeriodBucket>,
    val summary: RangeSummary?,
    val usageComparison: PeriodComparison?,
    val spendComparison: PeriodComparison?,
    // ---- fixed windows (Step 6B) ----
    val snapshot: EnergySnapshot,       // forecast + appliance ranking
    val readings: List<Reading>,        // the forecast chart's measured history
    val heatmap: Heatmap,               // the 13-week calendar
)

sealed interface InsightsUiState {
    data object Loading : InsightsUiState
    data class Ready(val data: InsightsData) : InsightsUiState
    data class Error(val message: String) : InsightsUiState
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val readingRepository: ReadingRepository,
    private val purchaseRepository: PurchaseRepository,
    private val applianceRepository: ApplianceRepository,   // used from Step 6B (appliance ranking)
    private val engine: EnergyEngine,
    private val clock: Clock,
) : ViewModel() {

    private val _range = MutableStateFlow(ChartRange.THIRTY_DAYS)
    val range: StateFlow<ChartRange> = _range.asStateFlow()
    private val retryTrigger = MutableStateFlow(0)

    fun setRange(range: ChartRange) { _range.value = range }
    fun retry() = retryTrigger.update { it + 1 }

    // Charts change slowly (daily buckets), so refresh every 15 minutes, not every minute.
    private fun ticker(): Flow<Instant> = flow {
        while (true) {
            emit(clock.instant())
            delay(15 * 60_000L)
        }
    }

    private fun buildState(): Flow<InsightsUiState> {
        // Bundle the three data streams so the final combine stays within 4 flows.
        val dataFlow = combine(
            readingRepository.observeReadings(),
            purchaseRepository.observePurchases(),
            applianceRepository.observeAppliances(),
        ) { readings, purchases, appliances -> Triple(readings, purchases, appliances) }

        return combine(settingsRepository.settings, dataFlow, ticker(), _range) { settings, (readings, purchases, appliances), now, range ->
            val intervals = engine.buildIntervals(readings, purchases)
            val daily = engine.dailyUsage(intervals)
            val today = now.atZone(DisplayZone).toLocalDate()

            val usage = engine.usageSeries(daily, today, range)
            val plate: InsightsUiState = InsightsUiState.Ready(
                InsightsData(
                    settings = settings,
                    range = range,
                    now = now,
                    usage = usage,
                    spend = engine.spendSeries(purchases, now, range),
                    summary = engine.summarise(usage),
                    usageComparison = engine.usageComparison(daily, today, range),
                    spendComparison = engine.spendComparison(purchases, now, range),
                    snapshot = engine.snapshot(readings, purchases, appliances, settings.costPerKwh, now),
                    readings = readings,
                    heatmap = engine.heatmap(daily, today),
                )
            )
            plate
        }
            .flowOn(Dispatchers.Default)
            .catch { emit(InsightsUiState.Error("We couldn't load your data.")) }
    }

    val uiState: StateFlow<InsightsUiState> = retryTrigger
        .flatMapLatest { buildState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState.Loading)
}