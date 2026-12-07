package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.HearingAssistPhase
import com.example.domain.AppError
import com.example.domain.CallVoicePreset
import com.example.domain.EqBand
import com.example.domain.EqProfile
import com.example.domain.ErrorScope
import com.example.domain.ErrorSeverity
import com.example.domain.RecoveryActionType
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSectionLabel
import com.example.ui.components.EqMiniSparkline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel

@Composable
fun CallVoiceStudioScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val eclipseColors = LocalEclipseColors.current

    val activePreset by viewModel.activeCallVoicePreset.collectAsState()
    val micPhase by viewModel.callMicTestEngine.phase.collectAsState()
    val micDb by viewModel.callMicTestEngine.signalLevelDb.collectAsState()
    val micNorm by viewModel.callMicTestEngine.normalizedLevel.collectAsState()
    val isClipping by viewModel.callMicTestEngine.isClipping.collectAsState()
    val monitorEnabled by viewModel.callMicTestEngine.monitorEnabled.collectAsState()
    val routeInfo by viewModel.audioRouteMonitor.routeState.collectAsState()
    val activeError by viewModel.activeError.collectAsState()

    val isTesting = micPhase == HearingAssistPhase.RUNNING || micPhase == HearingAssistPhase.PREPARING_AUDIO
    val isHeadsetRouted = routeInfo.isBluetoothHeadsetConnected || routeInfo.isWiredHeadsetConnected
    val callError = activeError?.takeIf { it.scope == ErrorScope.CALL_VOICE }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.clearError(ErrorScope.CALL_VOICE)
            viewModel.startCallMicTest()
        } else {
            viewModel.reportError(
                AppError(
                    title = context.getString(R.string.call_mic_perm_title),
                    message = context.getString(R.string.call_mic_perm_body),
                    severity = ErrorSeverity.ERROR,
                    recoveryLabel = context.getString(R.string.action_grant_mic),
                    recoveryAction = RecoveryActionType.REQUEST_MIC_PERMISSION,
                    scope = ErrorScope.CALL_VOICE
                )
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopCallMicTest()
        }
    }

    val startOrStopMicTest: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        if (isTesting) {
            viewModel.stopCallMicTest()
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.startCallMicTest()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    EclipseScreenScaffold(
        title = stringResource(R.string.title_call_voice_studio),
        subtitle = stringResource(R.string.call_voice_subtitle),
        onBack = {
            viewModel.stopCallMicTest()
            viewModel.navigateBack()
        },
        inlineError = callError,
        onErrorRecovery = { err ->
            viewModel.performErrorRecovery(
                error = err,
                onRequestMicPermission = {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            )
        },
        onErrorDismiss = { viewModel.clearError(ErrorScope.CALL_VOICE) },
        modifier = modifier.testTag("call_voice_studio_screen")
    ) {
        val voiceEqPane: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EclipseSectionLabel(text = stringResource(R.string.call_voice_eq_section))

                EclipseFilterBar(scrollable = false) {
                    CallVoicePreset.entries.forEach { preset ->
                        EclipseFilterChip(
                            label = preset.displayName,
                            selected = preset == activePreset,
                            onClick = { viewModel.selectCallVoicePreset(preset) },
                            showCheckWhenSelected = true,
                            testTag = "call_voice_preset_${preset.name.lowercase()}"
                        )
                    }
                }

                EclipseMinimalCard {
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
                                imageVector = Icons.Default.PhoneInTalk,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = activePreset.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = activePreset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val curveBands = EqProfile.FREQUENCIES.mapIndexed { idx, hz ->
                        EqBand(hz, activePreset.bandsDb.getOrElse(idx) { 0f })
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(74.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        EqMiniSparkline(
                            bands = curveBands,
                            lineColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.fillMaxWidth().height(54.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "31Hz",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "1kHz Vocal",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "16kHz",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        val micTestPane: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                EclipseSectionLabel(text = stringResource(R.string.call_mic_test_section))

                if (!isHeadsetRouted) {
                    EclipseMinimalCard(
                        containerColor = eclipseColors.warningContainer,
                        borderColor = eclipseColors.warningBorder,
                        modifier = Modifier.testTag("call_speaker_warning")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = eclipseColors.warningAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.call_speaker_warning),
                                style = MaterialTheme.typography.bodySmall,
                                color = eclipseColors.onWarningContainer
                            )
                        }
                    }
                }

                EclipseMinimalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null,
                                tint = if (isTesting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.call_mic_meter_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isClipping) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.error, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                        .testTag("call_mic_clipping_badge")
                                ) {
                                    Text(
                                        text = "CLIPPING",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                            Text(
                                text = if (isTesting) "${micDb.toInt()} dBFS" else "IDLE",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = if (isClipping) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LinearProgressIndicator(
                        progress = { if (isTesting) micNorm else 0f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp)),
                        color = if (isClipping) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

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
                                imageVector = Icons.Default.Headphones,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.call_monitor_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isHeadsetRouted) routeInfo.currentRouteName else "Requires earbuds or wired headset",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = monitorEnabled && isHeadsetRouted,
                            enabled = isHeadsetRouted,
                            onCheckedChange = { enabled ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setCallMicMonitorEnabled(enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("call_mic_monitor_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = startOrStopMicTest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("call_mic_test_toggle"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isTesting) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            contentColor = if (isTesting) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    ) {
                        Icon(
                            imageVector = if (isTesting) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isTesting) stringResource(R.string.call_mic_stop) else stringResource(R.string.call_mic_start),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                EclipseMinimalCard(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.call_mic_privacy_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 600.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(1f)) { voiceEqPane() }
                    Box(modifier = Modifier.weight(1f)) { micTestPane() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    voiceEqPane()
                    micTestPane()
                }
            }
        }
    }
}
