package com.wattwise.domain.model

import java.time.Instant

// Declared in order of importance: when several alerts are due at once, earlier ones go first.
enum class AlertType {
    LOW_ELECTRICITY,
    PREDICTED_DEPLETION,
    UPCOMING_PURCHASE,
    CONSUMPTION_SPIKE,
    MISSING_READING,
}

// "This alert is due." The key makes it unique: same key = same alert, never sent twice.
data class AlertCandidate(
    val type: AlertType,
    val key: String,
    val title: String,
    val message: String,
)

// An alert that was actually sent (and is kept for the Notification Centre).
data class AlertRecord(
    val id: Long = 0,
    val key: String,
    val type: AlertType,
    val title: String,
    val message: String,
    val createdAt: Instant,
    val isRead: Boolean = false,
)