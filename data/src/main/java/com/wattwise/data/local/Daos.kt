package com.wattwise.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingDao {
    // Returning Flow means Room re-sends the list whenever the table changes.
    @Query("SELECT * FROM readings ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<ReadingEntity>>

    @Query("SELECT * FROM readings ORDER BY timestampMillis DESC LIMIT 1")
    fun observeLatest(): Flow<ReadingEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ReadingEntity)

    @Query("DELETE FROM readings WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface PurchaseDao {
    @Query("SELECT * FROM purchases ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<PurchaseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PurchaseEntity)

    @Query("DELETE FROM purchases WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ApplianceDao {
    @Query("SELECT * FROM appliances ORDER BY name ASC")
    fun observeAll(): Flow<List<ApplianceEntity>>

    // REPLACE means: if the id already exists, update it. Otherwise insert.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ApplianceEntity)

    @Query("DELETE FROM appliances WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface AlertLogDao {
    @Query("SELECT * FROM alert_log WHERE isArchived = 0 ORDER BY createdAtMillis DESC")
    fun observeVisible(): Flow<List<AlertLogEntity>>

    // Every key ever recorded, archived or not.
    @Query("SELECT dedupeKey FROM alert_log")
    suspend fun allKeys(): List<String>

    // IGNORE: if the key already exists the insert is skipped and returns -1.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: AlertLogEntity): Long

    @Query("UPDATE alert_log SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllRead()

    @Query("UPDATE alert_log SET isArchived = 1 WHERE id = :id")
    suspend fun archive(id: Long)

    @Query("UPDATE alert_log SET isArchived = 1")
    suspend fun archiveAll()
}