package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ListeningMode
import com.example.ui.theme.LocalEclipseColors

@Composable
fun ListeningModeSelector(
    activeMode: ListeningMode?,
    pendingMode: ListeningMode?,
    onSelectMode: (ListeningMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val isAnyPending = pendingMode != null
    val haptic = LocalHapticFeedback.current
    val eclipseColors = LocalEclipseColors.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(32.dp))
            .padding(4.dp)
            .testTag("listening_mode_selector")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModeItem(
                title = "Noise Reduction",
                icon = Icons.Default.GraphicEq,
                isSelected = activeMode == ListeningMode.ANC,
                isPending = pendingMode == ListeningMode.ANC,
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("mode_anc"),
                onClick = {
                    if (!isAnyPending && activeMode != ListeningMode.ANC) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectMode(ListeningMode.ANC)
                    }
                }
            )

            ModeItem(
                title = "Off",
                icon = Icons.Default.PowerSettingsNew,
                isSelected = activeMode == ListeningMode.NORMAL,
                isPending = pendingMode == ListeningMode.NORMAL,
                modifier = Modifier
                    .weight(0.95f)
                    .testTag("mode_off"),
                onClick = {
                    if (!isAnyPending && activeMode != ListeningMode.NORMAL) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectMode(ListeningMode.NORMAL)
                    }
                }
            )

            ModeItem(
                title = "Transparency",
                icon = Icons.Default.SurroundSound,
                isSelected = activeMode == ListeningMode.TRANSPARENCY,
                isPending = pendingMode == ListeningMode.TRANSPARENCY,
                modifier = Modifier
                    .weight(1.25f)
                    .testTag("mode_transparency"),
                onClick = {
                    if (!isAnyPending && activeMode != ListeningMode.TRANSPARENCY) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectMode(ListeningMode.TRANSPARENCY)
                    }
                }
            )
        }
    }
}

@Composable
private fun ModeItem(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    isPending: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "mode_bg"
    )

    val textColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "mode_text"
    )

    val iconColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "mode_icon"
    )

    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0.96f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "mode_scale"
    )

    Box(
        modifier = modifier
            .heightIn(min = 56.dp)
            .scale(scale)
            .clip(RoundedCornerShape(28.dp))
            .background(bgColor)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { selected = isSelected }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isPending) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(3.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
