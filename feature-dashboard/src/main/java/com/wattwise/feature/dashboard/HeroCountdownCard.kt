package com.wattwise.feature.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.DataBadge
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.InfoNote
import com.wattwise.designsystem.motion.animateCountAsState
import com.wattwise.designsystem.motion.rememberReduceMotion
import com.wattwise.designsystem.theme.WattWiseTheme
import com.wattwise.domain.engine.ConfidenceLevel
import com.wattwise.domain.engine.Forecast
import com.wattwise.domain.engine.Methodology
import com.wattwise.domain.engine.RateBasis
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ---- Tuning knobs. Change these to change the traffic-light behaviour. ----
private const val HEALTHY_DAYS = 7.0      // 7 or more days left = healthy (green)
private const val CAUTION_DAYS = 3.0      // 3 to 7 = getting low (amber); under 3 = very low (red)
private const val RING_FULL_DAYS = 30.0   // a completely full ring means 30+ days

private enum class LifespanStatus(val label: String) {
    HEALTHY("Healthy"), CAUTION("Getting low"), CRITICAL("Very low")
}

@Composable
fun HeroCountdownCard(
    forecast: Forecast.Available,
    now: Instant,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val extras = WattWiseTheme.extras
    val accent = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val days = forecast.daysRemaining

    // ---------- 1. Work out status colour ----------
    val status = when {
        days >= HEALTHY_DAYS -> LifespanStatus.HEALTHY
        days >= CAUTION_DAYS -> LifespanStatus.CAUTION
        else -> LifespanStatus.CRITICAL
    }
    val statusColor = when (status) {
        LifespanStatus.HEALTHY -> extras.healthy
        LifespanStatus.CAUTION -> extras.caution
        LifespanStatus.CRITICAL -> extras.critical
    }

    // ---------- 2. Work out what the big number says ----------
    // Under a day left? Switch to hours, which is more useful than "0 days".
    val showHours = days < 1.0
    val displayValue = if (showHours) days * 24.0 else days
    val shown = displayValue.roundToInt()
    val count by animateCountAsState(displayValue.toFloat().coerceAtMost(100f))
    val countText = if (displayValue >= 99.5) "99+" else count.roundToInt().toString()
    val unitLabel = when {
        showHours -> if (shown == 1) "hour remaining" else "hours remaining"
        shown == 1 -> "day remaining"
        else -> "days remaining"
    }

    // ---------- 3. Run-out date and range ----------
    val depletion = forecast.depletionAt.atZone(DisplayZone)
    val isToday = depletion.toLocalDate() == now.atZone(DisplayZone).toLocalDate()
    val runOutText = if (isToday) "today, ${depletion.format(DateTimeFormatter.ofPattern("HH:mm"))}"
    else depletion.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))

    val low = forecast.daysRemainingRange.start.roundToInt()
    val high = forecast.daysRemainingRange.endInclusive.roundToInt()
    val rangeText = if (!showHours && low != high) "Likely range: $low to $high days" else null

    val confidenceLabel = when (forecast.confidence.level) {
        ConfidenceLevel.LOW -> "Low"
        ConfidenceLevel.MEDIUM -> "Medium"
        ConfidenceLevel.HIGH -> "High"
    }

    // TalkBack reads this one sentence instead of hunting through the drawing.
    val summary = "Electricity lifespan: about $shown $unitLabel. Estimated run-out $runOutText. " +
            "Status ${status.label}. Confidence $confidenceLabel."

    // ---------- 4. Animation state ----------
    // The ring MORPHS: when the forecast changes, it glides to the new length.
    val ringTarget = (days / RING_FULL_DAYS).coerceIn(0.0, 1.0).toFloat()
    val progress = remember { Animatable(0f) }
    LaunchedEffect(ringTarget, reduceMotion) {
        if (reduceMotion) progress.snapTo(ringTarget)
        else progress.animateTo(ringTarget, tween(1200, easing = FastOutSlowInEasing))
    }

    // One looping 0-to-1 value drives both the breathing glow and the particles.
    val transition = rememberInfiniteTransition(label = "heroPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )

    var detailsOpen by rememberSaveable { mutableStateOf(false) }

    GlassCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(24.dp)) {

        // ---------- Header ----------
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Electricity lifespan",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            // Predictions are NEVER presented as facts, so the card always says so.
            DataBadge(
                text = if (forecast.rateBasis == RateBasis.APPLIANCE_ESTIMATE) "Appliance estimate" else "Estimated",
                color = accent,
                filled = false,
            )
        }
        Spacer(Modifier.height(16.dp))

        // ---------- The ring ----------
        Box(
            modifier = Modifier
                .size(220.dp)
                .align(Alignment.CenterHorizontally)
                .clearAndSetSemantics { contentDescription = summary },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val strokeWidth = 16.dp.toPx()
                val inset = strokeWidth / 2f + 8.dp.toPx()      // leave room for the glow
                val topLeft = Offset(inset, inset)
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val sweep = 360f * progress.value

                // 1) The empty track
                drawArc(
                    color = trackColor, startAngle = -90f, sweepAngle = 360f, useCenter = false,
                    topLeft = topLeft, size = arcSize,
                    style = Stroke(strokeWidth, cap = StrokeCap.Round),
                )

                if (sweep > 0.5f) {
                    // 2) The breathing glow, a wider and softer copy of the arc
                    val glowAlpha = if (reduceMotion) 0.22f else 0.18f + 0.12f * sin(2f * PI.toFloat() * pulse)
                    drawArc(
                        color = statusColor.copy(alpha = glowAlpha), startAngle = -90f, sweepAngle = sweep,
                        useCenter = false, topLeft = topLeft, size = arcSize,
                        style = Stroke(strokeWidth + 10.dp.toPx(), cap = StrokeCap.Round),
                    )

                    // 3) The main arc
                    drawArc(
                        brush = Brush.sweepGradient(listOf(statusColor, accent, statusColor), center = center),
                        startAngle = -90f, sweepAngle = sweep, useCenter = false,
                        topLeft = topLeft, size = arcSize,
                        style = Stroke(strokeWidth, cap = StrokeCap.Round),
                    )

                    // 4) Energy particles drifting along the filled part of the ring.
                    //    Each has its own phase, and fades in and out as it travels.
                    if (!reduceMotion) {
                        val radius = arcSize.width / 2f
                        repeat(8) { i ->
                            val phase = (pulse + i / 8f) % 1f
                            val angle = Math.toRadians((-90f + sweep * phase).toDouble())
                            val position = Offset(
                                center.x + (radius * cos(angle)).toFloat(),
                                center.y + (radius * sin(angle)).toFloat(),
                            )
                            drawCircle(
                                color = accent.copy(alpha = sin(PI * phase).toFloat() * 0.9f),
                                radius = 2.5.dp.toPx(),
                                center = position,
                            )
                        }
                    }
                }
            }

            // The big counting number in the middle
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(countText, style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(unitLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(16.dp))
        DataBadge(text = status.label, color = statusColor, modifier = Modifier.align(Alignment.CenterHorizontally))

        // ---------- Run-out date ----------
        Spacer(Modifier.height(16.dp))
        Text(
            "Estimated run-out",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Text(
            runOutText,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        if (rangeText != null) {
            Text(
                rangeText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }

        // ---------- Confidence ----------
        Spacer(Modifier.height(16.dp))
        Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            ConfidenceMeter(forecast.confidence.level, accent)
            Spacer(Modifier.width(10.dp))
            Text("Confidence: $confidenceLabel", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }

        HorizontalDivider(Modifier.padding(vertical = 16.dp), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

        // ---------- Measured vs Estimated, side by side ----------
        ReadingLine(
            label = "Last meter reading · ${formatAgo(forecast.lastReadingAt, now)}",
            value = formatKwh(forecast.lastMeasuredUnits),
        ) { DataBadge("Measured", MaterialTheme.colorScheme.primary, filled = true) }
        ReadingLine(
            label = "Right now",
            value = "≈ ${formatKwh(forecast.estimatedUnitsNow)}",
        ) { DataBadge("Estimated", accent, filled = false) }

        if (forecast.rateBasis == RateBasis.APPLIANCE_ESTIMATE) {
            Spacer(Modifier.height(8.dp))
            InfoNote("This uses your appliance list because there isn't enough meter history yet. Add readings over a few days to make it more accurate.")
        }

        // ---------- Explain the method ----------
        TextButton(onClick = { detailsOpen = !detailsOpen }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(if (detailsOpen) "Hide details" else "Why this estimate?")
        }
        AnimatedVisibility(detailsOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Why this confidence?", style = MaterialTheme.typography.titleMedium)
                forecast.confidence.reasons.forEach {
                    Text("• $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(4.dp))
                Text("How predictions work", style = MaterialTheme.typography.titleMedium)
                Methodology.steps.forEachIndexed { i, step ->
                    Text("${i + 1}. $step", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(Methodology.DISCLAIMER, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// Three signal-strength bars: 1 filled = low, 2 = medium, 3 = high.
@Composable
private fun ConfidenceMeter(level: ConfidenceLevel, color: Color) {
    val filled = when (level) {
        ConfidenceLevel.LOW -> 1
        ConfidenceLevel.MEDIUM -> 2
        ConfidenceLevel.HIGH -> 3
    }
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        repeat(3) { i ->
            Box(
                Modifier
                    .width(6.dp)
                    .height((8 + i * 5).dp)               // bars grow taller left to right
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (i < filled) color else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f))
            )
        }
    }
}

@Composable
private fun ReadingLine(label: String, value: String, badge: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        badge()
    }
}