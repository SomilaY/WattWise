package com.wattwise.feature.energy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wattwise.domain.engine.EnergyEngine
import com.wattwise.domain.model.Purchase
import com.wattwise.domain.model.Reading
import com.wattwise.domain.repository.PurchaseRepository
import com.wattwise.domain.repository.ReadingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HistoryUiState(
    val loaded: Boolean = false,
    val purchases: List<Purchase> = emptyList(),      // newest first
    val readings: List<Reading> = emptyList(),        // newest first
    val flaggedReadingIds: Set<Long> = emptySet(),    // readings that don't add up
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val readingRepository: ReadingRepository,
    private val purchaseRepository: PurchaseRepository,
    private val engine: EnergyEngine,
) : ViewModel() {

    val uiState: StateFlow<HistoryUiState> = combine(
        readingRepository.observeReadings(),
        purchaseRepository.observePurchases(),
    ) { readings, purchases ->
        HistoryUiState(
            loaded = true,
            purchases = purchases,
            readings = readings,
            flaggedReadingIds = engine.inconsistentReadingIds(readings, purchases),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    // One-off messages (errors) for the screen to show in a snackbar.
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // ---- Delete and restore (restoring re-inserts the SAME id, so the item returns to its place) ----
    fun deleteReading(reading: Reading) = launchGuarded("We couldn't delete that reading.") { readingRepository.delete(reading.id) }
    fun restoreReading(reading: Reading) = launchGuarded("We couldn't restore that reading.") { readingRepository.add(reading) }
    fun deletePurchase(purchase: Purchase) = launchGuarded("We couldn't delete that purchase.") { purchaseRepository.delete(purchase.id) }
    fun restorePurchase(purchase: Purchase) = launchGuarded("We couldn't restore that purchase.") { purchaseRepository.add(purchase) }

    // ---- Save (add OR edit: the database replaces a row that has the same id) ----
    suspend fun saveReading(reading: Reading): Boolean = guarded { readingRepository.add(reading) }
    suspend fun savePurchase(purchase: Purchase): Boolean = guarded { purchaseRepository.add(purchase) }

    private fun launchGuarded(errorMessage: String, block: suspend () -> Unit) {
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

    private suspend fun guarded(block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }
}