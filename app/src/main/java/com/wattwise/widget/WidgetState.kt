package com.wattwise.widget

import com.wattwise.domain.engine.LifespanLevel

// Everything the widget can show, decided ahead of drawing (same idea as DashboardUiState).
sealed interface WidgetState {

    data object NeedsSetup : WidgetState                    // onboarding not finished
    data object Postpaid : WidgetState                      // the countdown is for prepaid meters
    data object Error : WidgetState                         // couldn't read the data

    // We have readings, but not enough for a countdown yet.
    data class NeedsReading(val hint: String, val updated: String) : WidgetState

    data class Ready(
        val bigNumber: String,        // "15", or "99+"
        val caption: String,          // "days left (est.)"
        val level: LifespanLevel,     // drives the colour
        val remaining: String,        // "≈ 42.5 kWh"
        val today: String,            // "≈ 3.1 kWh", or "—"
        val updated: String,          // "Updated 14:05"
        val summary: String,          // one sentence for TalkBack
    ) : WidgetState
}