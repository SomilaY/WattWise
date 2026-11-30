package com.wattwise.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.theme.WattWiseTheme

@Composable
fun SelectionCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,    // e.g. an icon
    trailing: (@Composable () -> Unit)? = null,   // e.g. a favourite star
    role: Role = Role.RadioButton,
) {
    val extras = WattWiseTheme.extras
    val accent = MaterialTheme.colorScheme.secondary
    val shape = RoundedCornerShape(20.dp)
    val haptics = LocalHapticFeedback.current

    // The border color glides between "idle" and "selected" instead of snapping.
    val borderColor by animateColorAsState(if (selected) accent else extras.glassStroke, label = "selectionBorder")

    Row(
        modifier = modifier
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.12f) else extras.glassFill)
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            .heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Only THIS part is selectable. Role.RadioButton makes TalkBack say
        // "Prepaid, radio button, selected". Exactly what a screen-reader user expects.
        Row(
            modifier = Modifier
                .weight(1f)
                .selectable(selected = selected, role = role, onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)   // light tick
                    onClick()
                })
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            leading?.invoke()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = accent)
        }
        trailing?.invoke()
    }
}