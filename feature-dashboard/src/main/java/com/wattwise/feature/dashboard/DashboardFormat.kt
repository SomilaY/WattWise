package com.wattwise.feature.dashboard

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

// The app is for South African households, so show dates in SA time.
internal val DisplayZone: ZoneId = ZoneId.of("Africa/Johannesburg")

internal fun formatKwh(value: Double): String = String.format(Locale.getDefault(), "%.1f kWh", value)

// "just now", "12 min ago", "5 h ago", "3 days ago"
internal fun formatAgo(from: Instant, now: Instant): String {
    val minutes = Duration.between(from, now).toMinutes()
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        minutes < 48 * 60 -> "${minutes / 60} h ago"
        else -> "${minutes / (24 * 60)} days ago"
    }
}