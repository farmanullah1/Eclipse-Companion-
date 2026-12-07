package com.example.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.OnboardingChecklistState
import com.example.domain.OnboardingStep
import com.example.domain.VolumeExposureZone
import com.example.domain.VolumeHealthSnapshot
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseStatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors

@Composable
internal fun QuickThemeToggleButton(
    isDark: Boolean,
    onToggle: () -> Unit
) {
    val label = if (isDark) "Switch to Light mode" else "Switch to Dark mode"
    IconButton(
        onClick = onToggle,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .semantics { contentDescription = label }
            .testTag("quick_theme_toggle")
    ) {
        Icon(
            imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun DeviceProfileMemoryBadge(
    modifier: Modifier = Modifier
) {
    EclipseStatusPill(
        text = stringResource(R.string.profile_memory_badge),
        accentColor = MaterialTheme.colorScheme.tertiary,
        icon = Icons.Default.BookmarkAdded,
        modifier = modifier.testTag("home_profile_memory_badge")
    )
}

@Composable
internal fun VolumeHealthSummaryCard(
    snapshot: VolumeHealthSnapshot,
    onOpenHearingHealth: () -> Unit
) {
    val eclipseColors = LocalEclipseColors.current
    val zoneColor = when (snapshot.zone) {
        VolumeExposureZone.QUIET -> MaterialTheme.colorScheme.tertiary
        VolumeExposureZone.SAFE -> MaterialTheme.colorScheme.primary
        VolumeExposureZone.LOUD -> eclipseColors.warningAccent
    }
    EclipseMinimalCard(
        onClick = onOpenHearingHealth,
        modifier = Modifier.testTag("home_volume_health_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = zoneColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.volume_health_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(zoneColor.copy(alpha = 0.16f))
                    .border(eclipseColors.cardBorderWidth, zoneColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${snapshot.estimatedDba} dBA • ${snapshot.zone.label}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = zoneColor
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Media Level: ${snapshot.volumePercent}%",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "WHO Daily Dose: ${snapshot.dailyDosePercent}%",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = { (snapshot.dailyDosePercent / 100f).coerceIn(0f, 1f) },
            color = zoneColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = snapshot.guidance,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.volume_health_open),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
internal fun FitReminderBanner(
    daysSince: Int?,
    onTestFit: () -> Unit,
    onLater: () -> Unit
) {
    val eclipseColors = LocalEclipseColors.current
    EclipseMinimalCard(
        containerColor = eclipseColors.warningContainer,
        borderColor = eclipseColors.warningBorder,
        modifier = Modifier.testTag("fit_reminder_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Verified,
                contentDescription = null,
                tint = eclipseColors.warningAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.fit_reminder_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = eclipseColors.onWarningContainer
                )
                val detail = if (daysSince != null) {
                    "Last seal test was $daysSince days ago. ${stringResource(R.string.fit_reminder_subtitle)}"
                } else {
                    stringResource(R.string.fit_reminder_subtitle)
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = eclipseColors.onWarningContainer.copy(alpha = 0.9f)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
            TextButton(
                onClick = onLater,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "Later",
                    style = MaterialTheme.typography.labelMedium,
                    color = eclipseColors.onWarningContainer
                )
            }
            Button(
                onClick = onTestFit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Test Fit", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
internal fun InteractiveOnboardingChecklistCard(
    state: OnboardingChecklistState,
    isConnected: Boolean,
    onToggleCollapse: () -> Unit,
    onDismiss: () -> Unit,
    onStepAction: (OnboardingStep) -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (state.isCollapsed) 0f else 180f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "checklist_chevron"
    )
    EclipseMinimalCard(
        modifier = modifier.testTag("guided_quick_start_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (state.isAllComplete) stringResource(R.string.checklist_complete_title)
                        else stringResource(R.string.checklist_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    EclipseStatusPill(
                        text = "${state.completedCount}/${state.totalCount}",
                        accentColor = if (state.isAllComplete) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        mono = true
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.checklist_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onToggleCollapse,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("toggle_checklist_collapse_button")
            ) {
                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (state.isCollapsed) "Expand checklist" else "Collapse checklist",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(rotation)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { state.completionFraction.coerceIn(0f, 1f) },
            color = if (state.isAllComplete) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
        )

        AnimatedVisibility(visible = !state.isCollapsed) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OnboardingStep.entries.forEach { step ->
                    val done = state.isStepCompleted(step)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (done) MaterialTheme.colorScheme.surfaceContainerLow
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            )
                            .clickable(role = Role.Button) { onStepAction(step) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("onboarding_${step.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (done) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = step.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (done) "Review" else if (step == OnboardingStep.PAIR_OR_DEMO && !isConnected) "Try Demo" else step.ctaLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dismiss_quick_start_button")
                    ) {
                        Text(
                            text = stringResource(R.string.quickstart_dismiss),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
