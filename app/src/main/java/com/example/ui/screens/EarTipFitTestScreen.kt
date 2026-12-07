package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.ToolMode
import com.example.domain.ConnectionPhase
import com.example.domain.ErrorScope
import com.example.domain.ListeningMode
import com.example.ui.components.EclipseArtwork
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseSectionLabel
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseStudioQuickSwitchBar
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel

@Composable
fun EarTipFitTestScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val soundMode by viewModel.soundToolsEngine.currentMode.collectAsState()
    val fitProgress by viewModel.fitTestProgress.collectAsState()
    val earbudFinish by viewModel.earbudFinish.collectAsState()
    val onboardingState by viewModel.onboardingState.collectAsState()
    val activeError by viewModel.activeError.collectAsState()
    val connectionState by viewModel.bluetoothRepository.connectionState.collectAsState()
    val listeningMode by viewModel.bluetoothRepository.currentListeningMode.collectAsState()
    val isModePending by viewModel.isModePending.collectAsState()
    val isTesting = soundMode == ToolMode.FIT_TEST
    val fitResult by viewModel.fitTestResult.collectAsState()
    val haptic = LocalHapticFeedback.current

    EclipseScreenScaffold(
        title = stringResource(R.string.title_fit_test),
        onBack = {
            viewModel.stopSoundTool(silent = true)
            viewModel.navigateBack()
        },
        subHeaderContent = {
            EclipseStudioQuickSwitchBar(
                currentScreen = AppScreen.FIT_TEST,
                onSelectStudioTab = {
                    viewModel.stopSoundTool(silent = true)
                    viewModel.navigateStudioTab(it)
                }
            )
        },
        inlineError = activeError?.takeIf { it.scope == ErrorScope.AUDIO_TOOLS },
        onErrorRecovery = { err -> viewModel.performErrorRecovery(err) },
        onErrorDismiss = { viewModel.clearError(ErrorScope.AUDIO_TOOLS) },
        modifier = modifier.testTag("ear_tip_fit_test_screen")
    ) {
        val heroPane: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                EclipseArtwork(height = 156.dp, finish = earbudFinish)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Check Your Acoustic Seal",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "A snug ear tip seal prevents bass leakage and maximizes Active Noise Cancellation effectiveness. Insert both earbuds before testing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }

        val testAndResultsPane: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
            ) {
                if (isTesting) {
                    EclipseMinimalCard(borderColor = MaterialTheme.colorScheme.primary) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Analyzing Acoustic Reflection...",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Playing frequency calibration sweep (${(fitProgress * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            LinearProgressIndicator(
                                progress = { fitProgress.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                } else {
                    val currentResult = fitResult
                    if (currentResult != null) {
                        EclipseMinimalCard {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                EclipseSectionLabel(text = "SEAL TEST RESULTS")
                                EarbudSealResultRow(
                                    earbudLabel = "Left Earbud",
                                    hasGoodSeal = currentResult.first
                                )
                                EarbudSealResultRow(
                                    earbudLabel = "Right Earbud",
                                    hasGoodSeal = currentResult.second
                                )
                                Text(
                                    text = "Did bass resonance sound deep & sealed in both ears?",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                EclipseFilterBar(scrollable = true) {
                                    EclipseFilterChip(
                                        label = "Both Sealed",
                                        selected = currentResult.first && currentResult.second,
                                        onClick = { viewModel.reportFitTestObservation(leftSealed = true, rightSealed = true) },
                                        showCheckWhenSelected = true,
                                        testTag = "fit_observe_both_sealed"
                                    )
                                    EclipseFilterChip(
                                        label = "Left Leaky",
                                        selected = !currentResult.first && currentResult.second,
                                        onClick = { viewModel.reportFitTestObservation(leftSealed = false, rightSealed = true) },
                                        showCheckWhenSelected = true,
                                        testTag = "fit_observe_left_leaky"
                                    )
                                    EclipseFilterChip(
                                        label = "Right Leaky",
                                        selected = currentResult.first && !currentResult.second,
                                        onClick = { viewModel.reportFitTestObservation(leftSealed = true, rightSealed = false) },
                                        showCheckWhenSelected = true,
                                        testTag = "fit_observe_right_leaky"
                                    )
                                    EclipseFilterChip(
                                        label = "Both Loose",
                                        selected = !currentResult.first && !currentResult.second,
                                        onClick = { viewModel.reportFitTestObservation(leftSealed = false, rightSealed = false) },
                                        showCheckWhenSelected = true,
                                        testTag = "fit_observe_both_loose"
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.startFitTest()
                    },
                    enabled = !isTesting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("start_fit_test_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (fitResult != null) "Retest Seal" else "Begin Seal Test",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (connectionState.phase == ConnectionPhase.READY) {
                    EclipseMinimalCard(modifier = Modifier.testTag("fit_anc_comparison_card")) {
                        EclipseSectionLabel(text = "PASSIVE ISOLATION COMPARE")
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Switch between Active Noise Cancellation and Off while seated in your ears to hear whether ear tips block ambient rumble passively.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        EclipseFilterBar(scrollable = false) {
                            EclipseFilterChip(
                                label = "ANC On",
                                selected = listeningMode == ListeningMode.ANC,
                                onClick = {
                                    if (!isModePending) {
                                        viewModel.selectListeningMode(ListeningMode.ANC)
                                    }
                                },
                                showCheckWhenSelected = true,
                                testTag = "fit_compare_anc"
                            )
                            EclipseFilterChip(
                                label = "Off (Passive Seal)",
                                selected = listeningMode == ListeningMode.NORMAL,
                                onClick = {
                                    if (!isModePending) {
                                        viewModel.selectListeningMode(ListeningMode.NORMAL)
                                    }
                                },
                                showCheckWhenSelected = true,
                                testTag = "fit_compare_off"
                            )
                        }
                    }
                }

                EclipseMinimalCard(modifier = Modifier.testTag("fit_reminder_schedule_card")) {
                    EclipseSectionLabel(text = stringResource(R.string.settings_fit_reminder_title).uppercase())
                    Spacer(modifier = Modifier.height(4.dp))
                    val currentTimeMs = remember(onboardingState.lastFitTestEpochMs) { System.currentTimeMillis() }
                    val daysAgo = onboardingState.daysSinceLastFitTest(currentTimeMs)
                    val historyText = when (daysAgo) {
                        null -> "No acoustic seal check recorded yet on this device."
                        0 -> "Last checked today • Reminder cadence: ${if (onboardingState.fitReminderIntervalDays == 0) "Off" else "every ${onboardingState.fitReminderIntervalDays}d"}"
                        1 -> "Last checked 1 day ago • Reminder cadence: ${if (onboardingState.fitReminderIntervalDays == 0) "Off" else "every ${onboardingState.fitReminderIntervalDays}d"}"
                        else -> "Last checked $daysAgo days ago • Reminder cadence: ${if (onboardingState.fitReminderIntervalDays == 0) "Off" else "every ${onboardingState.fitReminderIntervalDays}d"}"
                    }
                    Text(
                        text = historyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    EclipseFilterBar(scrollable = false) {
                        listOf(0 to "Off", 14 to "14 Days", 30 to "30 Days").forEach { (days, label) ->
                            EclipseFilterChip(
                                label = label,
                                selected = onboardingState.fitReminderIntervalDays == days,
                                onClick = { viewModel.setFitReminderIntervalDays(days) },
                                showCheckWhenSelected = true,
                                testTag = "fit_screen_reminder_$days"
                            )
                        }
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 600.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(1f)) { heroPane() }
                    Box(modifier = Modifier.weight(1f)) { testAndResultsPane() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)) {
                    heroPane()
                    testAndResultsPane()
                }
            }
        }
    }
}

@Composable
private fun EarbudSealResultRow(
    earbudLabel: String,
    hasGoodSeal: Boolean
) {
    val statusColor = if (hasGoodSeal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    val statusIcon = if (hasGoodSeal) Icons.Default.CheckCircle else Icons.Default.WarningAmber
    val detailText = if (hasGoodSeal) "Good acoustic seal" else "Try adjusting or changing ear tip size"
    val badgeText = if (hasGoodSeal) "GREAT" else "ADJUST"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(earbudLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(detailText, style = MaterialTheme.typography.bodySmall, color = statusColor)
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(badgeText, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = statusColor)
    }
}
