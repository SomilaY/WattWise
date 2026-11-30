package com.wattwise.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

// An "Entity" is one table in the database, and each property is a column.
// We store times as plain Long numbers (milliseconds since 1970).
// It's the simplest format and avoids custom converters.
// We store the DataKind enum as text (e.g. "MEASURED").

@Entity(tableName = "readings")
data class ReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val unitsRemaining: Double,
    val kind: String,
)

@Entity(tableName = "purchases")
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMillis: Long,
    val amountRand: Double,
    val unitsBought: Double,
    val kind: String,
)

@Entity(tableName = "appliances")
data class ApplianceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val watts: Int,
    val hoursPerDay: Double,
    val quantity: Int,
)

// The alert log. dedupeKey is UNIQUE, so the same alert can never be recorded twice.
@Entity(tableName = "alert_log", indices = [Index(value = ["dedupeKey"], unique = true)])
data class AlertLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dedupeKey: String,
    val type: String,
    val title: String,
    val message: String,
    val createdAtMillis: Long,
    val isRead: Boolean,
    val isArchived: Boolean,       // hidden from the list, but the key stays so it can't fire again
)