package com.wattwise.widget

import android.content.Context
import com.wattwise.domain.engine.EnergyEngine
import com.wattwise.domain.engine.EnergySnapshot
import com.wattwise.domain.engine.Forecast
import com.wattwise.domain.engine.Lifespan
import com.wattwise.domain.model.DataKind
import com.wattwise.domain.model.MeterType
import com.wattwise.domain.repository.ApplianceRepository
import com.wattwise.domain.repository.PurchaseRepository
import com.wattwise.domain.repository.ReadingRepository
import com.wattwise.domain.repository.SettingsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// The doorway to Hilt's objects.
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun settingsRepository(): SettingsRepository
    fun readingRepository(): ReadingRepository
    fun purchaseRepository(): PurchaseRepository
    fun applianceRepository(): ApplianceRepository
    fun engine(): EnergyEngine
    fun clock(): Clock
}

object WidgetDataLoader {
    private val zone = ZoneId.of("Africa/Johannesburg")

    suspend fun load(context: Context): WidgetState = try {
        val entry = EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
        val settings = entry.settingsRepository().settings.first()

        when {
            !settings.onboardingComplete -> WidgetState.NeedsSetup
            settings.meterType == MeterType.POSTPAID -> WidgetState.Postpaid
            else -> {
                val now = entry.clock().instant()
                val snapshot = entry.engine().snapshot(
                    readings = entry.readingRepository().observeReadings().first(),
                    purchases = entry.purchaseRepository().observePurchases().first(),
                    appliances = entry.applianceRepository().observeAppliances().first(),
                    configuredCostPerKwh = settings.costPerKwh,
                    now = now,
                )
                toState(snapshot, now)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        WidgetState.Error
    }

    private fun toState(snapshot: EnergySnapshot, now: Instant): WidgetState {
        val updated = "Updated " + now.atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm"))

        val forecast = snapshot.forecast
        if (forecast !is Forecast.Available) {
            return WidgetState.NeedsReading(
                hint = if (snapshot.latestReading == null) "Add a meter reading" else "Add one more reading",
                updated = updated,
            )
        }

        // Under a day left? Show hours, which is more useful than "0 days".
        val days = forecast.daysRemaining
        val showHours = days < 1.0
        val value = if (showHours) days * 24.0 else days
        val rounded = value.roundToInt()
        val bigNumber = if (value >= 99.5) "99+" else rounded.toString()
        val unit = when {
            showHours && rounded == 1 -> "hour"
            showHours -> "hours"
            rounded == 1 -> "day"
            else -> "days"
        }

        val remaining = "≈ " + String.format(Locale.getDefault(), "%.1f kWh", forecast.estimatedUnitsNow)
        val todayUsage = snapshot.todayUsage
        val today = if (todayUsage == null) "—" else {
            (if (todayUsage.kind == DataKind.ESTIMATED) "≈ " else "") + String.format(Locale.getDefault(), "%.1f kWh", todayUsage.kwh)
        }

        return WidgetState.Ready(
            bigNumber = bigNumber,
            caption = "$unit left (est.)",
            level = Lifespan.levelFor(days),
            remaining = remaining,
            today = today,
            updated = updated,
            summary = "WattWise. About $bigNumber $unit of electricity left, estimated. " +
                    "Roughly ${String.format(Locale.getDefault(), "%.1f", forecast.estimatedUnitsNow)} kilowatt hours remaining. " +
                    (if (todayUsage != null) "Used about ${String.format(Locale.getDefault(), "%.1f", todayUsage.kwh)} kilowatt hours today. " else "") +
                    "$updated. Tap to open the app.",
        )
    }
}