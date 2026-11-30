package com.wattwise.domain.model

import java.time.Instant

// ---------------------------------------------------------------
// MEASURED vs ESTIMATED
// The spec says: "Never misrepresent predictions as facts."
// So EVERY piece of data carries a label saying where it came from.
// Think of it as a "Product of / Best guess" sticker on each item.
// ---------------------------------------------------------------
enum class DataKind {
    MEASURED,   // The user typed in a real meter reading or purchase
    ESTIMATED,  // The app calculated it (e.g. from appliance wattage)
    DEMO        // Sample data shown only while demo mode is on
}

enum class MeterType { PREPAID, POSTPAID }

enum class PropertyType { APARTMENT, HOUSE, TOWNHOUSE, RURAL_HOME }

// ---------------------------------------------------------------
// READING: "My meter shows 42.5 kWh left right now."
// For prepaid meters this is the units remaining.
// ---------------------------------------------------------------
data class Reading(
    val id: Long = 0,                 // 0 means "not saved yet"; Room assigns the real id
    val timestamp: Instant,
    val unitsRemaining: Double,       // kWh
    val kind: DataKind = DataKind.MEASURED,
)

// ---------------------------------------------------------------
// PURCHASE: "I bought R200 of electricity and got 80 kWh."
// ---------------------------------------------------------------
data class Purchase(
    val id: Long = 0,
    val timestamp: Instant,
    val amountRand: Double,           // Money paid, in Rand
    val unitsBought: Double,          // kWh received
    val kind: DataKind = DataKind.MEASURED,
) {
    // Derived value: what this purchase actually cost per kWh.
    // Safe-guarded so we never divide by zero.
    val effectiveCostPerKwh: Double
        get() = if (unitsBought > 0) amountRand / unitsBought else 0.0
}

// ---------------------------------------------------------------
// APPLIANCE TYPES from the spec, each with a TYPICAL wattage.
// These are rough starting guesses, so anything computed from them
// is labelled ESTIMATED. The user can always override the wattage.
// ---------------------------------------------------------------
// Typical wattage AND typical daily running time for each appliance.
// These are STARTING GUESSES shown to the user, who can edit both.
// A fridge is special: its compressor cycles on and off, so 8 is the
// equivalent hours at full power, not 24.
enum class ApplianceType(
    val displayName: String,
    val typicalWatts: Int,
    val typicalHoursPerDay: Double,
) {
    FRIDGE("Fridge", 150, 8.0),
    KETTLE("Kettle", 2000, 0.5),
    MICROWAVE("Microwave", 1200, 0.3),
    STOVE("Stove", 2500, 1.5),
    HEATER("Heater", 1500, 3.0),
    AIR_CONDITIONER("Air Conditioner", 1400, 4.0),
    GEYSER("Geyser", 3000, 3.0),
    TV("TV", 100, 4.0),
    WASHING_MACHINE("Washing Machine", 500, 0.5),
    OTHER("Other", 100, 1.0)
}

data class Appliance(
    val id: Long = 0,
    val name: String,
    val type: ApplianceType,
    val watts: Int,                   // Power draw while running
    val hoursPerDay: Double,          // Typical daily running time
    val quantity: Int = 1,
) {
    // Estimated daily energy in kWh: (watts / 1000) * hours * count.
    // Always an ESTIMATE, because hoursPerDay is the user's guess.
    val estimatedDailyKwh: Double
        get() = (watts / 1000.0) * hoursPerDay * quantity
}

// ---------------------------------------------------------------
// USER SETTINGS: the answers from the onboarding questions.
// (Favourites and recent municipalities join in Step 4,
// when we build the search screen that needs them.)
// ---------------------------------------------------------------
data class UserSettings(
    val onboardingComplete: Boolean = false,
    val demoMode: Boolean = false,
    val meterType: MeterType = MeterType.PREPAID,
    val municipality: String = "",
    val provider: String = "",
    val costPerKwh: Double = 0.0,     // Rand per kWh
    val tariffName: String = "",
    val householdSize: Int = 1,
    val propertyType: PropertyType = PropertyType.HOUSE,
    val occupants: Int = 1,
    val favouriteMunicipalities: Set<String> = emptySet(),
    val recentMunicipalities: List<String> = emptyList(),
    val disabledAlertTypes: Set<AlertType> = emptySet(),   // alert types the user has switched off
    val lowDaysThreshold: Int = 3,                         // "low electricity" when fewer than this many days remain
    val missingReadingDays: Int = 3,
    // Has the user said "Not now" to the dashboard's "Get helpful alerts" card?
    val alertsPromptDismissed: Boolean = false,
)
