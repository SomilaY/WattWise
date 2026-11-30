package com.wattwise.data.repository

import com.wattwise.data.local.AlertLogDao
import com.wattwise.data.local.ApplianceDao
import com.wattwise.data.local.PurchaseDao
import com.wattwise.data.local.ReadingDao
import com.wattwise.data.local.toDomain
import com.wattwise.data.local.toEntity
import com.wattwise.domain.model.AlertRecord
import com.wattwise.domain.model.Appliance
import com.wattwise.domain.model.Purchase
import com.wattwise.domain.model.Reading
import com.wattwise.domain.repository.AlertLogRepository
import com.wattwise.domain.repository.ApplianceRepository
import com.wattwise.domain.repository.PurchaseRepository
import com.wattwise.domain.repository.ReadingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

// Each "waiter" walks to the kitchen (DAO), fetches entities,
// and translates them into domain models before handing them over.

@Singleton
class ReadingRepositoryImpl @Inject constructor(
    private val dao: ReadingDao,
) : ReadingRepository {
    override fun observeReadings(): Flow<List<Reading>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeLatest(): Flow<Reading?> =
        dao.observeLatest().map { it?.toDomain() }

    override suspend fun add(reading: Reading) = dao.insert(reading.toEntity())
    override suspend fun delete(id: Long) = dao.delete(id)
}

@Singleton
class PurchaseRepositoryImpl @Inject constructor(
    private val dao: PurchaseDao,
) : PurchaseRepository {
    override fun observePurchases(): Flow<List<Purchase>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun add(purchase: Purchase) = dao.insert(purchase.toEntity())
    override suspend fun delete(id: Long) = dao.delete(id)
}

@Singleton
class ApplianceRepositoryImpl @Inject constructor(
    private val dao: ApplianceDao,
) : ApplianceRepository {
    override fun observeAppliances(): Flow<List<Appliance>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun save(appliance: Appliance) = dao.upsert(appliance.toEntity())
    override suspend fun delete(id: Long) = dao.delete(id)
}

@Singleton
class AlertLogRepositoryImpl @Inject constructor(
    private val dao: AlertLogDao,
) : AlertLogRepository {
    override fun observeAlerts(): Flow<List<AlertRecord>> =
        dao.observeVisible().map { list -> list.map { it.toDomain() } }

    override suspend fun sentKeys(): Set<String> = dao.allKeys().toSet()

    // insert() returns -1 when the key already exists (the "IGNORE" above), which we report as null.
    override suspend fun add(record: AlertRecord): Long? {
        val id = dao.insert(record.toEntity())
        return if (id == -1L) null else id
    }

    override suspend fun markAllRead() = dao.markAllRead()
    override suspend fun archive(id: Long) = dao.archive(id)
    override suspend fun archiveAll() = dao.archiveAll()
}