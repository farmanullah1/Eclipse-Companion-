package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.VolumeHealthSnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen

private data class StudioQuickTab(
    val screen: AppScreen,
    val labelRes: Int,
    val icon: ImageVector
)

private val STUDIO_QUICK_TABS = listOf(
    StudioQuickTab(AppScreen.SOUND_SETTINGS, R.string.studio_tab_sound, Icons.Default.GraphicEq),
    StudioQuickTab(AppScreen.EQUALIZER, R.string.studio_tab_eq, Icons.Default.Equalizer),
    StudioQuickTab(AppScreen.FIT_TEST, R.string.studio_tab_fit, Icons.Default.Verified),
    StudioQuickTab(AppScreen.CHANNEL_LATENCY, R.string.studio_tab_channel, Icons.Default.Speed),
    StudioQuickTab(AppScreen.DIAGNOSTICS, R.string.studio_tab_diag, Icons.Default.Tune)
)

@Composable
fun EclipseStudioQuickSwitchBar(
    currentScreen: AppScreen,
    onSelectStudioTab: (AppScreen) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val ext = LocalEclipseColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = EclipseSpacing.ScreenHorizontal, vertical = 4.dp)
            .testTag("studio_quick_switch_bar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        STUDIO_QUICK_TABS.forEach { tab ->
            val isSelected = tab.screen == currentScreen
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "studio_tab_bg"
            )
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "studio_tab_fg"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "studio_tab_border"
            )

            val label = stringResource(tab.labelRes)
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(EclipseSpacing.ControlRadius))
                    .background(bgColor)
                    .border(ext.cardBorderWidth, borderColor, RoundedCornerShape(EclipseSpacing.ControlRadius))
                    .clickable(role = Role.Tab) {
                        if (!isSelected) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectStudioTab(tab.screen)
                        }
                    }
                    .semantics { selected = isSelected }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("studio_quick_tab_${tab.screen.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun LoudVolumeSafetyBanner(
    snapshot: VolumeHealthSnapshot,
    onCapVolume: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current

    EclipseMinimalCard(
        containerColor = eclipseColors.warningContainer,
        borderColor = eclipseColors.warningBorder,
        modifier = modifier.testTag("loud_volume_safety_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = stringResource(R.string.volume_safety_banner_title),
                    tint = eclipseColors.warningAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.volume_safety_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = eclipseColors.onWarningContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            EclipseStatusPill(
                text = "${snapshot.volumePercent}% • ${snapshot.estimatedDba} dBA",
                accentColor = eclipseColors.warningAccent,
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                borderColor = eclipseColors.warningBorder,
                mono = true
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.volume_safety_banner_body),
            style = MaterialTheme.typography.bodySmall,
            color = eclipseColors.onWarningContainer.copy(alpha = 0.92f)
        )

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { (snapshot.volumePercent / 100f).coerceIn(0f, 1f) },
            color = eclipseColors.warningAccent,
            trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDismiss()
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("loud_volume_dismiss_button")
            ) {
                Text(
                    text = stringResource(R.string.volume_safety_dismiss_cta),
                    style = MaterialTheme.typography.labelMedium,
                    color = eclipseColors.onWarningContainer
                )
            }
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCapVolume()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                border = BorderStroke(eclipseColors.cardBorderWidth, eclipseColors.warningBorder),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("loud_volume_cap_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeDown,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.volume_safety_cap_cta),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                )
            }
        }
    }
}
