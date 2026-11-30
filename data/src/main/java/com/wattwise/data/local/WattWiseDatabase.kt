package com.wattwise.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ReadingEntity::class, PurchaseEntity::class, ApplianceEntity::class, AlertLogEntity::class],
    version = 2,                  // was 1. The new alert_log table needs a migration (see Migrations.kt)
    exportSchema = true,
)
abstract class WattWiseDatabase : RoomDatabase() {
    abstract fun readingDao(): ReadingDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun applianceDao(): ApplianceDao
    abstract fun alertLogDao(): AlertLogDao
}