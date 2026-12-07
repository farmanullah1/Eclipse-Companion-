package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Locale
import com.example.R
import com.example.domain.AutomationTriggerType
import com.example.domain.EqBand
import com.example.domain.EqPresetCategory
import com.example.domain.EqProfile
import com.example.domain.ProfileAutomationRule
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseSectionLabel
import com.example.ui.components.EclipseSegmentedTabs
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseStatusPill
import com.example.ui.components.EclipseStudioQuickSwitchBar
import com.example.ui.components.EclipseTopBar
import com.example.ui.components.EqMiniSparkline
import com.example.ui.components.eclipseOutlinedTextFieldColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel

private enum class SoundPresetFilter(val label: String) {
    ALL("All"),
    MOOD("Mood"),
    ARTISTS("Artists"),
    CUSTOM("Custom")
}

@Composable
fun SoundSettingsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val activeProfile by viewModel.activeEqProfile.collectAsState()
    val allProfiles by viewModel.savedEqProfiles.collectAsState()
    val automationRules by viewModel.automationRules.collectAsState()
    val activeAutomationRule by viewModel.activeAutomationRule.collectAsState()
    val eclipseColors = LocalEclipseColors.current

    var selectedSoundTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryFilter by rememberSaveable { mutableStateOf(SoundPresetFilter.ALL) }
    val normalizedQuery = searchQuery.trim()
    val filteredProfiles = remember(allProfiles, normalizedQuery, selectedCategoryFilter) {
        allProfiles.filter { preset ->
            val catOk = when (selectedCategoryFilter) {
                SoundPresetFilter.ALL -> true
                SoundPresetFilter.MOOD -> preset.category == EqPresetCategory.MOOD
                SoundPresetFilter.ARTISTS -> preset.category == EqPresetCategory.ARTISTS
                SoundPresetFilter.CUSTOM -> preset.category == EqPresetCategory.CUSTOM
            }
            val queryOk = normalizedQuery.isEmpty() || preset.name.contains(normalizedQuery, ignoreCase = true)
            catOk && queryOk
        }
    }

    val moodPresets = filteredProfiles.filter { it.category == EqPresetCategory.MOOD }
    val artistPresets = filteredProfiles.filter { it.category == EqPresetCategory.ARTISTS }
    val customPresets = filteredProfiles.filter { it.category == EqPresetCategory.CUSTOM }

    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var newPresetName by rememberSaveable { mutableStateOf("") }
    var saveDialogError by rememberSaveable { mutableStateOf<String?>(null) }

    var showRenameDialog by rememberSaveable { mutableStateOf(false) }
    var renameText by rememberSaveable { mutableStateOf("") }
    var renameDialogError by rememberSaveable { mutableStateOf<String?>(null) }

    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("sound_settings_screen")
    ) {
        EclipseTopBar(
            title = stringResource(R.string.title_sound_settings),
            subtitle = if (selectedSoundTab == 0) activeProfile.name else stringResource(R.string.automation_title),
            onBack = { viewModel.navigateBack() },
            trailingIcon = Icons.Default.Refresh,
            trailingContentDescription = "Reset EQ to Flat",
            trailingTestTag = "sound_reset_button",
            onTrailingClick = { viewModel.resetActiveEqProfile() }
        )

        EclipseStudioQuickSwitchBar(
            currentScreen = AppScreen.SOUND_SETTINGS,
            onSelectStudioTab = { viewModel.navigateStudioTab(it) }
        )

        EclipseSegmentedTabs(
            options = listOf("EQ & Presets", "Auto Rules"),
            selectedIndex = selectedSoundTab,
            onSelect = { selectedSoundTab = it },
            testTagPrefix = "sound_tab",
            modifier = Modifier.padding(
                start = EclipseSpacing.ScreenHorizontal,
                end = EclipseSpacing.ScreenHorizontal,
                bottom = EclipseSpacing.ElementGap
            )
        )

        if (selectedSoundTab == 1) {
            AutomationRulesPane(
                rules = automationRules,
                activeRule = activeAutomationRule,
                onToggleRule = { id, enabled -> viewModel.toggleAutomationRule(id, enabled) },
                onUpdateWindow = { id, start, end -> viewModel.updateAutomationRuleWindow(id, start, end) },
                onTestApply = { rule -> viewModel.testApplyAutomationRule(rule) },
                borderWidth = eclipseColors.cardBorderWidth,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = EclipseSpacing.ScreenHorizontal)
            )
        } else {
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
                            .weight(0.52f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        MixerEditorPane(
                            activeProfile = activeProfile,
                            borderWidth = eclipseColors.cardBorderWidth,
                            onNavigateProStudio = { viewModel.navigateTo(AppScreen.EQUALIZER) },
                            onBandChanged = { hz, gain -> viewModel.updateActiveEqBand(hz, gain) },
                            onResetFlat = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.resetActiveEqProfile()
                            },
                            onOpenSave = {
                                newPresetName = "Custom Preset ${allProfiles.count { it.category == EqPresetCategory.CUSTOM } + 1}"
                                saveDialogError = null
                                showSaveDialog = true
                            },
                            onDuplicate = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.duplicateEqProfile(activeProfile)
                            },
                            onOpenRename = {
                                renameText = activeProfile.name
                                renameDialogError = null
                                showRenameDialog = true
                            },
                            onDeleteActive = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.deleteCustomEqProfile(activeProfile.id)
                            }
                        )
                        Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        PresetsCatalogPane(
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            selectedCategory = selectedCategoryFilter,
                            onSelectCategory = { selectedCategoryFilter = it },
                            moodPresets = moodPresets,
                            artistPresets = artistPresets,
                            customPresets = customPresets,
                            activeProfileId = activeProfile.id,
                            borderWidth = eclipseColors.cardBorderWidth,
                            onSelectPreset = { preset ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectEqProfile(preset)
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
                    verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
                ) {
                    MixerEditorPane(
                        activeProfile = activeProfile,
                        borderWidth = eclipseColors.cardBorderWidth,
                        onNavigateProStudio = { viewModel.navigateTo(AppScreen.EQUALIZER) },
                        onBandChanged = { hz, gain -> viewModel.updateActiveEqBand(hz, gain) },
                        onResetFlat = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.resetActiveEqProfile()
                        },
                        onOpenSave = {
                            newPresetName = "Custom Preset ${allProfiles.count { it.category == EqPresetCategory.CUSTOM } + 1}"
                            saveDialogError = null
                            showSaveDialog = true
                        },
                        onDuplicate = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.duplicateEqProfile(activeProfile)
                        },
                        onOpenRename = {
                            renameText = activeProfile.name
                            renameDialogError = null
                            showRenameDialog = true
                        },
                        onDeleteActive = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.deleteCustomEqProfile(activeProfile.id)
                        }
                    )
                    PresetsCatalogPane(
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it },
                        selectedCategory = selectedCategoryFilter,
                        onSelectCategory = { selectedCategoryFilter = it },
                        moodPresets = moodPresets,
                        artistPresets = artistPresets,
                        customPresets = customPresets,
                        activeProfileId = activeProfile.id,
                        borderWidth = eclipseColors.cardBorderWidth,
                        onSelectPreset = { preset ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectEqProfile(preset)
                        }
                    )
                    Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
                }
            }
        }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = {
                saveDialogError = null
                showSaveDialog = false
            },
            title = {
                Text(
                    text = "Save Custom Preset",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column {
                    Text(
                        text = "Enter a name for this 10-band tuning curve:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newPresetName,
                        onValueChange = {
                            newPresetName = it
                            saveDialogError = null
                        },
                        singleLine = true,
                        isError = saveDialogError != null,
                        supportingText = saveDialogError?.let { err -> { Text(err, color = MaterialTheme.colorScheme.error) } },
                        colors = eclipseOutlinedTextFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = newPresetName.trim()
                        if (cleaned.isEmpty()) {
                            saveDialogError = "Preset name cannot be blank"
                        } else {
                            viewModel.saveCustomEqProfile(cleaned)
                            newPresetName = ""
                            saveDialogError = null
                            showSaveDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        saveDialogError = null
                        showSaveDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                ) {
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = {
                renameDialogError = null
                showRenameDialog = false
            },
            title = {
                Text(
                    text = "Rename Custom Preset",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = {
                        renameText = it
                        renameDialogError = null
                    },
                    singleLine = true,
                    isError = renameDialogError != null,
                    supportingText = renameDialogError?.let { err -> { Text(err, color = MaterialTheme.colorScheme.error) } },
                    colors = eclipseOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = renameText.trim()
                        if (cleaned.isEmpty()) {
                            renameDialogError = "Preset name cannot be blank"
                        } else {
                            viewModel.renameCustomEqProfile(activeProfile.id, cleaned)
                            renameDialogError = null
                            showRenameDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        renameDialogError = null
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                ) {
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MixerEditorPane(
    activeProfile: EqProfile,
    borderWidth: Dp,
    onNavigateProStudio: () -> Unit,
    onBandChanged: (Int, Float) -> Unit,
    onResetFlat: () -> Unit,
    onOpenSave: () -> Unit,
    onDuplicate: () -> Unit,
    onOpenRename: () -> Unit,
    onDeleteActive: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Equalizer Curve",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            TextButton(
                onClick = onNavigateProStudio,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.Equalizer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Pro Studio",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(EclipseSpacing.CardRadius))
                .background(MaterialTheme.colorScheme.surface)
                .border(borderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(EclipseSpacing.CardRadius))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            EqCurveGraph(bands = activeProfile.bands)
        }

        EclipseMinimalCard {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "32Hz – 16kHz • Double-tap band for 0 dB",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "±12 dB Range",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(265.dp)
            ) {
                val bandCount = activeProfile.bands.size.coerceAtLeast(1)
                val bandWidth = maxOf(48.dp, maxWidth / bandCount)
                val needsScroll = maxWidth < (48.dp * bandCount)
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (needsScroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
                    horizontalArrangement = if (needsScroll) Arrangement.spacedBy(2.dp) else Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    activeProfile.bands.forEach { band ->
                        CustomVerticalEqSlider(
                            band = band,
                            onGainChanged = { newGain -> onBandChanged(band.centerHz, newGain) },
                            modifier = Modifier.width(bandWidth)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth >= 290.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                    ) {
                        OutlinedButton(
                            onClick = onResetFlat,
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Flat (0 dB)",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = onOpenSave,
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            modifier = Modifier
                                .weight(1.2f)
                                .heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Save Preset",
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                    ) {
                        OutlinedButton(
                            onClick = onResetFlat,
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Flat (0 dB)", style = MaterialTheme.typography.labelMedium)
                        }

                        Button(
                            onClick = onOpenSave,
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            modifier = Modifier.heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Preset", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(EclipseSpacing.ChipGap))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val canFitRow = maxWidth >= 320.dp
                if (canFitRow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                    ) {
                        OutlinedButton(
                            onClick = onDuplicate,
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("eq_duplicate_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.eq_duplicate),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (activeProfile.isUserEditable) {
                            OutlinedButton(
                                onClick = onOpenRename,
                                shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("eq_rename_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.eq_rename),
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = onDeleteActive,
                                shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                                border = BorderStroke(borderWidth, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .heightIn(min = 48.dp)
                                    .testTag("eq_delete_active_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Delete",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                    ) {
                        OutlinedButton(
                            onClick = onDuplicate,
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("eq_duplicate_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.eq_duplicate), style = MaterialTheme.typography.labelMedium)
                        }

                        if (activeProfile.isUserEditable) {
                            OutlinedButton(
                                onClick = onOpenRename,
                                shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("eq_rename_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.eq_rename), style = MaterialTheme.typography.labelMedium)
                            }

                            OutlinedButton(
                                onClick = onDeleteActive,
                                shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                                border = BorderStroke(borderWidth, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("eq_delete_active_button")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delete", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetsCatalogPane(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedCategory: SoundPresetFilter,
    onSelectCategory: (SoundPresetFilter) -> Unit,
    moodPresets: List<EqProfile>,
    artistPresets: List<EqProfile>,
    customPresets: List<EqProfile>,
    activeProfileId: String,
    borderWidth: Dp,
    onSelectPreset: (EqProfile) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)) {
        Text(
            text = "Signature Presets",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchChange("") },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            placeholder = {
                Text(
                    text = stringResource(R.string.eq_search_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            colors = eclipseOutlinedTextFieldColors(),
            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("eq_preset_search")
        )

        EclipseFilterBar(scrollable = true) {
            SoundPresetFilter.entries.forEach { cat ->
                EclipseFilterChip(
                    label = cat.label,
                    selected = selectedCategory == cat,
                    onClick = { onSelectCategory(cat) },
                    showCheckWhenSelected = true,
                    testTag = "sound_preset_filter_${cat.name.lowercase(Locale.US)}"
                )
            }
        }

        if (moodPresets.isNotEmpty()) {
            Text(
                text = "Mood & Acoustic Tuning",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PresetGrid(
                presets = moodPresets,
                selectedId = activeProfileId,
                borderWidth = borderWidth,
                onSelect = onSelectPreset
            )
        }

        if (artistPresets.isNotEmpty()) {
            Text(
                text = "Genre & Artist Profiles",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PresetGrid(
                presets = artistPresets,
                selectedId = activeProfileId,
                borderWidth = borderWidth,
                onSelect = onSelectPreset
            )
        }

        if (selectedCategory == SoundPresetFilter.ALL || selectedCategory == SoundPresetFilter.CUSTOM) {
            Text(
                text = "Custom Profiles",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (customPresets.isEmpty()) {
                Text(
                    text = if (searchQuery.isBlank()) "Save or duplicate any curve to build your own preset library." else "No custom presets match \"$searchQuery\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                PresetGrid(
                    presets = customPresets,
                    selectedId = activeProfileId,
                    borderWidth = borderWidth,
                    onSelect = onSelectPreset
                )
            }
        }
    }
}

@Composable
private fun CustomVerticalEqSlider(
    band: EqBand,
    onGainChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var componentHeightPx by remember { mutableFloatStateOf(160f) }
    val onGainUpdated by rememberUpdatedState(onGainChanged)
    val currentGain by rememberUpdatedState(band.gainDb)
    var dragGain by remember(band.centerHz) { mutableFloatStateOf(band.gainDb) }

    val formattedGainDesc = String.format(Locale.US, "%.1f dB", band.gainDb)

    Column(
        modifier = modifier
            .semantics {
                contentDescription = "${band.displayFrequency} Hz band"
                stateDescription = formattedGainDesc
                customActions = listOf(
                    CustomAccessibilityAction("Increase gain by 0.5 dB") {
                        val next = (band.gainDb + 0.5f).coerceIn(EqProfile.MIN_GAIN_DB, EqProfile.MAX_GAIN_DB)
                        onGainUpdated(next)
                        true
                    },
                    CustomAccessibilityAction("Decrease gain by 0.5 dB") {
                        val next = (band.gainDb - 0.5f).coerceIn(EqProfile.MIN_GAIN_DB, EqProfile.MAX_GAIN_DB)
                        onGainUpdated(next)
                        true
                    },
                    CustomAccessibilityAction("Reset to 0 dB") {
                        onGainUpdated(0.0f)
                        true
                    }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable(role = Role.Button) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val next = (band.gainDb + 0.5f).coerceIn(EqProfile.MIN_GAIN_DB, EqProfile.MAX_GAIN_DB)
                    onGainUpdated(next)
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Increase ${band.displayFrequency}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        val gainText = if (band.gainDb > 0) "+${String.format(Locale.US, "%.1f", band.gainDb)}"
        else if (band.gainDb < 0) String.format(Locale.US, "%.1f", band.gainDb)
        else "0.0"

        Text(
            text = gainText,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = when {
                band.gainDb > 0f -> MaterialTheme.colorScheme.primary
                band.gainDb < 0f -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .onSizeChanged { componentHeightPx = it.height.toFloat() }
                .pointerInput(band.centerHz) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            dragGain = currentGain
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val height = if (componentHeightPx > 0) componentHeightPx else 126f
                            val dbPerPx = 24.0f / height
                            val deltaDb = -dragAmount * dbPerPx
                            val prevRounded = Math.round(dragGain * 2) / 2.0f
                            dragGain = (dragGain + deltaDb).coerceIn(EqProfile.MIN_GAIN_DB, EqProfile.MAX_GAIN_DB)
                            val rounded = Math.round(dragGain * 2) / 2.0f
                            if (rounded != prevRounded) {
                                if ((prevRounded > 0f && rounded <= 0f) || (prevRounded < 0f && rounded >= 0f) || (rounded == 0f && prevRounded != 0f)) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onGainUpdated(rounded)
                            }
                        }
                    )
                }
                .pointerInput(band.centerHz) {
                    detectTapGestures(
                        onDoubleTap = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onGainUpdated(0.0f)
                        },
                        onTap = { offset ->
                            val height = if (componentHeightPx > 0) componentHeightPx else 126f
                            val fraction = (offset.y / height).coerceIn(0f, 1f)
                            val clickedGain = 12.0f - (fraction * 24.0f)
                            val rounded = Math.round(clickedGain * 2) / 2.0f
                            onGainUpdated(rounded)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(116.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )

            Box(
                modifier = Modifier
                    .width(14.dp)
                    .height(2.dp)
                    .background(MaterialTheme.colorScheme.outline)
            )

            val normalizedFraction = ((12.0f - band.gainDb) / 24.0f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                val thumbYOffset = (100.dp * normalizedFraction)
                Box(
                    modifier = Modifier
                        .padding(top = thumbYOffset)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(
                            if (band.gainDb != 0f) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clickable(role = Role.Button) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val next = (band.gainDb - 0.5f).coerceIn(EqProfile.MIN_GAIN_DB, EqProfile.MAX_GAIN_DB)
                    onGainUpdated(next)
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Decrease ${band.displayFrequency}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Text(
            text = band.displayFrequency,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun EqCurveGraph(
    bands: List<EqBand>,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.surfaceVariant
    val zeroLineColor = MaterialTheme.colorScheme.outline
    val lineColor = MaterialTheme.colorScheme.primary
    val fillTop = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
    val nodeStroke = MaterialTheme.colorScheme.surface

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val midY = height / 2f

        val line6Plus = height * (6f / 24f)
        val line6Minus = height * (18f / 24f)

        drawLine(gridColor, Offset(0f, line6Plus), Offset(width, line6Plus), strokeWidth = 1.dp.toPx())
        drawLine(zeroLineColor, Offset(0f, midY), Offset(width, midY), strokeWidth = 1.5.dp.toPx())
        drawLine(gridColor, Offset(0f, line6Minus), Offset(width, line6Minus), strokeWidth = 1.dp.toPx())

        if (bands.isEmpty()) return@Canvas

        val stepX = if (bands.size > 1) width / (bands.size - 1) else width
        val points = bands.mapIndexed { index, band ->
            val normY = (12f - band.gainDb) / 24f
            val y = (normY * (height - 16f)) + 8f
            Offset(index * stepX, y)
        }

        val path = Path()
        val fillPath = Path()

        path.moveTo(points.first().x, points.first().y)
        fillPath.moveTo(points.first().x, height)
        fillPath.lineTo(points.first().x, points.first().y)

        for (i in 0 until points.size - 1) {
            val p0 = if (i > 0) points[i - 1] else points[i]
            val p1 = points[i]
            val p2 = points[i + 1]
            val p3 = if (i + 2 < points.size) points[i + 2] else p2

            val cp1x = p1.x + (p2.x - p0.x) * 0.25f
            val cp1y = p1.y + (p2.y - p0.y) * 0.25f
            val cp2x = p2.x - (p3.x - p1.x) * 0.25f
            val cp2y = p2.y - (p3.y - p1.y) * 0.25f

            path.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
            fillPath.cubicTo(cp1x, cp1y, cp2x, cp2y, p2.x, p2.y)
        }

        fillPath.lineTo(points.last().x, height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(fillTop, Color.Transparent),
                startY = 0f,
                endY = height
            )
        )

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        points.forEach { pt ->
            drawCircle(nodeStroke, radius = 4.5.dp.toPx(), center = pt)
            drawCircle(lineColor, radius = 3.dp.toPx(), center = pt)
        }
    }
}

@Composable
private fun PresetGrid(
    presets: List<EqProfile>,
    selectedId: String,
    borderWidth: Dp,
    onSelect: (EqProfile) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 320.dp) 3 else 2
        val chunked = presets.chunked(columns)
        Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)) {
            for (row in chunked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                ) {
                    for (preset in row) {
                        PresetTile(
                            profile = preset,
                            isSelected = preset.id == selectedId,
                            borderWidth = borderWidth,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelect(preset) }
                        )
                    }
                    repeat(columns - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetTile(
    profile: EqProfile,
    isSelected: Boolean,
    borderWidth: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "preset_bg"
    )

    val textColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "preset_text"
    )

    val borderCol = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val lineColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .heightIn(min = 74.dp)
            .clip(RoundedCornerShape(EclipseSpacing.ControlRadius))
            .background(bgColor)
            .border(borderWidth, borderCol, RoundedCornerShape(EclipseSpacing.ControlRadius))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EqMiniSparkline(
                bands = profile.bands,
                lineColor = lineColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
            )

            Text(
                text = profile.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AutomationRulesPane(
    rules: List<ProfileAutomationRule>,
    activeRule: ProfileAutomationRule?,
    onToggleRule: (String, Boolean) -> Unit,
    onUpdateWindow: (String, Int, Int) -> Unit,
    onTestApply: (ProfileAutomationRule) -> Unit,
    borderWidth: Dp,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val scheduleWindows = remember {
        listOf(
            Triple(6, 9, "06–09"),
            Triple(7, 10, "07–10"),
            Triple(9, 17, "09–17"),
            Triple(10, 17, "10–17"),
            Triple(21, 6, "21–06")
        )
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .testTag("automation_rules_pane"),
        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
    ) {
        EclipseMinimalCard(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            borderColor = if (activeRule != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EclipseSectionLabel(
                    text = stringResource(R.string.automation_title).uppercase(Locale.US),
                    modifier = Modifier.weight(1f)
                )
                EclipseStatusPill(
                    text = activeRule?.name ?: "Standby",
                    accentColor = if (activeRule != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    containerColor = MaterialTheme.colorScheme.surface,
                    borderColor = if (activeRule != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.automation_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        rules.forEach { rule ->
            val isRunningNow = activeRule?.id == rule.id
            EclipseMinimalCard(
                borderColor = if (isRunningNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.testTag("automation_rule_card_${rule.id}")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = rule.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = rule.enabled,
                        onCheckedChange = { checked ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleRule(rule.id, checked)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("automation_toggle_${rule.id}")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
                    verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                ) {
                    val triggerLabel = when (rule.triggerType) {
                        AutomationTriggerType.SCHEDULE -> String.format(Locale.US, "%02d:00–%02d:00", rule.startHour, rule.endHour)
                        AutomationTriggerType.VOICE_CALL -> "During Calls"
                        AutomationTriggerType.MEDIA_PLAYBACK -> "Media Active"
                    }
                    EclipseStatusPill(
                        text = triggerLabel,
                        mono = rule.triggerType == AutomationTriggerType.SCHEDULE,
                        accentColor = if (rule.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    EclipseStatusPill(
                        text = "${rule.targetMode.displayName} • ${rule.ancStrengthPercent}%",
                        mono = true
                    )
                    EclipseStatusPill(
                        text = rule.targetScene.displayName
                    )
                }

                if (rule.triggerType == AutomationTriggerType.SCHEDULE) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Active Hours Window",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    EclipseFilterBar(scrollable = true) {
                        scheduleWindows.forEach { (start, end, label) ->
                            val selected = rule.startHour == start && rule.endHour == end
                            EclipseFilterChip(
                                label = label,
                                selected = selected,
                                onClick = { onUpdateWindow(rule.id, start, end) },
                                showCheckWhenSelected = false,
                                testTag = "automation_window_${rule.id}_${start}_${end}"
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onTestApply(rule)
                        },
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("automation_test_${rule.id}")
                    ) {
                        Text("Test Rule Now", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
    }
}

