package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalEclipseColors

/**
 * Step-by-step Interactive Hearing Calibration Wizard.
 * Plays calibrated sine tones across 6 key audiometric frequencies (250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz).
 * User detects their hearing threshold, generating a personalized inverted compensation curve.
 */
@Composable
fun HearingCalibrationDialog(
    onDismiss: () -> Unit,
    onPlayTone: (freqHz: Double, amplitude: Float) -> Unit,
    onStopTone: () -> Unit,
    onApplyCompensation: (testResults: Map<Int, Float>) -> Unit,
    onUpdateToneAmplitude: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current
    val testFrequencies = remember { listOf(250, 500, 1000, 2000, 4000, 8000) }
    var currentStepIndex by rememberSaveable { mutableIntStateOf(0) }
    var toneAmplitude by rememberSaveable { mutableFloatStateOf(0.12f) } // 0.02f to 0.40f
    var isPlayingTone by remember { mutableStateOf(false) }

    // Map of frequency to detected threshold amplitude
    val detectedThresholds = remember { mutableStateMapOf<Int, Float>() }

    val currentFrequency = testFrequencies[currentStepIndex]
    val isLastStep = currentStepIndex == testFrequencies.lastIndex

    // Ensure audio tone stops when dialog leaves composition
    DisposableEffect(Unit) {
        onDispose {
            onStopTone()
        }
    }

    AlertDialog(
        onDismissRequest = {
            onStopTone()
            onDismiss()
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Hearing,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Ear Calibration Wizard",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Frequency ${currentStepIndex + 1} of ${testFrequencies.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Progress Bar
                LinearProgressIndicator(
                    progress = { (currentStepIndex + 1).toFloat() / testFrequencies.size },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Frequency Focus Display Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (currentFrequency >= 1000) "${currentFrequency / 1000} kHz" else "$currentFrequency Hz",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = getFrequencyDescription(currentFrequency),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Play/Test Tone Button
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (isPlayingTone) {
                                    onStopTone()
                                    isPlayingTone = false
                                } else {
                                    onPlayTone(currentFrequency.toDouble(), toneAmplitude)
                                    isPlayingTone = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isPlayingTone) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                contentColor = if (isPlayingTone) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSecondary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("hearing_test_play_button")
                        ) {
                            Icon(
                                imageVector = if (isPlayingTone) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPlayingTone) "Stop Tone" else "Play Test Tone",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Tone Amplitude Threshold Adjustment
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Detection Level",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${(toneAmplitude * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Slider(
                    value = toneAmplitude,
                    onValueChange = {
                        toneAmplitude = it
                        if (isPlayingTone) {
                            if (onUpdateToneAmplitude != null) {
                                onUpdateToneAmplitude(it)
                            } else {
                                onPlayTone(currentFrequency.toDouble(), it)
                            }
                        }
                    },
                    valueRange = 0.02f..0.40f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant
                    ),
                    modifier = Modifier.testTag("hearing_level_slider")
                )

                Text(
                    text = "Adjust until the tone is just barely audible in your earbuds, then confirm.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onStopTone()
                    isPlayingTone = false
                    // Record detected threshold for this band
                    detectedThresholds[currentFrequency] = toneAmplitude

                    if (isLastStep) {
                        onApplyCompensation(detectedThresholds.toMap())
                        onDismiss()
                    } else {
                        currentStepIndex++
                        // Reset starting amplitude for next band
                        toneAmplitude = 0.12f
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("hearing_next_button")
            ) {
                if (isLastStep) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Apply Calibration")
                } else {
                    Text("I Hear It, Next")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onStopTone()
                    onDismiss()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier.testTag("hearing_calibration_dialog")
    )
}

private fun getFrequencyDescription(freqHz: Int): String {
    return when (freqHz) {
        250 -> "Low bass & vocal fundamental warmth"
        500 -> "Mid-bass & human speech vowel core"
        1000 -> "Speech clarity & mid-range focus"
        2000 -> "Consonant intelligibility & presence"
        4000 -> "High speech harmonics & articulation"
        8000 -> "High frequency shimmer & air brilliance"
        else -> "Acoustic frequency band"
    }
}
