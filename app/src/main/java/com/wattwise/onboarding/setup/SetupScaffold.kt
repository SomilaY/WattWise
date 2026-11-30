package com.wattwise.onboarding.setup

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.EnergyBackground
import com.wattwise.designsystem.components.PremiumButton
import com.wattwise.designsystem.motion.rememberReduceMotion

// Meter, municipality, provider, configuration, household, appliances.
const val SETUP_TOTAL_STEPS = 6

@Composable
fun SetupScaffold(
    step: Int,                       // 1-based position in the flow
    title: String,
    subtitle: String,
    onBack: (() -> Unit)?,
    primaryLabel: String,
    primaryEnabled: Boolean,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    scrollable: Boolean = true,      // Pass false when the content is its own LazyColumn
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduceMotion = rememberReduceMotion()

    // Start the bar at the PREVIOUS step and slide it to this one.
    val progress = remember { Animatable((step - 1f) / SETUP_TOTAL_STEPS) }
    LaunchedEffect(step) {
        val target = step.toFloat() / SETUP_TOTAL_STEPS
        if (reduceMotion) progress.snapTo(target) else progress.animateTo(target, tween(500))
    }

    EnergyBackground(modifier) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()                 // lifts the button above the keyboard
                .padding(horizontal = 24.dp),
        ) {
            Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {          // IconButton is 48dp: meets the touch-target rule
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
                Spacer(Modifier.weight(1f))
                Text("Step $step of $SETUP_TOTAL_STEPS", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            LinearProgressIndicator(
                progress = { progress.value },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .semantics { contentDescription = "Setup progress, step $step of $SETUP_TOTAL_STEPS" },
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            )

            Spacer(Modifier.height(24.dp))
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() },     // TalkBack users can jump between headings
            )
            Spacer(Modifier.height(8.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))

            // The screen's own content fills the middle and scrolls if it must.
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                content = content,
            )

            Spacer(Modifier.height(12.dp))
            PremiumButton(primaryLabel, onPrimary, Modifier.fillMaxWidth(), enabled = primaryEnabled)

            // Optional quiet text button under the main one, e.g. "Skip this step".
            if (secondaryLabel != null && onSecondary != null) {
                TextButton(
                    onClick = onSecondary,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(secondaryLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}