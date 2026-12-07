package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.EarbudSide
import com.example.domain.TouchAction
import com.example.domain.TouchControlBundle
import com.example.domain.TouchGesture
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSpacing
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TouchSettingsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val draftSettings by viewModel.draftTouchSettings.collectAsState()
    var selectedSide by rememberSaveable { mutableStateOf(EarbudSide.LEFT) }
    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current

    val activeConfig = if (selectedSide == EarbudSide.LEFT) draftSettings.leftConfig else draftSettings.rightConfig

    var selectedGestureForEdit by rememberSaveable { mutableStateOf<TouchGesture?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()

    var simulatedEventText by remember { mutableStateOf<String?>(null) }
    var simulatedActionName by remember { mutableStateOf<String?>(null) }
    var simulatorClearJob by remember { mutableStateOf<Job?>(null) }

    EclipseScreenScaffold(
        title = stringResource(R.string.title_touch_settings),
        onBack = { viewModel.navigateBack() },
        trailingIcon = Icons.Default.Refresh,
        trailingContentDescription = "Reset Touch Defaults",
        trailingTestTag = "touch_reset_button",
        onTrailingClick = { viewModel.resetTouchSettingsToDefault() },
        modifier = modifier.testTag("touch_settings_screen")
    ) {
        val sideAndBundlesPane: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)) {
                Column {
                    Text(
                        text = "Select Earbud",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Choose Left or Right earbud, then customize each tap gesture",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(EclipseSpacing.ElementGap))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)
                    ) {
                        EarbudSideCard(
                            side = EarbudSide.LEFT,
                            isSelected = selectedSide == EarbudSide.LEFT,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedSide = EarbudSide.LEFT
                            }
                        )
                        EarbudSideCard(
                            side = EarbudSide.RIGHT,
                            isSelected = selectedSide == EarbudSide.RIGHT,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedSide = EarbudSide.RIGHT
                            }
                        )
                    }
                }

                EclipseMinimalCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.touch_bundles_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.touch_bundles_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(EclipseSpacing.ElementGap))

                    EclipseFilterBar(scrollable = false) {
                        TouchControlBundle.entries.forEach { bundle ->
                            val isMatch = draftSettings.leftConfig == bundle.leftConfig &&
                                draftSettings.rightConfig == bundle.rightConfig
                            EclipseFilterChip(
                                label = bundle.displayName,
                                selected = isMatch,
                                onClick = { viewModel.applyTouchBundle(bundle) },
                                showCheckWhenSelected = true,
                                testTag = "touch_bundle_${bundle.name.lowercase(Locale.US)}"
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
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.TouchApp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Gesture Test Simulator",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Interactive",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tap, double-tap, or press & hold below to preview feedback:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 84.dp)
                            .clip(RoundedCornerShape(EclipseSpacing.ControlRadius))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(EclipseSpacing.ControlRadius))
                            .pointerInput(selectedSide, activeConfig) {
                                val scheduleClear = {
                                    simulatorClearJob?.cancel()
                                    simulatorClearJob = coroutineScope.launch {
                                        delay(2500)
                                        simulatedEventText = null
                                    }
                                }
                                detectTapGestures(
                                    onTap = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        simulatedEventText = "Single Tap on ${selectedSide.displayName}"
                                        simulatedActionName = activeConfig.oneTap.displayName
                                        scheduleClear()
                                    },
                                    onDoubleTap = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        simulatedEventText = "Double Tap on ${selectedSide.displayName}"
                                        simulatedActionName = activeConfig.twoTap.displayName
                                        scheduleClear()
                                    },
                                    onLongPress = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        simulatedEventText = "Tap & Hold on ${selectedSide.displayName}"
                                        simulatedActionName = activeConfig.tapAndHold.displayName
                                        scheduleClear()
                                    }
                                )
                            }
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (simulatedEventText != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = simulatedEventText ?: "",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Action Triggered: ${simulatedActionName ?: ""}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        } else {
                            Text(
                                text = "Touch Here to Test (${selectedSide.displayName} Earbud)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        val gestureListPane: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)) {
                EclipseMinimalCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Gestures",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        TextButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val otherSide = if (selectedSide == EarbudSide.LEFT) EarbudSide.RIGHT else EarbudSide.LEFT
                                val otherConfig = if (otherSide == EarbudSide.LEFT) draftSettings.leftConfig else draftSettings.rightConfig
                                TouchGesture.entries.forEach { gesture ->
                                    viewModel.updateDraftTouchAction(selectedSide, gesture, otherConfig.getActionFor(gesture))
                                }
                                viewModel.showNotification("Copied mappings from ${otherSide.displayName} earbud")
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Mirror Other",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    GestureRowItem(
                        gesture = TouchGesture.ONE_TAP,
                        badgeLabel = "1x",
                        currentAction = activeConfig.oneTap,
                        onClick = { selectedGestureForEdit = TouchGesture.ONE_TAP }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    GestureRowItem(
                        gesture = TouchGesture.TWO_TAP,
                        badgeLabel = "2x",
                        currentAction = activeConfig.twoTap,
                        onClick = { selectedGestureForEdit = TouchGesture.TWO_TAP }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    GestureRowItem(
                        gesture = TouchGesture.THREE_TAP,
                        badgeLabel = "3x",
                        currentAction = activeConfig.threeTap,
                        onClick = { selectedGestureForEdit = TouchGesture.THREE_TAP }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    GestureRowItem(
                        gesture = TouchGesture.TAP_AND_HOLD,
                        badgeLabel = "Hold",
                        currentAction = activeConfig.tapAndHold,
                        onClick = { selectedGestureForEdit = TouchGesture.TAP_AND_HOLD }
                    )
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.applyTouchSettings()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("apply_touch_settings_button"),
                    shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.touch_apply_cta), style = MaterialTheme.typography.labelLarge)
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
                    Box(modifier = Modifier.weight(1f)) { sideAndBundlesPane() }
                    Box(modifier = Modifier.weight(1f)) { gestureListPane() }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)) {
                    sideAndBundlesPane()
                    gestureListPane()
                }
            }
        }
    }

    if (selectedGestureForEdit != null) {
        val gesture = selectedGestureForEdit!!
        val currentAction = activeConfig.getActionFor(gesture)

        ModalBottomSheet(
            onDismissRequest = { selectedGestureForEdit = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Map ${gesture.displayName} (${selectedSide.displayName} Earbud)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Select what occurs when this gesture is detected:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TouchAction.entries.forEach { action ->
                        val isSelected = action == currentAction
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(EclipseSpacing.ControlRadius))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    if (isSelected) maxOf(1.5.dp, eclipseColors.cardBorderWidth) else eclipseColors.cardBorderWidth,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(EclipseSpacing.ControlRadius)
                                )
                                .clickable(role = Role.RadioButton) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.updateDraftTouchAction(selectedSide, gesture, action)
                                    selectedGestureForEdit = null
                                }
                                .padding(12.dp)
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
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = getActionIcon(action),
                                            contentDescription = null,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = action.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = action.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun EarbudSideCard(
    side: EarbudSide,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val eclipseColors = LocalEclipseColors.current
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "earbud_side_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "earbud_side_bg"
    )

    Box(
        modifier = modifier
            .heightIn(min = 120.dp)
            .clip(RoundedCornerShape(EclipseSpacing.CardRadius))
            .background(bgColor)
            .border(
                if (isSelected) maxOf(1.5.dp, eclipseColors.cardBorderWidth) else eclipseColors.cardBorderWidth,
                borderColor,
                RoundedCornerShape(EclipseSpacing.CardRadius)
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { selected = isSelected }
            .padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Hearing,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${side.displayName} Earbud",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                if (isSelected) {
                    Text(
                        text = "Configuring",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

@Composable
private fun GestureRowItem(
    gesture: TouchGesture,
    badgeLabel: String,
    currentAction: TouchAction,
    onClick: () -> Unit
) {
    val eclipseColors = LocalEclipseColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(EclipseSpacing.ControlRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(EclipseSpacing.ControlRadius))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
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
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = badgeLabel,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = gesture.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = currentAction.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = currentAction.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

private fun getActionIcon(action: TouchAction): ImageVector {
    return when (action) {
        TouchAction.NO_ACTION -> Icons.Default.TouchApp
        TouchAction.ANC_SWITCHING -> Icons.Default.GraphicEq
        TouchAction.PLAY_PAUSE -> Icons.Default.PlayArrow
        TouchAction.NEXT_TRACK -> Icons.Default.FastForward
        TouchAction.PREVIOUS_TRACK -> Icons.Default.FastRewind
        TouchAction.VOLUME_UP -> Icons.AutoMirrored.Filled.VolumeUp
        TouchAction.VOLUME_DOWN -> Icons.AutoMirrored.Filled.VolumeDown
        TouchAction.VOICE_ASSISTANT -> Icons.Default.Mic
        TouchAction.GAMING_MODE -> Icons.Default.SportsEsports
    }
}
