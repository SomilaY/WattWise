package com.wattwise.background

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.wattwise.domain.model.AlertType

object NotificationChannels {

    private data class Spec(
        val type: AlertType,
        val id: String,
        val name: String,
        val description: String,
        val importance: Int,
    )

    private val specs = listOf(
        Spec(AlertType.LOW_ELECTRICITY, "low_electricity", "Low electricity",
            "Tells you when your units are getting low.", NotificationManager.IMPORTANCE_DEFAULT),
        Spec(AlertType.PREDICTED_DEPLETION, "predicted_depletion", "Predicted run-out",
            "A heads-up when your units are estimated to run out soon.", NotificationManager.IMPORTANCE_DEFAULT),
        Spec(AlertType.UPCOMING_PURCHASE, "upcoming_purchase", "Top-up reminders",
            "A reminder when it's about time you usually buy electricity.", NotificationManager.IMPORTANCE_LOW),
        Spec(AlertType.CONSUMPTION_SPIKE, "consumption_spike", "Usage spikes",
            "Tells you about days with unusually high usage.", NotificationManager.IMPORTANCE_LOW),
        Spec(AlertType.MISSING_READING, "missing_reading", "Meter reading reminders",
            "A nudge when your last meter reading is getting old.", NotificationManager.IMPORTANCE_LOW),
    )

    fun channelIdFor(type: AlertType): String = specs.first { it.type == type }.id

    fun create(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            specs.map { spec ->
                NotificationChannel(spec.id, spec.name, spec.importance).apply {
                    description = spec.description
                }
            }
        )
    }
}
