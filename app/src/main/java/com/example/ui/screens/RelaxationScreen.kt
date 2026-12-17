package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale
import com.example.R
import com.example.audio.RelaxationSound
import com.example.audio.ToolMode
import com.example.domain.ErrorScope
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSectionLabel
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel

@Composable
fun RelaxationScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val currentMode by viewModel.soundToolsEngine.currentMode.collectAsState()
    val activeSound by viewModel.soundToolsEngine.activeRelaxationSound.collectAsState()
    val progressSec by viewModel.soundToolsEngine.progressSeconds.collectAsState()
    val totalSec by viewModel.soundToolsEngine.totalDurationSeconds.collectAsState()
    val isFadingOut by viewModel.soundToolsEngine.isFadingOut.collectAsState()
    val selectedDurationMinutes by viewModel.selectedRelaxationMinutes.collectAsState()
    val sleepAutoFade by viewModel.sleepAutoFadeEnabled.collectAsState()
    val activeError by viewModel.activeError.collectAsState()

    val isPlaying = currentMode == ToolMode.RELAXATION
    val audioError = activeError?.takeIf { it.scope == ErrorScope.AUDIO_TOOLS }
    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val breathPhase = if (isPlaying && lifecycleState.isAtLeast(Lifecycle.State.STARTED)) {
        val infiniteTransition = rememberInfiniteTransition(label = "breath_orb")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breath_phase"
        )
        animated
    } else {
        0f
    }

    EclipseScreenScaffold(
        title = stringResource(R.string.title_relaxation),
        onBack = { viewModel.navigateBack() },
        inlineError = audioError,
        onErrorRecovery = { viewModel.clearError(ErrorScope.AUDIO_TOOLS) },
        onErrorDismiss = { viewModel.clearError(ErrorScope.AUDIO_TOOLS) },
        modifier = modifier.testTag("relaxation_screen")
    ) {
        val orbSection: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val orbBorder by animateColorAsState(
                    targetValue = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "relax_orb_border"
                )
                val waveAccent = MaterialTheme.colorScheme.primary

                Box(
                    modifier = Modifier.size(216.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isPlaying) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val minR = size.minDimension * 0.40f
                            val maxR = size.minDimension * 0.49f
                            val r1 = minR + (maxR - minR) * breathPhase
                            val r2 = minR + (maxR - minR) * ((breathPhase + 0.5f) % 1f)
                            drawCircle(
                                color = waveAccent.copy(alpha = 0.25f * (1f - breathPhase * 0.5f)),
                                radius = r1,
                                style = Stroke(width = 2.dp.toPx())
                            )
                            drawCircle(
                                color = waveAccent.copy(alpha = 0.16f),
                                radius = r2,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(174.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.scrim)
                            .border(2.dp, orbBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_relaxation_orb_1797419454611),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val breathScale = if (isPlaying) 1.14f + (breathPhase * 0.06f) else 1.14f
                                    scaleX = breathScale
                                    scaleY = breathScale
                                    alpha = if (isPlaying) 0.92f else 0.72f
                                }
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    MaterialTheme.colorScheme.scrim.copy(
                                        alpha = if (isPlaying) 0.36f else 0.48f
                                    )
                                )
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Spa,
                                contentDescription = null,
                                tint = if (isPlaying) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.88f),
                                modifier = Modifier.size(54.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            val displaySec = if (isPlaying) maxOf(0, totalSec - progressSec) else selectedDurationMinutes * 60
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", displaySec / 60, displaySec % 60),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isPlaying && isFadingOut,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                            .testTag("relax_fading_badge")
                    ) {
                        Text(
                            text = stringResource(R.string.sleep_fading_badge),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (isPlaying) {
                    LinearProgressIndicator(
                        progress = { (progressSec.toFloat() / maxOf(1, totalSec)).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (isPlaying) viewModel.stopSoundTool()
                        else viewModel.startRelaxation(activeSound, selectedDurationMinutes)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .clip(RoundedCornerShape(27.dp))
                        .testTag("relaxation_play_toggle_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(if (isPlaying) R.string.relax_pause else R.string.relax_start),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        val controlsSection: @Composable () -> Unit = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EclipseSectionLabel(text = stringResource(R.string.relax_ambient_profile))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RelaxationSound.entries.forEach { sound ->
                        val isSelected = activeSound == sound
                        val cardBg by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "sound_card_bg"
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(cardBg)
                                .border(
                                    eclipseColors.cardBorderWidth,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable(role = Role.Button) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.startRelaxation(sound, selectedDurationMinutes)
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sound.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected && isPlaying) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Playing",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                EclipseSectionLabel(text = stringResource(R.string.relax_session_duration))

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 300.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(5, 10, 15, 30).forEach { mins ->
                                EclipseFilterChip(
                                    label = "${mins}m",
                                    selected = selectedDurationMinutes == mins,
                                    onClick = { viewModel.setRelaxationDuration(mins) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "relax_duration_${mins}m"
                                )
                            }
                        }
                    } else {
                        EclipseFilterBar(scrollable = false) {
                            listOf(5, 10, 15, 30).forEach { mins ->
                                EclipseFilterChip(
                                    label = "${mins}m",
                                    selected = selectedDurationMinutes == mins,
                                    onClick = { viewModel.setRelaxationDuration(mins) },
                                    testTag = "relax_duration_${mins}m"
                                )
                            }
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
                                imageVector = Icons.Default.NightlightRound,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.sleep_fade_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.sleep_fade_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = sleepAutoFade,
                            onCheckedChange = { enabled ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.setSleepAutoFadeEnabled(enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.testTag("sleep_auto_fade_switch")
                        )
                    }
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 600.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(0.9f)) { orbSection() }
                    Box(modifier = Modifier.weight(1.1f)) { controlsSection() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    orbSection()
                    controlsSection()
                }
            }
        }
    }
}
