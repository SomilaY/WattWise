package com.wattwise.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wattwise.designsystem.theme.WattWiseTheme

@Composable
fun SelectionTile(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = WattWiseTheme.extras
    val accent = MaterialTheme.colorScheme.secondary
    val shape = RoundedCornerShape(20.dp)
    val haptics = LocalHapticFeedback.current
    val borderColor by animateColorAsState(if (selected) accent else extras.glassStroke, label = "tileBorder")

    Column(
        modifier = modifier
            .heightIn(min = 128.dp)
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.12f) else extras.glassFill)
            .border(if (selected) 2.dp else 1.dp, borderColor, shape)
            // Whole tile is one tap target, announced by TalkBack as a radio button.
            .selectable(selected = selected, role = Role.RadioButton, onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            })
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Glowing circular badge behind the icon, brighter when selected.
        Box(
            modifier = Modifier.size(56.dp).background(accent.copy(alpha = if (selected) 0.25f else 0.14f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
    }
}