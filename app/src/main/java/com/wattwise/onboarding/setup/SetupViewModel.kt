package com.wattwise.onboarding.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wattwise.domain.model.Appliance
import com.wattwise.domain.model.ApplianceType
import com.wattwise.domain.model.DataKind
import com.wattwise.domain.model.MeterType
import com.wattwise.domain.model.PropertyType
import com.wattwise.domain.model.Purchase
import com.wattwise.domain.model.Reading
import com.wattwise.domain.repository.ApplianceRepository
import com.wattwise.domain.repository.PurchaseRepository
import com.wattwise.domain.repository.ReadingRepository
import com.wattwise.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject

// ---------------------------------------------------------------
// INPUT HELPERS
// South African phones often use a COMMA as the decimal mark ("2,45").
// We accept both and convert to a normal number when we need one.
// ---------------------------------------------------------------
fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

// Called as the user types. Returns the text if it's still a valid number
// in progress (digits, then optionally one separator and up to 2 decimals),
// or null to reject the keystroke.
fun sanitizeDecimal(input: String, maxDecimals: Int = 2): String? =
    if (Regex("^\\d{0,6}([.,]\\d{0,$maxDecimals})?$").matches(input)) input else null

private fun inRange(value: Double?, min: Double, max: Double) = value != null && value in min..max

// Date picker values are "midnight UTC of the chosen day", so the default
// must use the same convention, using today's date in South Africa.
fun todayUtcMidnightMillis(): Long =
    LocalDate.now(ZoneId.of("Africa/Johannesburg")).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

object SetupOptions {
    const val ESKOM = "Eskom"
    const val RESELLER = "Private reseller / landlord"
    const val OTHER_PROVIDER = "Other"
}

// ---------------------------------------------------------------
// THE DRAFT: every answer so far, held as raw TEXT while typing.
// (Half-typed numbers like "2," must be allowed to exist.)
// Validation lives here so screens just ask "is this OK?".
// ---------------------------------------------------------------
data class SetupDraft(
    val meterType: MeterType? = null,
    val municipality: String = "",
    val provider: String = "",
    val providerOther: String = "",
    val currentUnits: String = "",
    val lastPurchaseAmount: String = "",
    val lastPurchaseUnits: String = "",
    val lastPurchaseDateMillis: Long = todayUtcMidnightMillis(),
    val costPerKwh: String = "",
    val tariffName: String = "",
    // ---- Step 5: household ----
    val propertyType: PropertyType? = null,     // must be chosen
    val bedrooms: Int = 2,                      // saved as UserSettings.householdSize ("home size")
    val occupants: Int = 2,
    // ---- Step 6: appliances (only the ones the user ticked) ----
    val appliances: Map<ApplianceType, ApplianceDraft> = emptyMap(),
) {
    val effectiveProvider: String
        get() = if (provider == SetupOptions.OTHER_PROVIDER) providerOther.trim() else provider

    val isHouseholdValid: Boolean get() = propertyType != null

    val isPrepaid: Boolean get() = meterType != MeterType.POSTPAID

    private val unitsValue get() = parseDecimal(currentUnits)
    private val costValue get() = parseDecimal(costPerKwh)
    private val amountValue get() = parseDecimal(lastPurchaseAmount)
    private val purchaseUnitsValue get() = parseDecimal(lastPurchaseUnits)

    val hasPurchase: Boolean get() = lastPurchaseAmount.isNotBlank() || lastPurchaseUnits.isNotBlank()

    // Error messages only appear once something is typed and wrong.
    val unitsError get() =
        if (currentUnits.isBlank() || inRange(unitsValue, 0.0, 5000.0)) null
        else "Enter the units shown on your meter, between 0 and 5000."
    val costError get() =
        if (costPerKwh.isBlank() || inRange(costValue, 0.5, 50.0)) null
        else "Enter your rate in rand per kWh, for example 2.50."
    val amountError get() =
        if (lastPurchaseAmount.isBlank() || inRange(amountValue, 1.0, 20000.0)) null
        else "Enter the rand amount you paid, for example 200."
    val purchaseUnitsError get() =
        if (lastPurchaseUnits.isBlank() || inRange(purchaseUnitsValue, 1.0, 5000.0)) null
        else "Enter the kWh you received, for example 80."
    val purchasePairError get() =
        if (hasPurchase && (lastPurchaseAmount.isBlank() || lastPurchaseUnits.isBlank()))
            "Enter both the amount and the units, or leave both empty."
        else null

    // What you actually paid per kWh on your last purchase, when both numbers are valid.
    val suggestedCostPerKwh: Double?
        get() {
            val amount = amountValue
            val units = purchaseUnitsValue
            return if (amount != null && units != null && amount > 0 && units > 0 &&
                amountError == null && purchaseUnitsError == null
            ) amount / units else null
        }

    // The Continue button on the configuration screen.
    val isConfigValid: Boolean
        get() {
            val costOk = inRange(costValue, 0.5, 50.0)
            if (!isPrepaid) return costOk
            val purchaseOk = !hasPurchase ||
                    (inRange(amountValue, 1.0, 20000.0) && inRange(purchaseUnitsValue, 1.0, 5000.0))
            return costOk && inRange(unitsValue, 0.0, 5000.0) && purchaseOk
        }

    // Used in 4C when saving. The engine counts a purchase toward a reading
    // only if the purchase is AFTER the previous reading, so a purchase dated
    // later than our first reading would be double-counted. This guarantees
    // it is never later than one minute before the reading.
    fun purchaseInstant(readingAt: Instant): Instant =
        minOf(Instant.ofEpochMilli(lastPurchaseDateMillis), readingAt.minusSeconds(60))
}

// What the user has chosen for one appliance. Starts from typical values.
data class ApplianceDraft(
    val watts: Int,
    val hoursPerDay: Double,
    val quantity: Int = 1,
)

// The journey of the final save action.
sealed interface SaveState {
    data object Idle : SaveState
    data object Saving : SaveState
    data object Done : SaveState
    data class Error(val message: String) : SaveState
}

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val readingRepository: ReadingRepository,
    private val purchaseRepository: PurchaseRepository,
    private val applianceRepository: ApplianceRepository,
) : ViewModel() {

    private val _draft = MutableStateFlow(SetupDraft())
    val draft: StateFlow<SetupDraft> = _draft.asStateFlow()

    // Favourites and recents live in DataStore, so they survive app restarts.
    val favourites: StateFlow<Set<String>> = settingsRepository.settings
        .map { it.favouriteMunicipalities }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val recents: StateFlow<List<String>> = settingsRepository.settings
        .map { it.recentMunicipalities }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Screens call this with "how to change the draft".
    fun update(transform: (SetupDraft) -> SetupDraft) = _draft.update(transform)

    fun selectMunicipality(name: String) {
        // "|" is our storage separator, so a custom name must never contain it.
        val clean = name.trim().replace("|", " ")
        _draft.update { d ->
            // A different municipality means the old provider choice may no longer make sense.
            d.copy(municipality = clean, provider = if (d.municipality == clean) d.provider else "")
        }
    }

    fun toggleFavourite(name: String) {
        viewModelScope.launch {
            settingsRepository.update { s ->
                val favs = if (name in s.favouriteMunicipalities) s.favouriteMunicipalities - name
                else s.favouriteMunicipalities + name
                s.copy(favouriteMunicipalities = favs)
            }
        }
    }

    // Newest first, no duplicates, keep the latest 5.
    fun rememberMunicipality(name: String) {
        viewModelScope.launch {
            settingsRepository.update { s ->
                s.copy(recentMunicipalities = (listOf(name) + s.recentMunicipalities).distinct().take(5))
            }
        }
    }

    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    // Tick or untick an appliance. Ticking starts it with typical values.
    fun toggleAppliance(type: ApplianceType) {
        _draft.update { d ->
            val updated = if (type in d.appliances) d.appliances - type
            else d.appliances + (type to ApplianceDraft(type.typicalWatts, type.typicalHoursPerDay))
            d.copy(appliances = updated)
        }
    }

    fun updateAppliance(type: ApplianceType, value: ApplianceDraft) {
        _draft.update { d -> d.copy(appliances = d.appliances + (type to value)) }
    }

    // Save order: reading, purchase, appliances, settings (onboardingComplete last).
    fun finish(includeAppliances: Boolean) {
        // Ignore double-taps while saving, and repeats after success.
        if (_saveState.value is SaveState.Saving || _saveState.value is SaveState.Done) return
        _saveState.value = SaveState.Saving

        viewModelScope.launch {
            try {
                val d = _draft.value
                val now = Instant.now()

                // Postpaid users have no units remaining, so they get no reading or purchase.
                if (d.isPrepaid) {
                    parseDecimal(d.currentUnits)?.let { units ->
                        readingRepository.add(
                            Reading(timestamp = now, unitsRemaining = units, kind = DataKind.MEASURED)
                        )
                    }
                    val amount = parseDecimal(d.lastPurchaseAmount)
                    val units = parseDecimal(d.lastPurchaseUnits)
                    if (d.hasPurchase && amount != null && units != null) {
                        purchaseRepository.add(
                            Purchase(
                                timestamp = d.purchaseInstant(now),
                                amountRand = amount,
                                unitsBought = units,
                                kind = DataKind.MEASURED,
                            )
                        )
                    }
                }

                if (includeAppliances) {
                    d.appliances.forEach { (type, appliance) ->
                        applianceRepository.save(
                            Appliance(
                                name = type.displayName,
                                type = type,
                                watts = appliance.watts,
                                hoursPerDay = appliance.hoursPerDay,
                                quantity = appliance.quantity,
                            )
                        )
                    }
                }

                // Mark onboarding complete only after all other writes succeeded.
                settingsRepository.update { settings ->
                    settings.copy(
                        onboardingComplete = true,
                        meterType = d.meterType ?: MeterType.PREPAID,
                        municipality = d.municipality,
                        provider = d.effectiveProvider,
                        costPerKwh = parseDecimal(d.costPerKwh) ?: 0.0,
                        tariffName = d.tariffName.trim(),
                        householdSize = d.bedrooms,
                        propertyType = d.propertyType ?: PropertyType.HOUSE,
                        occupants = d.occupants,
                    )
                }
                _saveState.value = SaveState.Done
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _saveState.value = SaveState.Error("We couldn't save your setup. Please try again.")
            }
        }
    }
}