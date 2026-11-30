package com.wattwise.domain.engine

enum class LifespanLevel { HEALTHY, CAUTION, CRITICAL }

// The traffic-light rule for "how many days of electricity are left?".
// Shared by every screen that shows it, so they can never disagree.
object Lifespan {
    const val HEALTHY_DAYS = 7.0     // 7 or more days left = healthy (green)
    const val CAUTION_DAYS = 3.0     // 3 to 7 = getting low (amber); under 3 = very low (red)

    fun levelFor(daysRemaining: Double): LifespanLevel = when {
        daysRemaining >= HEALTHY_DAYS -> LifespanLevel.HEALTHY
        daysRemaining >= CAUTION_DAYS -> LifespanLevel.CAUTION
        else -> LifespanLevel.CRITICAL
    }
}