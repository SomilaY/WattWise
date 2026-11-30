package com.wattwise.data.local

import com.wattwise.domain.model.AlertRecord
import com.wattwise.domain.model.AlertType
import com.wattwise.domain.model.Appliance
import com.wattwise.domain.model.ApplianceType
import com.wattwise.domain.model.DataKind
import com.wattwise.domain.model.Purchase
import com.wattwise.domain.model.Reading
import java.time.Instant

// ---- Reading ----
fun ReadingEntity.toDomain() = Reading(
    id = id,
    timestamp = Instant.ofEpochMilli(timestampMillis),
    unitsRemaining = unitsRemaining,
    // valueOf turns the saved text back into the enum.
    // We fall back to MEASURED if the text is ever unrecognised.
    kind = runCatching { DataKind.valueOf(kind) }.getOrDefault(DataKind.MEASURED),
)

fun Reading.toEntity() = ReadingEntity(
    id = id,
    timestampMillis = timestamp.toEpochMilli(),
    unitsRemaining = unitsRemaining,
    kind = kind.name,
)

// ---- Purchase ----
fun PurchaseEntity.toDomain() = Purchase(
    id = id,
    timestamp = Instant.ofEpochMilli(timestampMillis),
    amountRand = amountRand,
    unitsBought = unitsBought,
    kind = runCatching { DataKind.valueOf(kind) }.getOrDefault(DataKind.MEASURED),
)

fun Purchase.toEntity() = PurchaseEntity(
    id = id,
    timestampMillis = timestamp.toEpochMilli(),
    amountRand = amountRand,
    unitsBought = unitsBought,
    kind = kind.name,
)

// ---- Appliance ----
fun ApplianceEntity.toDomain() = Appliance(
    id = id,
    name = name,
    type = runCatching { ApplianceType.valueOf(type) }.getOrDefault(ApplianceType.OTHER),
    watts = watts,
    hoursPerDay = hoursPerDay,
    quantity = quantity,
)

fun Appliance.toEntity() = ApplianceEntity(
    id = id,
    name = name,
    type = type.name,
    watts = watts,
    hoursPerDay = hoursPerDay,
    quantity = quantity,
)

// ---- Alert log ----
fun AlertLogEntity.toDomain() = AlertRecord(
    id = id,
    key = dedupeKey,
    type = runCatching { AlertType.valueOf(type) }.getOrDefault(AlertType.LOW_ELECTRICITY),
    title = title,
    message = message,
    createdAt = Instant.ofEpochMilli(createdAtMillis),
    isRead = isRead,
)

fun AlertRecord.toEntity() = AlertLogEntity(
    id = id,
    dedupeKey = key,
    type = type.name,
    title = title,
    message = message,
    createdAtMillis = createdAt.toEpochMilli(),
    isRead = isRead,
    isArchived = false,
)