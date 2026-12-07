package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.ToolMode
import com.example.domain.ErrorScope
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSegmentedTabs
import com.example.ui.components.EclipseSpacing
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel

@Composable
fun SoundToolsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val currentMode by viewModel.soundToolsEngine.currentMode.collectAsState()
    val progressSec by viewModel.soundToolsEngine.progressSeconds.collectAsState()
    val totalSec by viewModel.soundToolsEngine.totalDurationSeconds.collectAsState()
    val activeTab by viewModel.selectedSoundTool.collectAsState()
    val activeError by viewModel.activeError.collectAsState()
    val isRunning = currentMode == ToolMode.CLEAN_DUST || currentMode == ToolMode.DRAIN_MOISTURE
    val haptic = LocalHapticFeedback.current

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val pulsePhase = if (isRunning && lifecycleState.isAtLeast(Lifecycle.State.STARTED)) {
        val infiniteTransition = rememberInfiniteTransition(label = "acoustic_pulse")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pulse_ring"
        )
        animated
    } else {
        0f
    }

    EclipseScreenScaffold(
        title = stringResource(R.string.title_sound_tools),
        onBack = { viewModel.navigateBack() },
        inlineError = activeError?.takeIf { it.scope == ErrorScope.AUDIO_TOOLS },
        onErrorRecovery = { err -> viewModel.performErrorRecovery(err) },
        onErrorDismiss = { viewModel.clearError(ErrorScope.AUDIO_TOOLS) },
        modifier = modifier.testTag("sound_tools_screen")
    ) {
        EclipseSegmentedTabs(
            options = listOf(
                stringResource(R.string.title_clean_dust),
                stringResource(R.string.title_drain_moisture)
            ),
            selectedIndex = if (activeTab == ToolMode.CLEAN_DUST) 0 else 1,
            onSelect = { idx ->
                val targetTool = if (idx == 0) ToolMode.CLEAN_DUST else ToolMode.DRAIN_MOISTURE
                if (targetTool != activeTab) {
                    if (isRunning) {
                        viewModel.stopSoundTool(silent = true)
                        viewModel.showNotification("Stopped active pulse to switch mode")
                    }
                    viewModel.selectedSoundTool.value = targetTool
                }
            },
            testTagPrefix = "sound_tool_tab"
        )

        val pulseVisualizerSection: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val orbBorderColor by animateColorAsState(
                    targetValue = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "orb_border"
                )
                val ringColor = MaterialTheme.colorScheme.primary

                Box(
                    modifier = Modifier.size(216.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isRunning) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val minR = size.minDimension * 0.40f
                            val maxR = size.minDimension * 0.50f
                            val r = minR + (maxR - minR) * pulsePhase
                            drawCircle(
                                color = ringColor.copy(alpha = (1f - pulsePhase).coerceIn(0f, 1f) * 0.65f),
                                radius = r,
                                style = Stroke(width = 3.dp.toPx())
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(174.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(2.dp, orbBorderColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (activeTab == ToolMode.CLEAN_DUST) Icons.Default.CleaningServices else Icons.Default.Opacity,
                                contentDescription = null,
                                tint = if (isRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(52.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            val remSec = maxOf(0, totalSec - progressSec)
                            Text(
                                text = if (isRunning) "${remSec}s left" else "Ready",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (activeTab == ToolMode.CLEAN_DUST) "350–650 Hz" else "145 Hz Pulse",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                if (isRunning) {
                    Spacer(modifier = Modifier.height(EclipseSpacing.ElementGap))
                    LinearProgressIndicator(
                        progress = { (progressSec.toFloat() / maxOf(1, totalSec)).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }

        val instructionsAndButton: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)) {
                EclipseMinimalCard {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(
                                    if (activeTab == ToolMode.CLEAN_DUST) R.string.tools_clean_title
                                    else R.string.tools_drain_title
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    if (activeTab == ToolMode.CLEAN_DUST) R.string.tools_clean_body
                                    else R.string.tools_drain_body
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (isRunning) {
                            viewModel.stopSoundTool()
                        } else {
                            if (activeTab == ToolMode.CLEAN_DUST) {
                                viewModel.startCleanDust()
                            } else {
                                viewModel.startDrainMoisture()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("sound_tool_action_button"),
                    shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRunning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        contentColor = if (isRunning) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = if (isRunning) Icons.Default.Stop else if (activeTab == ToolMode.CLEAN_DUST) Icons.Default.CleaningServices else Icons.Default.Opacity,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isRunning) "STOP PULSE" else if (activeTab == ToolMode.CLEAN_DUST) "START CLEAN DUST" else "START DRAIN MOISTURE",
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 0.8.sp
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
                    Box(modifier = Modifier.weight(0.95f)) { pulseVisualizerSection() }
                    Box(modifier = Modifier.weight(1.05f)) { instructionsAndButton() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)) {
                    pulseVisualizerSection()
                    instructionsAndButton()
                }
            }
        }
    }
}
