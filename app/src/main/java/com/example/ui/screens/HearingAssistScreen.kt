package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.example.R
import com.example.audio.HearingAssistPhase
import com.example.audio.HearingAssistSettings
import com.example.audio.RumbleReduction
import com.example.audio.SpeechClarity
import com.example.domain.AppError
import com.example.domain.ErrorScope
import com.example.domain.ErrorSeverity
import com.example.domain.RecoveryActionType
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSegmentedTabs
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseStudioBanner
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel
import kotlin.math.roundToInt

@Composable
fun HearingAssistScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val phase by viewModel.hearingAssistEngine.phase.collectAsState()
    val settings by viewModel.hearingAssistEngine.settings.collectAsState()
    val signalLevelDb by viewModel.hearingAssistEngine.signalLevelDb.collectAsState()
    val normalizedLevel by viewModel.hearingAssistEngine.normalizedSignalLevel.collectAsState()
    val peakLimiterEngaged by viewModel.hearingAssistEngine.peakLimiterEngaged.collectAsState()
    val routeInfo by viewModel.audioRouteMonitor.routeState.collectAsState()
    val activeError by viewModel.activeError.collectAsState()
    val eqSyncEnabled by viewModel.hearingAssistEqSyncEnabled.collectAsState()
    val activeEqProfile by viewModel.activeEqProfile.collectAsState()
    val channelBalance by viewModel.channelBalance.collectAsState()

    var inputGain by remember { mutableFloatStateOf(settings.inputGain) }
    var outputGain by remember { mutableFloatStateOf(settings.outputGain) }
    var speechClarity by remember { mutableStateOf(settings.speechClarity) }
    var rumbleReduction by remember { mutableStateOf(settings.rumbleReduction) }
    var limiterEnabled by remember { mutableStateOf(settings.limiterEnabled) }

    LaunchedEffect(settings) {
        inputGain = settings.inputGain
        outputGain = settings.outputGain
        speechClarity = settings.speechClarity
        rumbleReduction = settings.rumbleReduction
        limiterEnabled = settings.limiterEnabled
    }

    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current

    val grantMicLabel = stringResource(R.string.action_grant_mic)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startHearingAssist()
        } else {
            viewModel.reportError(
                AppError(
                    title = "Microphone Permission Needed",
                    message = "Grant Microphone permission so Hearing Assist can capture nearby speech.",
                    severity = ErrorSeverity.ERROR,
                    recoveryLabel = grantMicLabel,
                    recoveryAction = RecoveryActionType.REQUEST_MIC_PERMISSION,
                    scope = ErrorScope.HEARING_ASSIST
                )
            )
        }
    }

    val isRunning = phase == HearingAssistPhase.RUNNING
    val animatedMeter by animateFloatAsState(
        targetValue = if (isRunning) normalizedLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "mic_meter"
    )
    val onPhoneSpeaker = !routeInfo.isBluetoothHeadsetConnected && !routeInfo.isWiredHeadsetConnected

    EclipseScreenScaffold(
        title = stringResource(R.string.title_hearing_assist),
        onBack = { viewModel.navigateBack() },
        inlineError = activeError?.takeIf { it.scope == ErrorScope.HEARING_ASSIST },
        onErrorRecovery = { err ->
            viewModel.performErrorRecovery(
                err,
                onRequestMicPermission = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            )
        },
        onErrorDismiss = { viewModel.clearError(ErrorScope.HEARING_ASSIST) },
        modifier = modifier.testTag("hearing_assist_screen")
    ) {
        EclipseStudioBanner(
            drawableRes = R.drawable.img_hearing_assist_hero_1797419455027,
            contentDescription = stringResource(R.string.cd_hearing_assist_banner),
            height = 116.dp,
            badgeText = "LIVE VOICE FILTER",
            captionText = "Focused Speech Clarity • Zero Cloud Recording",
            modifier = Modifier.testTag("hearing_assist_hero_banner")
        )

        Text(
            text = stringResource(R.string.assist_intro),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (onPhoneSpeaker) {
            EclipseMinimalCard(
                containerColor = eclipseColors.warningContainer,
                borderColor = eclipseColors.warningBorder
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = eclipseColors.warningAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.hearing_speaker_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = eclipseColors.onWarningContainer
                    )
                }
            }
        }

        val statusAndActionPane: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)) {
                EclipseMinimalCard {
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
                                tint = if (!onPhoneSpeaker) MaterialTheme.colorScheme.tertiary else eclipseColors.warningAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Audio Output Route",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = routeInfo.currentRouteName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (!onPhoneSpeaker) MaterialTheme.colorScheme.tertiaryContainer
                                    else eclipseColors.warningContainer
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (!onPhoneSpeaker) "Optimal" else "Phone Route",
                                color = if (!onPhoneSpeaker) MaterialTheme.colorScheme.onTertiaryContainer else eclipseColors.onWarningContainer,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                EclipseMinimalCard(modifier = Modifier.testTag("hearing_assist_signal_meter")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.assist_meter_label),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = if (isRunning) "${signalLevelDb.roundToInt()} dBFS" else "Standby",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { animatedMeter },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (peakLimiterEngaged) eclipseColors.warningAccent else MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    if (isRunning && peakLimiterEngaged) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(eclipseColors.warningContainer)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = eclipseColors.warningAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.assist_limiter_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = eclipseColors.onWarningContainer
                            )
                        }
                    }
                }

                val buttonBgColor by animateColorAsState(
                    targetValue = if (isRunning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "assist_btn"
                )
                val buttonFgColor by animateColorAsState(
                    targetValue = if (isRunning) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "assist_btn_fg"
                )

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (isRunning) {
                            viewModel.stopHearingAssist()
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("hearing_assist_toggle_button"),
                    shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = buttonBgColor,
                        contentColor = buttonFgColor
                    )
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isRunning) "STOP ASSIST NOW" else "START HEARING ASSIST",
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 0.8.sp
                    )
                }

                // Quick cross-link to Call Voice Studio
                EclipseMinimalCard(
                    onClick = { viewModel.navigateTo(AppScreen.CALL_VOICE_STUDIO) },
                    modifier = Modifier.testTag("assist_open_call_studio")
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
                                imageVector = Icons.Default.RecordVoiceOver,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.title_call_voice_studio),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.call_voice_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open Call Voice Studio",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                EclipseMinimalCard(
                    containerColor = eclipseColors.warningContainer,
                    borderColor = eclipseColors.warningBorder
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = eclipseColors.warningAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.assist_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = eclipseColors.onWarningContainer
                        )
                    }
                }

                EclipseMinimalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.assist_privacy),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        val tuningControlsPane: @Composable () -> Unit = {
            EclipseMinimalCard {
                Text(
                    text = "Acoustic Tuning",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Output Level",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${(outputGain * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = outputGain,
                    onValueChange = {
                        outputGain = it
                        viewModel.updateHearingAssistSettings(
                            HearingAssistSettings(inputGain, outputGain, speechClarity, rumbleReduction, limiterEnabled)
                        )
                    },
                    valueRange = HearingAssistSettings.MIN_OUTPUT_GAIN..HearingAssistSettings.MAX_OUTPUT_GAIN,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Microphone Sensitivity",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", inputGain)}x",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = inputGain,
                    onValueChange = {
                        inputGain = it
                        viewModel.updateHearingAssistSettings(
                            HearingAssistSettings(inputGain, outputGain, speechClarity, rumbleReduction, limiterEnabled)
                        )
                    },
                    valueRange = HearingAssistSettings.MIN_INPUT_GAIN..HearingAssistSettings.MAX_INPUT_GAIN,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Speech Clarity Boost",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                EclipseSegmentedTabs(
                    options = SpeechClarity.entries.map { it.displayName },
                    selectedIndex = SpeechClarity.entries.indexOf(speechClarity).coerceAtLeast(0),
                    onSelect = { idx ->
                        val chosen = SpeechClarity.entries[idx]
                        speechClarity = chosen
                        viewModel.updateHearingAssistSettings(
                            HearingAssistSettings(inputGain, outputGain, speechClarity, rumbleReduction, limiterEnabled)
                        )
                    },
                    testTagPrefix = "speech_clarity_tab"
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Low-Frequency Rumble Filter",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Filters out air conditioner / ambient hum",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = rumbleReduction != RumbleReduction.OFF,
                        onCheckedChange = { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            rumbleReduction = if (checked) RumbleReduction.MILD else RumbleReduction.OFF
                            viewModel.updateHearingAssistSettings(
                                HearingAssistSettings(inputGain, outputGain, speechClarity, rumbleReduction, limiterEnabled)
                            )
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Sudden Peak Limiter",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Protects hearing from clatter or loud bangs",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = limiterEnabled,
                        onCheckedChange = { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            limiterEnabled = checked
                            viewModel.updateHearingAssistSettings(
                                HearingAssistSettings(inputGain, outputGain, speechClarity, rumbleReduction, limiterEnabled)
                            )
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = stringResource(R.string.assist_eq_sync_title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val presenceLabel = if (eqSyncEnabled) {
                            "${activeEqProfile.name} (${String.format(Locale.US, "%+.1f", settings.presenceBoostDb)} dB)"
                        } else {
                            stringResource(R.string.assist_eq_sync_subtitle)
                        }
                        Text(
                            text = presenceLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (eqSyncEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = eqSyncEnabled,
                        onCheckedChange = { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setHearingAssistEqSyncEnabled(checked)
                        },
                        modifier = Modifier.testTag("hearing_assist_eq_sync_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                if (kotlin.math.abs(channelBalance) > 0.02f) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val balPct = (kotlin.math.abs(channelBalance) * 100).roundToInt()
                    val balDir = if (channelBalance < 0f) "Left" else "Right"
                    Text(
                        text = "Stereo Balance Trim active: $balPct% $balDir (set in Channel & Latency)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("hearing_assist_balance_badge")
                    )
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
                    Box(modifier = Modifier.weight(1f)) { statusAndActionPane() }
                    Box(modifier = Modifier.weight(1f)) { tuningControlsPane() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)) {
                    statusAndActionPane()
                    tuningControlsPane()
                }
            }
        }
    }
}
