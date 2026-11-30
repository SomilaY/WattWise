package com.wattwise.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.wattwise.domain.model.AlertType
import com.wattwise.domain.model.MeterType
import com.wattwise.domain.model.PropertyType
import com.wattwise.domain.model.UserSettings
import com.wattwise.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    // Each setting gets a named "sticky note" key.
    private object Keys {
        val onboardingComplete = booleanPreferencesKey("onboarding_complete")
        val demoMode = booleanPreferencesKey("demo_mode")
        val meterType = stringPreferencesKey("meter_type")
        val municipality = stringPreferencesKey("municipality")
        val provider = stringPreferencesKey("provider")
        val costPerKwh = doublePreferencesKey("cost_per_kwh")
        val tariffName = stringPreferencesKey("tariff_name")
        val householdSize = intPreferencesKey("household_size")
        val propertyType = stringPreferencesKey("property_type")
        val occupants = intPreferencesKey("occupants")

        val favouriteMunicipalities = stringSetPreferencesKey("favourite_municipalities")
        val recentMunicipalities = stringPreferencesKey("recent_municipalities")
        val disabledAlertTypes = stringSetPreferencesKey("disabled_alert_types")
        val lowDaysThreshold = intPreferencesKey("low_days_threshold")
        val missingReadingDays = intPreferencesKey("missing_reading_days")
        val alertsPromptDismissed = booleanPreferencesKey("alerts_prompt_dismissed")
    }

    // Read all the sticky notes and assemble a UserSettings.
    // Any missing note falls back to the default value.
    override val settings: Flow<UserSettings> = dataStore.data.map { it.toSettings() }

    override suspend fun update(transform: (UserSettings) -> UserSettings) {
        // 1. Read what we have now. 2. Apply the caller's change.
        // 3. Write every field back in a single atomic edit.
        val updated = transform(settings.first())
        dataStore.edit { prefs ->
            prefs[Keys.onboardingComplete] = updated.onboardingComplete
            prefs[Keys.demoMode] = updated.demoMode
            prefs[Keys.meterType] = updated.meterType.name
            prefs[Keys.municipality] = updated.municipality
            prefs[Keys.provider] = updated.provider
            prefs[Keys.costPerKwh] = updated.costPerKwh
            prefs[Keys.tariffName] = updated.tariffName
            prefs[Keys.householdSize] = updated.householdSize
            prefs[Keys.propertyType] = updated.propertyType.name
            prefs[Keys.occupants] = updated.occupants
            prefs[Keys.favouriteMunicipalities] = updated.favouriteMunicipalities
            // Names are sanitized to exclude "|" before they are added.
            prefs[Keys.recentMunicipalities] = updated.recentMunicipalities.joinToString("|")
            prefs[Keys.disabledAlertTypes] = updated.disabledAlertTypes.map { it.name }.toSet()
            prefs[Keys.lowDaysThreshold] = updated.lowDaysThreshold
            prefs[Keys.missingReadingDays] = updated.missingReadingDays
            prefs[Keys.alertsPromptDismissed] = updated.alertsPromptDismissed
        }

    }

    private fun Preferences.toSettings(): UserSettings {
        val defaults = UserSettings()
        return UserSettings(
            onboardingComplete = this[Keys.onboardingComplete] ?: defaults.onboardingComplete,
            demoMode = this[Keys.demoMode] ?: defaults.demoMode,
            meterType = this[Keys.meterType]
                ?.let { runCatching { MeterType.valueOf(it) }.getOrNull() } ?: defaults.meterType,
            municipality = this[Keys.municipality] ?: defaults.municipality,
            provider = this[Keys.provider] ?: defaults.provider,
            costPerKwh = this[Keys.costPerKwh] ?: defaults.costPerKwh,
            tariffName = this[Keys.tariffName] ?: defaults.tariffName,
            householdSize = this[Keys.householdSize] ?: defaults.householdSize,
            propertyType = this[Keys.propertyType]
                ?.let { runCatching { PropertyType.valueOf(it) }.getOrNull() } ?: defaults.propertyType,
            occupants = this[Keys.occupants] ?: defaults.occupants,
            favouriteMunicipalities = this[Keys.favouriteMunicipalities]
                ?: defaults.favouriteMunicipalities,
            recentMunicipalities = this[Keys.recentMunicipalities]
                ?.split("|")
                ?.filter { it.isNotBlank() }
                ?: defaults.recentMunicipalities,
            disabledAlertTypes = this[Keys.disabledAlertTypes]
                ?.mapNotNull { name -> runCatching { AlertType.valueOf(name) }.getOrNull() }
                ?.toSet() ?: defaults.disabledAlertTypes,
            lowDaysThreshold = this[Keys.lowDaysThreshold] ?: defaults.lowDaysThreshold,
            missingReadingDays = this[Keys.missingReadingDays] ?: defaults.missingReadingDays,
            alertsPromptDismissed = this[Keys.alertsPromptDismissed] ?: defaults.alertsPromptDismissed,
        )
    }
}