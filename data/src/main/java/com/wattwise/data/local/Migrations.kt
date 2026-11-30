package com.wattwise.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// Version 1 -> 2: add the alert log. Nothing existing is touched.
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `alert_log` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`dedupeKey` TEXT NOT NULL, " +
                    "`type` TEXT NOT NULL, " +
                    "`title` TEXT NOT NULL, " +
                    "`message` TEXT NOT NULL, " +
                    "`createdAtMillis` INTEGER NOT NULL, " +
                    "`isRead` INTEGER NOT NULL, " +
                    "`isArchived` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_alert_log_dedupeKey` ON `alert_log` (`dedupeKey`)")
    }
}