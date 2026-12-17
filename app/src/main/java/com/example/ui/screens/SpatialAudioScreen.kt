package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.domain.SpatialRoomPreset
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseSectionLabel
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseTopBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel

@Composable
fun SpatialAudioScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val spatialEnabled by viewModel.spatialAudioEnabled.collectAsState()
    val roomSize by viewModel.spatialRoomSize.collectAsState()
    val stageWidth by viewModel.spatialWidth.collectAsState()
    val warmth by viewModel.spatialWarmth.collectAsState()
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("spatial_audio_screen")
    ) {
        EclipseTopBar(
            title = stringResource(R.string.title_spatial_audio),
            onBack = { viewModel.navigateBack() }
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = EclipseSpacing.ScreenHorizontal)
        ) {
            val isWide = maxWidth >= 600.dp

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
                    ) {
                        SpatialVisualizerSection(
                            spatialEnabled = spatialEnabled,
                            roomSize = roomSize,
                            stageWidth = stageWidth
                        )
                        SpatialRoomPresetsCard(
                            roomSize = roomSize,
                            stageWidth = stageWidth,
                            warmth = warmth,
                            spatialEnabled = spatialEnabled,
                            onSelectPreset = { preset ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.applySpatialRoomPreset(preset)
                            }
                        )
                        Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.55f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
                    ) {
                        SpatialMasterCard(
                            spatialEnabled = spatialEnabled,
                            onToggle = { enabled ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.setSpatialAudio(enabled, roomSize, stageWidth, warmth)
                            }
                        )
                        SpatialSlidersSection(
                            spatialEnabled = spatialEnabled,
                            roomSize = roomSize,
                            stageWidth = stageWidth,
                            warmth = warmth,
                            onParamsChanged = { r, w, wa ->
                                viewModel.updateSpatialParameters(r, w, wa)
                            }
                        )
                        Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
                ) {
                    SpatialVisualizerSection(
                        spatialEnabled = spatialEnabled,
                        roomSize = roomSize,
                        stageWidth = stageWidth
                    )
                    SpatialRoomPresetsCard(
                        roomSize = roomSize,
                        stageWidth = stageWidth,
                        warmth = warmth,
                        spatialEnabled = spatialEnabled,
                        onSelectPreset = { preset ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.applySpatialRoomPreset(preset)
                        }
                    )
                    SpatialMasterCard(
                        spatialEnabled = spatialEnabled,
                        onToggle = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.setSpatialAudio(enabled, roomSize, stageWidth, warmth)
                        }
                    )
                    SpatialSlidersSection(
                        spatialEnabled = spatialEnabled,
                        roomSize = roomSize,
                        stageWidth = stageWidth,
                        warmth = warmth,
                        onParamsChanged = { r, w, wa ->
                            viewModel.updateSpatialParameters(r, w, wa)
                        }
                    )
                    Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
                }
            }
        }
    }
}

@Composable
private fun SpatialVisualizerSection(
    spatialEnabled: Boolean,
    roomSize: Int,
    stageWidth: Int
) {
    val activeColor = if (spatialEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.82f)
    val ringColor = if (spatialEnabled) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.34f)
    val centerNodeColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.68f)
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val wavePhase = if (spatialEnabled && lifecycleState.isAtLeast(Lifecycle.State.STARTED)) {
        val infiniteTransition = rememberInfiniteTransition(label = "spatial_waves")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spatial_wave_phase"
        )
        animated
    } else {
        0f
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(204.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.scrim)
                .border(
                    width = LocalEclipseColors.current.cardBorderWidth,
                    color = if (spatialEnabled) activeColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_spatial_soundstage_1797419456133),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val roomScale = 1.0f + ((roomSize - 50) / 300f).coerceIn(-0.08f, 0.16f)
                        scaleX = roomScale
                        scaleY = roomScale
                        alpha = if (spatialEnabled) 0.90f else 0.40f
                    }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        MaterialTheme.colorScheme.scrim.copy(
                            alpha = if (spatialEnabled) 0.28f else 0.56f
                        )
                    )
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = size.width / 2.45f

                if (spatialEnabled) {
                    listOf(0f, 0.5f).forEach { offset ->
                        val t = (wavePhase + offset) % 1f
                        val waveRadius = 24.dp.toPx() + (baseRadius - 20.dp.toPx()) * t
                        drawCircle(
                            color = activeColor.copy(alpha = (1f - t) * 0.35f),
                            radius = waveRadius,
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }

                drawCircle(color = centerNodeColor, radius = 24.dp.toPx(), center = center)

                val widthOffset = (stageWidth / 100f) * 45.dp.toPx()
                val leftSpeaker = Offset(center.x - widthOffset - 16.dp.toPx(), center.y - 12.dp.toPx())
                val rightSpeaker = Offset(center.x + widthOffset + 16.dp.toPx(), center.y - 12.dp.toPx())

                drawCircle(color = activeColor, radius = 9.dp.toPx(), center = leftSpeaker)
                drawCircle(color = activeColor, radius = 9.dp.toPx(), center = rightSpeaker)

                val roomRadius = baseRadius * ((roomSize + 50) / 150f)
                drawCircle(
                    color = ringColor,
                    radius = roomRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            Icon(
                imageVector = Icons.Default.SurroundSound,
                contentDescription = null,
                tint = activeColor,
                modifier = Modifier.size(32.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(
                if (spatialEnabled) R.string.spatial_active_badge else R.string.spatial_off_badge
            ),
            style = MaterialTheme.typography.labelSmall,
            color = if (spatialEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SpatialRoomPresetsCard(
    roomSize: Int,
    stageWidth: Int,
    warmth: Int,
    spatialEnabled: Boolean,
    onSelectPreset: (SpatialRoomPreset) -> Unit
) {
    EclipseMinimalCard {
        EclipseSectionLabel(text = stringResource(R.string.spatial_presets_label))
        Spacer(modifier = Modifier.height(6.dp))
        EclipseFilterBar(scrollable = false) {
            SpatialRoomPreset.entries.forEach { preset ->
                val isMatched = spatialEnabled &&
                    roomSize == preset.roomSize &&
                    stageWidth == preset.stageWidth &&
                    warmth == preset.warmth
                EclipseFilterChip(
                    label = preset.displayName,
                    selected = isMatched,
                    onClick = { onSelectPreset(preset) },
                    showCheckWhenSelected = true,
                    testTag = "spatial_preset_${preset.name.lowercase()}"
                )
            }
        }
    }
}

@Composable
private fun SpatialMasterCard(
    spatialEnabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    EclipseMinimalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = stringResource(R.string.spatial_card_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.spatial_card_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Switch(
                checked = spatialEnabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("spatial_audio_switch")
            )
        }
    }
}

@Composable
private fun SpatialSlidersSection(
    spatialEnabled: Boolean,
    roomSize: Int,
    stageWidth: Int,
    warmth: Int,
    onParamsChanged: (Int, Int, Int) -> Unit
) {
    var draftRoomSize by remember(roomSize) { mutableIntStateOf(roomSize) }
    var draftStageWidth by remember(stageWidth) { mutableIntStateOf(stageWidth) }
    var draftWarmth by remember(warmth) { mutableIntStateOf(warmth) }

    AnimatedVisibility(visible = spatialEnabled) {
        EclipseMinimalCard {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Virtual Room Dimension",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$draftRoomSize%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = draftRoomSize.toFloat(),
                        onValueChange = { draftRoomSize = it.toInt() },
                        onValueChangeFinished = {
                            onParamsChanged(draftRoomSize, draftStageWidth, draftWarmth)
                        },
                        valueRange = 10f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("spatial_room_slider")
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Studio Booth", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Live Club", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Concert Hall", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Acoustic Stage Width",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$draftStageWidth%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = draftStageWidth.toFloat(),
                        onValueChange = { draftStageWidth = it.toInt() },
                        onValueChangeFinished = {
                            onParamsChanged(draftRoomSize, draftStageWidth, draftWarmth)
                        },
                        valueRange = 10f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("spatial_width_slider")
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Centered", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Wide Stereo", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("360° Panorama", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Reverberant Warmth",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$draftWarmth%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = draftWarmth.toFloat(),
                        onValueChange = { draftWarmth = it.toInt() },
                        onValueChangeFinished = {
                            onParamsChanged(draftRoomSize, draftStageWidth, draftWarmth)
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("spatial_warmth_slider")
                    )
                }
            }
        }
    }
}
