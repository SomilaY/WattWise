package com.wattwise.feature.energy

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.components.GlassCard
import com.wattwise.designsystem.components.MeasuredBadge
import com.wattwise.domain.engine.Methodology

@Composable
fun ExplainerCard(modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }

    GlassCard(modifier.fillMaxWidth()) {
        Text("How WattWise calculates this", style = MaterialTheme.typography.titleMedium)
        Text(
            "Always check what's measured and what's estimated.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(if (open) "Hide" else "Show the details")
        }

        AnimatedVisibility(open) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // The two kinds of data, defined once, plainly.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { MeasuredBadge(measured = true) }
                Body("Measured data comes straight from meter readings and purchases you entered, and covers a whole day.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { MeasuredBadge(measured = false) }
                Body("Estimated data is calculated by WattWise. For example, when two readings are days apart, we spread the usage across the days in between, and we project forward to predict your run-out date.")

                Text("How predictions work", style = MaterialTheme.typography.titleMedium)
                Methodology.steps.forEachIndexed { i, step -> Body("${i + 1}. $step") }

                Text("How insights work", style = MaterialTheme.typography.titleMedium)
                Methodology.insightRules.forEach { Body("• $it") }

                Body(Methodology.DISCLAIMER)
            }
        }
    }
}

@Composable
private fun Body(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}