package com.wattwise.feature.energy

import java.time.ZoneId
import java.util.Locale

internal val DisplayZone: ZoneId = ZoneId.of("Africa/Johannesburg")

internal fun formatKwh(value: Double): String = String.format(Locale.getDefault(), "%.1f kWh", value)
internal fun formatRand(value: Double): String = String.format(Locale.getDefault(), "R%,.0f", value)