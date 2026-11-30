package com.wattwise.background

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.wattwise.domain.engine.AlertEvaluator
import com.wattwise.domain.engine.EnergyEngine
import com.wattwise.domain.model.AlertRecord
import com.wattwise.domain.repository.AlertLogRepository
import com.wattwise.domain.repository.ApplianceRepository
import com.wattwise.domain.repository.PurchaseRepository
import com.wattwise.domain.repository.ReadingRepository
import com.wattwise.domain.repository.SettingsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

@HiltWorker
class AlertCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val settingsRepository: SettingsRepository,
    private val readingRepository: ReadingRepository,
    private val purchaseRepository: PurchaseRepository,
    private val applianceRepository: ApplianceRepository,
    private val alertLogRepository: AlertLogRepository,
    private val engine: EnergyEngine,
    private val evaluator: AlertEvaluator,
    private val notifier: AlertNotifier,
    private val clock: Clock,
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val MAX_PER_RUN = 2
        private const val TAG = "WattWiseAlerts"
        private val zone = ZoneId.of("Africa/Johannesburg")
    }

    override suspend fun doWork(): Result = try {
        runCheck()
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Alert check failed", e)
        Result.retry()
    }

    private fun isQuietTime(now: Instant): Boolean {
        val hour = now.atZone(zone).hour
        return hour >= AlertEvaluator.QUIET_START_HOUR || hour < AlertEvaluator.QUIET_END_HOUR
    }

    private suspend fun runCheck() {
        val settings = settingsRepository.settings.first()
        if (!settings.onboardingComplete) return

        val now = clock.instant()
        if (isQuietTime(now)) {
            Log.d(TAG, "Quiet hours: skipping this check")
            return
        }

        val readings = readingRepository.observeReadings().first()
        val purchases = purchaseRepository.observePurchases().first()
        val appliances = applianceRepository.observeAppliances().first()
        val snapshot = engine.snapshot(readings, purchases, appliances, settings.costPerKwh, now)

        val due = evaluator.evaluate(
            forecast = snapshot.forecast,
            anomaly = snapshot.anomaly,
            latestReading = snapshot.latestReading,
            purchases = purchases,
            settings = settings,
            sentKeys = alertLogRepository.sentKeys(),
            now = now,
        ).take(MAX_PER_RUN)

        for (alert in due) {
            val id = alertLogRepository.add(
                AlertRecord(
                    key = alert.key,
                    type = alert.type,
                    title = alert.title,
                    message = alert.message,
                    createdAt = now,
                )
            ) ?: continue
            notifier.show(id.toInt(), alert)
            Log.d(TAG, "Alert sent: ${alert.key}")
        }
    }
}
