package com.wattwise.domain.repository

import com.wattwise.domain.model.AlertRecord
import com.wattwise.domain.model.Appliance
import com.wattwise.domain.model.Purchase
import com.wattwise.domain.model.Reading
import com.wattwise.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

// A Flow is like a live news feed: the screen subscribes once, and
// every time the data changes, it automatically gets the update.
// This is how we get a "single source of truth": the database
// changes, and every screen refreshes itself.

interface ReadingRepository {
    fun observeReadings(): Flow<List<Reading>>     // Newest first
    fun observeLatest(): Flow<Reading?>            // null = no readings yet
    suspend fun add(reading: Reading)
    suspend fun delete(id: Long)
}

interface PurchaseRepository {
    fun observePurchases(): Flow<List<Purchase>>   // Newest first
    suspend fun add(purchase: Purchase)
    suspend fun delete(id: Long)
}

interface ApplianceRepository {
    fun observeAppliances(): Flow<List<Appliance>>
    suspend fun save(appliance: Appliance)         // Insert or update
    suspend fun delete(id: Long)
}

interface SettingsRepository {
    val settings: Flow<UserSettings>
    // "Give me the current settings, tell me what to change, I'll save it."
    suspend fun update(transform: (UserSettings) -> UserSettings)
}

interface AlertLogRepository {
    fun observeAlerts(): Flow<List<AlertRecord>>        // newest first, hiding archived ones
    suspend fun sentKeys(): Set<String>                 // EVERY key ever recorded (even archived), for de-duplication
    suspend fun add(record: AlertRecord): Long?         // the new id, or null if this key was already recorded
    suspend fun markAllRead()
    suspend fun archive(id: Long)                       // hide from the list but KEEP the key, so it can't fire again
    suspend fun archiveAll()
}