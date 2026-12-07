package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.audio.ToolMode
import com.example.domain.ConnectionPhase
import com.example.domain.ErrorScope
import com.example.domain.SignalQualityBand
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSpacing
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel

@Composable
fun FindMyEarbudsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val soundMode by viewModel.soundToolsEngine.currentMode.collectAsState()
    val connectionState by viewModel.bluetoothRepository.connectionState.collectAsState()
    val signalQuality by viewModel.signalQualityState.collectAsState()
    val activeError by viewModel.activeError.collectAsState()
    val isChirping = soundMode == ToolMode.FIND_MY_EARBUDS
    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val shouldAnimateRadar = (isChirping || connectionState.phase == ConnectionPhase.READY) &&
        lifecycleState.isAtLeast(Lifecycle.State.STARTED)
    val pulseProgress = if (shouldAnimateRadar) {
        val infiniteTransition = rememberInfiniteTransition(label = "radar")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radar_ring"
        )
        animated
    } else {
        0f
    }

    EclipseScreenScaffold(
        title = stringResource(R.string.title_find_earbuds),
        onBack = {
            viewModel.stopSoundTool(silent = true)
            viewModel.navigateBack()
        },
        inlineError = activeError?.takeIf { it.scope == ErrorScope.AUDIO_TOOLS },
        onErrorRecovery = { err -> viewModel.performErrorRecovery(err) },
        onErrorDismiss = { viewModel.clearError(ErrorScope.AUDIO_TOOLS) },
        modifier = modifier.testTag("find_my_earbuds_screen")
    ) {
        EclipseMinimalCard(
            containerColor = eclipseColors.warningContainer,
            borderColor = eclipseColors.warningBorder
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = eclipseColors.warningAccent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Do not trigger the acoustic alarm while earbuds are in your ears. The high-volume sound may cause discomfort.",
                    style = MaterialTheme.typography.bodySmall,
                    color = eclipseColors.onWarningContainer
                )
            }
        }

        val radarPane: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val radarAccent = MaterialTheme.colorScheme.primary
                val radarGrid = MaterialTheme.colorScheme.outline
                Box(
                    modifier = Modifier
                        .size(214.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxRadius = size.width / 2f

                        for (step in 1..3) {
                            val r = maxRadius * (step / 3f)
                            drawCircle(
                                color = radarGrid,
                                radius = r,
                                center = center,
                                style = Stroke(width = 1.5f)
                            )
                        }

                        drawLine(
                            color = radarGrid,
                            start = Offset(0f, center.y),
                            end = Offset(size.width, center.y),
                            strokeWidth = 1f
                        )
                        drawLine(
                            color = radarGrid,
                            start = Offset(center.x, 0f),
                            end = Offset(center.x, size.height),
                            strokeWidth = 1f
                        )

                        val activeRadius = maxRadius * pulseProgress
                        val alpha = (1f - pulseProgress).coerceIn(0f, 1f)
                        drawCircle(
                            color = radarAccent.copy(alpha = alpha * 0.7f),
                            radius = activeRadius,
                            center = center,
                            style = Stroke(width = 3f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Radar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val radarHeadline = when {
                    connectionState.phase != ConnectionPhase.READY -> "PROXIMITY RADAR: STANDBY (NOT CONNECTED)"
                    signalQuality.band == SignalQualityBand.DEMO -> "PROXIMITY RADAR: VIRTUAL TEST SESSION"
                    signalQuality.rssiDbm == null -> "PROXIMITY RADAR: CONNECTED (RSSI UNAVAILABLE)"
                    signalQuality.rssiDbm!! >= -58 -> "PROXIMITY RADAR: VERY CLOSE (< 1.5 METERS)"
                    signalQuality.rssiDbm!! >= -70 -> "PROXIMITY RADAR: NEARBY (~2–4 METERS)"
                    signalQuality.rssiDbm!! >= -82 -> "PROXIMITY RADAR: ACROSS ROOM (~5–8 METERS)"
                    else -> "PROXIMITY RADAR: WEAK / FAR (> 8 METERS)"
                }
                val radarSubtext = if (connectionState.phase == ConnectionPhase.READY) {
                    signalQuality.summary
                } else {
                    "Audio chime still plays over active phone/media routing"
                }

                Text(
                    text = radarHeadline,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = radarSubtext,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        val chirpControlsPane: @Composable () -> Unit = {
            EclipseMinimalCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Play Acoustic Locator Chirp",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Plays a high-pitch sweeping beacon tone that ramps up in volume to help you find lost earbuds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                    ) {
                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.startLocatorChirp("LEFT")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("chirp_left_button"),
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Left Bud", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }

                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.startLocatorChirp("RIGHT")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("chirp_right_button"),
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Right Bud", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.startLocatorChirp("BOTH")
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("chirp_both_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                    ) {
                        Icon(Icons.Default.Hearing, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Chirp Both Earbuds", style = MaterialTheme.typography.labelLarge)
                    }

                    if (isChirping) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.stopSoundTool()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("stop_chirp_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                        ) {
                            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Stop Locator Sound", style = MaterialTheme.typography.labelLarge)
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
                    Box(modifier = Modifier.weight(1f)) { radarPane() }
                    Box(modifier = Modifier.weight(1f)) { chirpControlsPane() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)) {
                    radarPane()
                    chirpControlsPane()
                }
            }
        }
    }
}
