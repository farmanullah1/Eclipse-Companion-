package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.audio.ToolMode
import com.example.domain.ChannelCheckMode
import com.example.domain.ErrorScope
import com.example.domain.SweepChannel
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseStudioQuickSwitchBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChannelLatencyScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val balance by viewModel.channelBalance.collectAsState()
    val lastTestedChannel by viewModel.lastTestedChannel.collectAsState()
    val latencySamples by viewModel.latencySamplesMs.collectAsState()
    val activeError by viewModel.activeError.collectAsState()
    val currentToolMode by viewModel.soundToolsEngine.currentMode.collectAsState()
    val sweepHz by viewModel.soundToolsEngine.sweepHz.collectAsState()
    val sweepProgress by viewModel.soundToolsEngine.sweepProgress.collectAsState()
    val isSweeping = currentToolMode == ToolMode.FREQUENCY_SWEEP
    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current

    var autoMetronomeRunning by remember { mutableStateOf(false) }
    var selectedSweepChannel by rememberSaveable { mutableStateOf(SweepChannel.BOTH) }
    var draftBalance by remember(balance) { mutableFloatStateOf(balance) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                autoMetronomeRunning = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            autoMetronomeRunning = false
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(autoMetronomeRunning) {
        while (autoMetronomeRunning) {
            viewModel.triggerLatencyPulse()
            delay(1300L)
        }
    }

    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsState()
    val pulseScale = if (autoMetronomeRunning && lifecycleState.isAtLeast(Lifecycle.State.STARTED)) {
        val pulseTransition = rememberInfiniteTransition(label = "latency_ring")
        val animated by pulseTransition.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 650),
                repeatMode = RepeatMode.Reverse
            ),
            label = "latency_scale"
        )
        animated
    } else {
        1.0f
    }

    EclipseScreenScaffold(
        title = stringResource(R.string.title_channel_latency),
        onBack = {
            autoMetronomeRunning = false
            viewModel.stopFrequencySweep()
            viewModel.navigateBack()
        },
        subHeaderContent = {
            EclipseStudioQuickSwitchBar(
                currentScreen = AppScreen.CHANNEL_LATENCY,
                onSelectStudioTab = {
                    autoMetronomeRunning = false
                    viewModel.stopFrequencySweep()
                    viewModel.navigateStudioTab(it)
                }
            )
        },
        inlineError = activeError?.takeIf { it.scope == ErrorScope.AUDIO_TOOLS },
        onErrorRecovery = { err -> viewModel.performErrorRecovery(err) },
        onErrorDismiss = { viewModel.clearError(ErrorScope.AUDIO_TOOLS) },
        modifier = modifier.testTag("channel_latency_screen")
    ) {
        val channelPane: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)) {
            EclipseMinimalCard {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.channel_balance_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.channel_balance_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)) {
                        ChannelCheckMode.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                            ) {
                                pair.forEach { mode ->
                                    val isActive = lastTestedChannel == mode
                                    val bg by animateColorAsState(
                                        targetValue = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "chan_bg"
                                    )
                                    val fg = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 52.dp)
                                            .clip(RoundedCornerShape(EclipseSpacing.ControlRadius))
                                            .background(bg)
                                            .border(
                                                width = eclipseColors.cardBorderWidth,
                                                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                                            )
                                            .clickable(role = Role.Button) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                viewModel.playChannelCheck(mode)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                            .testTag("channel_check_${mode.name.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = fg
                                        )
                                    }
                                }
                            }
                        }
                    }

                    lastTestedChannel?.let { active ->
                        Text(
                            text = active.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    val balanceLabel = when {
                        draftBalance < -0.04f -> "${(-draftBalance * 100).roundToInt()}% Left"
                        draftBalance > 0.04f -> "${(draftBalance * 100).roundToInt()}% Right"
                        else -> "Centered (0%)"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Channel Balance Trim",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = balanceLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Slider(
                        value = draftBalance,
                        onValueChange = { draftBalance = it },
                        onValueChangeFinished = { viewModel.setChannelBalance(draftBalance) },
                        valueRange = -1.0f..1.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("channel_balance_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("100% L", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                draftBalance = 0.0f
                                viewModel.setChannelBalance(0.0f)
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Center Trim", style = MaterialTheme.typography.labelMedium)
                        }
                        Text("100% R", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            EclipseMinimalCard(modifier = Modifier.testTag("frequency_sweep_card")) {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Waves,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.sweep_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.sweep_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.sweep_channel_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    EclipseFilterBar(scrollable = true) {
                        SweepChannel.entries.forEach { ch ->
                            EclipseFilterChip(
                                label = ch.label,
                                selected = selectedSweepChannel == ch,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedSweepChannel = ch
                                    if (isSweeping) {
                                        viewModel.startFrequencySweep(ch)
                                    }
                                },
                                showCheckWhenSelected = true,
                                testTag = "sweep_channel_${ch.name.lowercase()}"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isSweeping) "${sweepHz} Hz" else "Ready • 20 Hz – 16 kHz",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = if (isSweeping) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("frequency_sweep_readout")
                        )
                        Text(
                            text = if (isSweeping) "${(sweepProgress * 100).roundToInt()}%" else "Logarithmic",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    LinearProgressIndicator(
                        progress = { if (isSweeping) sweepProgress else 0f },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (isSweeping) {
                                viewModel.stopFrequencySweep()
                            } else {
                                viewModel.startFrequencySweep(selectedSweepChannel)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("frequency_sweep_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSweeping) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            contentColor = if (isSweeping) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                    ) {
                        Icon(
                            imageVector = if (isSweeping) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(if (isSweeping) R.string.sweep_stop else R.string.sweep_start),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
            }
        }

        val latencyPane: @Composable () -> Unit = {
            val avgLatency = if (latencySamples.isNotEmpty()) latencySamples.average().roundToInt() else null

            EclipseMinimalCard {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.latency_tester_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.latency_tester_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val pulseButton: @Composable (Modifier) -> Unit = { btnModifier ->
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    autoMetronomeRunning = !autoMetronomeRunning
                                },
                                modifier = btnModifier
                                    .heightIn(min = 48.dp)
                                    .testTag("latency_metronome_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (autoMetronomeRunning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    contentColor = if (autoMetronomeRunning) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                            ) {
                                Icon(
                                    imageVector = if (autoMetronomeRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (autoMetronomeRunning) "Stop Pulse" else "Start Pulse",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        val resetButton: @Composable (Modifier) -> Unit = { btnModifier ->
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.resetLatencySamples()
                                },
                                modifier = btnModifier.heightIn(min = 48.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                                shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (maxWidth >= 280.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                pulseButton(Modifier.weight(1f))
                                resetButton(Modifier)
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                            ) {
                                pulseButton(Modifier.fillMaxWidth())
                                resetButton(Modifier.fillMaxWidth())
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 110.dp)
                            .scale(if (autoMetronomeRunning) pulseScale else 1f)
                            .clip(RoundedCornerShape(EclipseSpacing.CardRadius))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.primary, RoundedCornerShape(EclipseSpacing.CardRadius))
                            .clickable(role = Role.Button) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.recordLatencyTap()
                            }
                            .padding(16.dp)
                            .testTag("latency_tap_pad"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.TouchApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "TAP ON EVERY BEEP",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (avgLatency != null) "$avgLatency ms avg (${latencySamples.size} taps)" else "Press Start Pulse then tap when chime sounds",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    if (latencySamples.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            latencySamples.forEach { sample ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${sample}ms",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        val verdict = when {
                            avgLatency != null && avgLatency <= 140 -> "Low delay — great for gaming & video sync."
                            avgLatency != null && avgLatency <= 250 -> "Normal Bluetooth A2DP response."
                            else -> "Noticeable delay — try the Gaming Smart Audio Scene on Home."
                        }
                        Text(
                            text = verdict,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                    Box(modifier = Modifier.weight(1f)) { channelPane() }
                    Box(modifier = Modifier.weight(1f)) { latencyPane() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)) {
                    channelPane()
                    latencyPane()
                }
            }
        }
    }
}
