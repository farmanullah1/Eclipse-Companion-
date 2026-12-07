package com.example.ui.screens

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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.R
import com.example.domain.EqBand
import com.example.domain.EqPresetCategory
import com.example.domain.EqProfile
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseStudioQuickSwitchBar
import com.example.ui.components.EclipseTopBar
import com.example.ui.components.eclipseOutlinedTextFieldColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.random.Random

private enum class EqStudioCategoryFilter(val label: String) {
    ALL("All"),
    MOOD("Mood"),
    ARTISTS("Artists"),
    CUSTOM("Custom")
}

/**
 * 10-Band Equalizer Screen with real-time spectrum, audio enhancement controls,
 * A/B bypass, preset import/export, 0 dB haptic detent, and landscape studio mixer.
 */
@Composable
fun EqualizerScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val activeProfile by viewModel.activeEqProfile.collectAsState()
    val savedProfiles by viewModel.savedEqProfiles.collectAsState()
    val isAbBypassActive by viewModel.isAbBypassActive.collectAsState()
    val bassBoostEnabled by viewModel.bassBoostEnabled.collectAsState()
    val bassBoostLevel by viewModel.bassBoostLevel.collectAsState()
    val virtualizerEnabled by viewModel.virtualizerEnabled.collectAsState()
    val virtualizerLevel by viewModel.virtualizerLevel.collectAsState()
    val eqImportError by viewModel.eqImportError.collectAsState()

    var showHearingWizard by rememberSaveable { mutableStateOf(false) }

    EqualizerScreenContent(
        activeProfile = activeProfile,
        savedProfiles = savedProfiles,
        isAbBypassActive = isAbBypassActive,
        bassBoostEnabled = bassBoostEnabled,
        bassBoostLevel = bassBoostLevel,
        virtualizerEnabled = virtualizerEnabled,
        virtualizerLevel = virtualizerLevel,
        eqImportError = eqImportError,
        onClearImportError = { viewModel.clearEqImportError() },
        onBandGainChanged = { centerHz, gain ->
            viewModel.updateActiveEqBand(centerHz, gain)
        },
        onResetFlat = {
            viewModel.resetActiveEqProfile()
        },
        onToggleAbBypass = {
            viewModel.toggleAbBypass()
        },
        onSetBassBoost = { enabled, level ->
            viewModel.setBassBoost(enabled, level)
        },
        onSetVirtualizer = { enabled, level ->
            viewModel.setVirtualizer(enabled, level)
        },
        onSelectProfile = { profile ->
            viewModel.selectEqProfile(profile)
        },
        onSaveCustomProfile = { name ->
            viewModel.saveCustomEqProfile(name)
        },
        onDuplicateProfile = { profile ->
            viewModel.duplicateEqProfile(profile)
        },
        onRenameProfile = { id, newName ->
            viewModel.renameCustomEqProfile(id, newName)
        },
        onDeleteProfile = { id ->
            viewModel.deleteCustomEqProfile(id)
        },
        onExportPresets = {
            viewModel.exportCustomProfilesJson()
        },
        onImportPresets = { json, onResult ->
            viewModel.importCustomProfilesJson(json, onResult)
        },
        onOpenHearingWizard = {
            showHearingWizard = true
        },
        quickSwitchBar = {
            EclipseStudioQuickSwitchBar(
                currentScreen = AppScreen.EQUALIZER,
                onSelectStudioTab = { viewModel.navigateStudioTab(it) }
            )
        },
        onBack = {
            viewModel.navigateBack()
        },
        modifier = modifier
    )

    if (showHearingWizard) {
        HearingCalibrationDialog(
            onDismiss = { showHearingWizard = false },
            onPlayTone = { freq, amp -> viewModel.playHearingTone(freq, amp) },
            onUpdateToneAmplitude = { amp -> viewModel.updateHearingToneAmplitude(amp) },
            onStopTone = { viewModel.stopHearingTone() },
            onApplyCompensation = { results -> viewModel.applyHearingTestCompensation(results) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreenContent(
    activeProfile: EqProfile,
    savedProfiles: List<EqProfile> = emptyList(),
    isAbBypassActive: Boolean = false,
    bassBoostEnabled: Boolean = false,
    bassBoostLevel: Int = 50,
    virtualizerEnabled: Boolean = false,
    virtualizerLevel: Int = 50,
    eqImportError: String? = null,
    onClearImportError: (() -> Unit)? = null,
    onBandGainChanged: (centerHz: Int, gainDb: Float) -> Unit,
    onResetFlat: () -> Unit,
    onToggleAbBypass: () -> Unit,
    onSetBassBoost: (Boolean, Int) -> Unit,
    onSetVirtualizer: (Boolean, Int) -> Unit,
    onSelectProfile: ((EqProfile) -> Unit)? = null,
    onSaveCustomProfile: ((name: String) -> Unit)? = null,
    onDuplicateProfile: ((EqProfile) -> Unit)? = null,
    onRenameProfile: ((profileId: String, newName: String) -> Unit)? = null,
    onDeleteProfile: ((profileId: String) -> Unit)? = null,
    onExportPresets: (() -> String)? = null,
    onImportPresets: ((String, (Boolean) -> Unit) -> Unit)? = null,
    onOpenHearingWizard: (() -> Unit)? = null,
    quickSwitchBar: (@Composable () -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val eclipseColors = LocalEclipseColors.current

    var showSaveDialog by rememberSaveable { mutableStateOf(false) }
    var showRenameDialog by rememberSaveable { mutableStateOf(false) }
    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var customPresetName by rememberSaveable { mutableStateOf("") }
    var saveDialogError by rememberSaveable { mutableStateOf<String?>(null) }
    var renamePresetText by rememberSaveable { mutableStateOf("") }
    var renameDialogError by rememberSaveable { mutableStateOf<String?>(null) }
    var presetSearchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryFilter by rememberSaveable { mutableStateOf(EqStudioCategoryFilter.ALL) }
    var exportedJsonText by rememberSaveable { mutableStateOf("") }
    var importJsonText by rememberSaveable { mutableStateOf("") }
    var localImportError by rememberSaveable { mutableStateOf<String?>(null) }

    val filteredSavedProfiles = remember(savedProfiles, presetSearchQuery, selectedCategoryFilter) {
        val q = presetSearchQuery.trim()
        savedProfiles.filter { preset ->
            val catMatch = when (selectedCategoryFilter) {
                EqStudioCategoryFilter.ALL -> true
                EqStudioCategoryFilter.MOOD -> preset.category == EqPresetCategory.MOOD
                EqStudioCategoryFilter.ARTISTS -> preset.category == EqPresetCategory.ARTISTS
                EqStudioCategoryFilter.CUSTOM -> preset.category == EqPresetCategory.CUSTOM
            }
            val queryMatch = q.isEmpty() || preset.name.contains(q, ignoreCase = true)
            catMatch && queryMatch
        }
    }

    val spectrumLevels = remember { mutableStateListOf(0.2f, 0.25f, 0.3f, 0.35f, 0.4f, 0.38f, 0.32f, 0.28f, 0.24f, 0.2f) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentBands by rememberUpdatedState(activeProfile.bands)

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(45)
                val bandsSnapshot = currentBands
                for (i in 0 until minOf(10, bandsSnapshot.size)) {
                    val bandGain = bandsSnapshot[i].gainDb
                    val base = ((bandGain + 12f) / 24f) * 0.45f + 0.15f
                    val jitter = (Random.nextFloat() * 0.28f)
                    val target = (base + jitter).coerceIn(0.08f, 0.98f)
                    spectrumLevels[i] = spectrumLevels[i] * 0.6f + target * 0.4f
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWide = maxWidth >= 600.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = EclipseSpacing.ScreenHorizontal, vertical = EclipseSpacing.TopBarTopPadding)
                    .testTag("landscape_studio_mixer"),
                horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.38f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)
                ) {
                    EclipseTopBar(
                        title = "Studio Console",
                        subtitle = if (isAbBypassActive) "A/B: Flat 0 dB" else activeProfile.name,
                        onBack = onBack,
                        backTestTag = "eq_back_button",
                        trailingIcon = Icons.Default.Refresh,
                        trailingContentDescription = "Reset Flat",
                        trailingTestTag = "eq_reset_button",
                        onTrailingClick = onResetFlat
                    )

                    quickSwitchBar?.invoke()

                    EclipseMinimalCard(
                        modifier = Modifier.height(104.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        FrequencyResponseSpline(bands = activeProfile.bands, spectrumLevels = spectrumLevels)
                    }

                    ABComparePill(
                        isAbBypassActive = isAbBypassActive,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleAbBypass()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    AudioEnhancementsCard(
                        bassBoostEnabled = bassBoostEnabled,
                        bassBoostLevel = bassBoostLevel,
                        virtualizerEnabled = virtualizerEnabled,
                        virtualizerLevel = virtualizerLevel,
                        onSetBassBoost = onSetBassBoost,
                        onSetVirtualizer = onSetVirtualizer,
                        compact = false
                    )

                    if (onOpenHearingWizard != null) {
                        OutlinedButton(
                            onClick = onOpenHearingWizard,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Hearing,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Calibrate My Ears",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
                }

                Card(
                    modifier = Modifier
                        .weight(0.62f)
                        .fillMaxHeight(),
                    shape = RoundedCornerShape(EclipseSpacing.CardRadius),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "10-CHANNEL HARDWARE FADERS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = activeProfile.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        TenBandSliderLayout(
                            bands = activeProfile.bands,
                            spectrumLevels = spectrumLevels,
                            onGainChanged = onBandGainChanged,
                            isLandscape = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        PresetControlRow(
                            onSavePreset = {
                                customPresetName = "Custom Studio EQ"
                                saveDialogError = null
                                showSaveDialog = true
                            },
                            onExport = {
                                if (onExportPresets != null) {
                                    exportedJsonText = onExportPresets()
                                    showExportDialog = true
                                }
                            },
                            onImport = {
                                importJsonText = ""
                                localImportError = null
                                onClearImportError?.invoke()
                                showImportDialog = true
                            }
                        )
                    }
                }
            }
        } else {
            val scrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .testTag("equalizer_screen")
            ) {
                EclipseTopBar(
                    title = stringResource(R.string.title_equalizer_studio),
                    subtitle = if (isAbBypassActive) "A/B: Flat 0 dB Reference" else activeProfile.name,
                    onBack = onBack,
                    backTestTag = "eq_back_button",
                    trailingIcon = Icons.Default.Refresh,
                    trailingContentDescription = "Reset EQ to 0 dB Flat",
                    trailingTestTag = "eq_reset_button",
                    onTrailingClick = onResetFlat
                )

                quickSwitchBar?.invoke()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = EclipseSpacing.ScreenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
                ) {
                    EclipseMinimalCard(
                        modifier = Modifier
                            .height(125.dp)
                            .testTag("eq_curve_card"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        FrequencyResponseSpline(bands = activeProfile.bands, spectrumLevels = spectrumLevels)
                    }

                    ABComparePill(
                        isAbBypassActive = isAbBypassActive,
                        onToggle = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleAbBypass()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    EclipseMinimalCard(
                        modifier = Modifier.testTag("ten_band_slider_card"),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 14.dp)
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "10 BANDS • DOUBLE-TAP FOR 0 dB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "±12 dB • 0.5 dB Steps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        TenBandSliderLayout(
                            bands = activeProfile.bands,
                            spectrumLevels = spectrumLevels,
                            onGainChanged = onBandGainChanged,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(EclipseSpacing.ElementGap))

                        PresetControlRow(
                            onSavePreset = {
                                customPresetName = "Custom Preset"
                                saveDialogError = null
                                showSaveDialog = true
                            },
                            onExport = {
                                if (onExportPresets != null) {
                                    exportedJsonText = onExportPresets()
                                    showExportDialog = true
                                }
                            },
                            onImport = {
                                importJsonText = ""
                                localImportError = null
                                onClearImportError?.invoke()
                                showImportDialog = true
                            }
                        )
                    }

                    AudioEnhancementsCard(
                        bassBoostEnabled = bassBoostEnabled,
                        bassBoostLevel = bassBoostLevel,
                        virtualizerEnabled = virtualizerEnabled,
                        virtualizerLevel = virtualizerLevel,
                        onSetBassBoost = onSetBassBoost,
                        onSetVirtualizer = onSetVirtualizer,
                        compact = false,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (onOpenHearingWizard != null) {
                        EclipseMinimalCard(
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onOpenHearingWizard()
                            },
                            modifier = Modifier.testTag("hearing_calibration_card")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Hearing,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Ear Calibration Wizard",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Tailor EQ to your unique hearing frequency threshold",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(Icons.Default.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    if (savedProfiles.isNotEmpty() && onSelectProfile != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)) {
                            Text(
                                text = "Preset Curves",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )

                            OutlinedTextField(
                                value = presetSearchQuery,
                                onValueChange = { presetSearchQuery = it },
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (presetSearchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { presetSearchQuery = "" },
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
                                    .testTag("eq_studio_search")
                            )

                            EclipseFilterBar(scrollable = true) {
                                EqStudioCategoryFilter.entries.forEach { cat ->
                                    EclipseFilterChip(
                                        label = cat.label,
                                        selected = selectedCategoryFilter == cat,
                                        onClick = { selectedCategoryFilter = cat },
                                        showCheckWhenSelected = true,
                                        testTag = "eq_studio_filter_${cat.name.lowercase(Locale.US)}"
                                    )
                                }
                            }

                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
                                contentPadding = PaddingValues(horizontal = 2.dp)
                            ) {
                                items(filteredSavedProfiles, key = { it.id }) { preset ->
                                    val isSelected = preset.id == activeProfile.id
                                    EclipseFilterChip(
                                        label = preset.name,
                                        selected = isSelected,
                                        onClick = { onSelectProfile(preset) },
                                        showCheckWhenSelected = true
                                    )
                                }
                            }

                            if (onDuplicateProfile != null || (activeProfile.isUserEditable && (onRenameProfile != null || onDeleteProfile != null))) {
                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    if (maxWidth >= 320.dp) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                                        ) {
                                            if (onDuplicateProfile != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onDuplicateProfile(activeProfile)
                                                    },
                                                    shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                                    border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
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
                                            }
                                            if (activeProfile.isUserEditable && onRenameProfile != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        renamePresetText = activeProfile.name
                                                        renameDialogError = null
                                                        showRenameDialog = true
                                                    },
                                                    shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                                    border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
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
                                            }
                                            if (activeProfile.isUserEditable && onDeleteProfile != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onDeleteProfile(activeProfile.id)
                                                    },
                                                    shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                                                    border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                    modifier = Modifier
                                                        .weight(0.95f)
                                                        .heightIn(min = 48.dp)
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
                                            if (onDuplicateProfile != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        onDuplicateProfile(activeProfile)
                                                    },
                                                    shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                                    border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(stringResource(R.string.eq_duplicate), style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                            if (activeProfile.isUserEditable && onRenameProfile != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        renamePresetText = activeProfile.name
                                                        renameDialogError = null
                                                        showRenameDialog = true
                                                    },
                                                    shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                                    border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                ) {
                                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(stringResource(R.string.eq_rename), style = MaterialTheme.typography.labelMedium)
                                                }
                                            }
                                            if (activeProfile.isUserEditable && onDeleteProfile != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onDeleteProfile(activeProfile.id)
                                                    },
                                                    shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                                                    border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                    modifier = Modifier.heightIn(min = 48.dp)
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

                    Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
                }
            }
        }
    }

    if (showSaveDialog && onSaveCustomProfile != null) {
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
                        text = "Enter a name for this customized 10-band curve:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customPresetName,
                        onValueChange = {
                            customPresetName = it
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
                        val cleaned = customPresetName.trim()
                        if (cleaned.isEmpty()) {
                            saveDialogError = "Preset name cannot be blank"
                        } else {
                            onSaveCustomProfile(cleaned)
                            customPresetName = ""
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
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = RoundedCornerShape(EclipseSpacing.CardRadius)
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = {
                Text(
                    text = "Export Presets (JSON)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column {
                    Text(
                        text = "Your custom EQ profiles formatted as portable JSON. You can copy this text to back up or share your curves:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(eclipseColors.codeSurface)
                            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp)
                    ) {
                        Text(
                            text = exportedJsonText.ifEmpty { "No custom presets created yet." },
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(exportedJsonText))
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showExportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy to Clipboard")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExportDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                ) {
                    Text("Close")
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = RoundedCornerShape(EclipseSpacing.CardRadius)
        )
    }

    if (showImportDialog && onImportPresets != null) {
        val activeImportErr = localImportError ?: eqImportError
        AlertDialog(
            onDismissRequest = {
                localImportError = null
                onClearImportError?.invoke()
                showImportDialog = false
            },
            title = {
                Text(
                    text = "Import Presets (JSON)",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column {
                    Text(
                        text = "Paste a previously exported EQ preset JSON payload below:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = importJsonText,
                        onValueChange = {
                            importJsonText = it
                            localImportError = null
                            onClearImportError?.invoke()
                        },
                        isError = activeImportErr != null,
                        supportingText = activeImportErr?.let { err -> { Text(err, color = MaterialTheme.colorScheme.error) } },
                        colors = eclipseOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp),
                        placeholder = {
                            Text(
                                text = "[ { \"name\": \"Bass Boost\", ... } ]",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = importJsonText.trim()
                        if (trimmed.isEmpty()) {
                            localImportError = "Paste a JSON array of EQ presets first."
                        } else {
                            onImportPresets(trimmed) { success ->
                                if (success) {
                                    localImportError = null
                                    showImportDialog = false
                                } else if (eqImportError == null) {
                                    localImportError = "Invalid EQ preset JSON format."
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Import Curves")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        localImportError = null
                        onClearImportError?.invoke()
                        showImportDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                ) {
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = RoundedCornerShape(EclipseSpacing.CardRadius)
        )
    }

    if (showRenameDialog && onRenameProfile != null) {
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
                    value = renamePresetText,
                    onValueChange = {
                        renamePresetText = it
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
                        val cleaned = renamePresetText.trim()
                        if (cleaned.isEmpty()) {
                            renameDialogError = "Preset name cannot be blank"
                        } else {
                            onRenameProfile(activeProfile.id, cleaned)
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
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = RoundedCornerShape(EclipseSpacing.CardRadius)
        )
    }
}

@Composable
private fun ABComparePill(
    isAbBypassActive: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val eclipseColors = LocalEclipseColors.current
    Card(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clickable(role = Role.Switch) { onToggle() }
            .testTag("ab_compare_pill"),
        shape = RoundedCornerShape(EclipseSpacing.CardRadius),
        colors = CardDefaults.cardColors(
            containerColor = if (isAbBypassActive) eclipseColors.warningContainer else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            eclipseColors.cardBorderWidth,
            if (isAbBypassActive) eclipseColors.warningBorder else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(if (isAbBypassActive) eclipseColors.onWarningContainer else MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isAbBypassActive) "B" else "A",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isAbBypassActive) eclipseColors.warningContainer else MaterialTheme.colorScheme.onPrimary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isAbBypassActive) "A/B: Reference Flat (0 dB)" else "A/B: Active EQ Curve",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isAbBypassActive) eclipseColors.onWarningContainer else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isAbBypassActive) "Tap to return to custom curve" else "Tap to compare against neutral 0 dB",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isAbBypassActive) eclipseColors.onWarningContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isAbBypassActive) "FLAT" else "EQ ON",
                style = MaterialTheme.typography.labelSmall,
                color = if (isAbBypassActive) eclipseColors.warningAccent else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun AudioEnhancementsCard(
    bassBoostEnabled: Boolean,
    bassBoostLevel: Int,
    virtualizerEnabled: Boolean,
    virtualizerLevel: Int,
    onSetBassBoost: (Boolean, Int) -> Unit,
    onSetVirtualizer: (Boolean, Int) -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    EclipseMinimalCard(modifier = modifier.testTag("audio_enhancements_card")) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.SurroundSound,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "ACOUSTIC ENHANCEMENTS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.sp
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Dynamic Bass Boost",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Deep resonant sub-bass enhancement",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = bassBoostEnabled,
                        onCheckedChange = { onSetBassBoost(it, bassBoostLevel) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("bass_boost_switch")
                    )
                }

                if (bassBoostEnabled && !compact) {
                    var draftBassLevel by remember(bassBoostLevel) { mutableFloatStateOf(bassBoostLevel.toFloat()) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Slider(
                            value = draftBassLevel,
                            onValueChange = { draftBassLevel = it },
                            onValueChangeFinished = { onSetBassBoost(true, draftBassLevel.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${draftBassLevel.toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Spatial Virtualizer",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Wide soundstage 3D acoustic field",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = virtualizerEnabled,
                        onCheckedChange = { onSetVirtualizer(it, virtualizerLevel) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("virtualizer_switch")
                    )
                }

                if (virtualizerEnabled && !compact) {
                    var draftVirtualizerLevel by remember(virtualizerLevel) { mutableFloatStateOf(virtualizerLevel.toFloat()) }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Slider(
                            value = draftVirtualizerLevel,
                            onValueChange = { draftVirtualizerLevel = it },
                            onValueChangeFinished = { onSetVirtualizer(true, draftVirtualizerLevel.toInt()) },
                            valueRange = 0f..100f,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${draftVirtualizerLevel.toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresetControlRow(
    onSavePreset: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit
) {
    val eclipseColors = LocalEclipseColors.current
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
    ) {
        Button(
            onClick = onSavePreset,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("save_preset_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
        ) {
            Icon(Icons.Default.BookmarkBorder, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Save Preset",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        OutlinedButton(
            onClick = onExport,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("export_preset_button"),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
            shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
        ) {
            Icon(
                imageVector = Icons.Default.FileUpload,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Export",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        OutlinedButton(
            onClick = onImport,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("import_preset_button"),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
            shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
        ) {
            Icon(
                imageVector = Icons.Default.FileDownload,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Import",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TenBandSliderLayout(
    bands: List<EqBand>,
    spectrumLevels: List<Float> = emptyList(),
    onGainChanged: (centerHz: Int, gainDb: Float) -> Unit,
    isLandscape: Boolean = false,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier) {
        val totalWidth = maxWidth
        val bandCount = bands.size.coerceAtLeast(1)
        val minBandWidth = if (isLandscape) 44.dp else 48.dp
        val sliderWidth: Dp = maxOf(minBandWidth, totalWidth / bandCount)
        val needsScroll = totalWidth < (minBandWidth * bandCount)
        val containerHeight = if (isLandscape) 215.dp else 270.dp

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(containerHeight)
                .then(if (needsScroll) Modifier.horizontalScroll(rememberScrollState()) else Modifier),
            horizontalArrangement = if (needsScroll) Arrangement.spacedBy(2.dp) else Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            bands.forEachIndexed { index, band ->
                val energy = if (index < spectrumLevels.size) spectrumLevels[index] else 0.2f
                EqBandVerticalSlider(
                    band = band,
                    spectrumEnergy = energy,
                    isLandscape = isLandscape,
                    onGainChanged = { newGain ->
                        onGainChanged(band.centerHz, newGain)
                    },
                    modifier = Modifier.width(sliderWidth)
                )
            }
        }
    }
}

@Composable
fun EqBandVerticalSlider(
    band: EqBand,
    spectrumEnergy: Float = 0.2f,
    isLandscape: Boolean = false,
    onGainChanged: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var componentHeightPx by remember { mutableFloatStateOf(if (isLandscape) 90f else 130f) }
    val onGainUpdated by rememberUpdatedState(onGainChanged)
    val currentGain by rememberUpdatedState(band.gainDb)
    var dragGain by remember(band.centerHz) { mutableFloatStateOf(band.gainDb) }

    val bandDescription = "${band.displayFrequency} band"
    val gainDescription = String.format(Locale.US, "%.1f dB", band.gainDb)

    Column(
        modifier = modifier
            .semantics {
                contentDescription = bandDescription
                stateDescription = gainDescription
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
                    .size(if (isLandscape) 20.dp else 22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Increase ${band.displayFrequency} gain",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        val gainText = when {
            band.gainDb > 0 -> "+${String.format(Locale.US, "%.1f", band.gainDb)}"
            band.gainDb < 0 -> String.format(Locale.US, "%.1f", band.gainDb)
            else -> "0.0"
        }

        Text(
            text = gainText,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = when {
                band.gainDb > 0 -> MaterialTheme.colorScheme.primary
                band.gainDb < 0 -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            maxLines = 1
        )

        val trackHeightDp = if (isLandscape) 86.dp else 120.dp

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeightDp)
                .onSizeChanged { componentHeightPx = it.height.toFloat() }
                .pointerInput(band.centerHz) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            dragGain = currentGain
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val height = if (componentHeightPx > 0) componentHeightPx else 120f
                            val dbPerPx = 24.0f / height
                            val deltaDb = -dragAmount * dbPerPx
                            val prevRounded = Math.round(dragGain * 2) / 2.0f
                            dragGain = (dragGain + deltaDb).coerceIn(EqProfile.MIN_GAIN_DB, EqProfile.MAX_GAIN_DB)
                            val rounded = Math.round(dragGain * 2) / 2.0f
                            if (rounded != prevRounded) {
                                if ((prevRounded > 0f && rounded <= 0f) || (prevRounded < 0f && rounded >= 0f) || (rounded == 0.0f && prevRounded != 0.0f)) {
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
                            val height = if (componentHeightPx > 0) componentHeightPx else 120f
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
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )

            val peakTopColor = if (spectrumEnergy > 0.8f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            val peakBottomColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .width(3.dp)
                    .fillMaxHeight(fraction = spectrumEnergy.coerceIn(0.05f, 0.95f))
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(Brush.verticalGradient(listOf(peakTopColor, peakBottomColor)))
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
                val thumbYOffset = (trackHeightDp - 14.dp) * normalizedFraction
                Box(
                    modifier = Modifier
                        .padding(top = thumbYOffset)
                        .size(if (isLandscape) 16.dp else 18.dp)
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
                    .size(if (isLandscape) 20.dp else 22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Decrease ${band.displayFrequency} gain",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(12.dp)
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
fun FrequencyResponseSpline(
    bands: List<EqBand>,
    spectrumLevels: List<Float> = emptyList(),
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.surfaceVariant
    val zeroColor = MaterialTheme.colorScheme.outline
    val lineColor = MaterialTheme.colorScheme.primary
    val nodeOuter = MaterialTheme.colorScheme.surface
    val nodeInner = MaterialTheme.colorScheme.primary
    val barTop = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
    val barBottom = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        val midY = height / 2f

        val line6Plus = height * (6f / 24f)
        val line6Minus = height * (18f / 24f)

        drawLine(gridColor, Offset(0f, line6Plus), Offset(width, line6Plus), strokeWidth = 1.dp.toPx())
        drawLine(zeroColor, Offset(0f, midY), Offset(width, midY), strokeWidth = 1.5.dp.toPx())
        drawLine(gridColor, Offset(0f, line6Minus), Offset(width, line6Minus), strokeWidth = 1.dp.toPx())

        if (bands.isEmpty()) return@Canvas

        val stepX = if (bands.size > 1) width / (bands.size - 1) else width

        if (spectrumLevels.isNotEmpty()) {
            val barWidth = (width / bands.size) * 0.55f
            bands.forEachIndexed { i, _ ->
                val level = if (i < spectrumLevels.size) spectrumLevels[i] else 0.2f
                val barHeight = level * (height - 12f)
                val x = (i * stepX) - (barWidth / 2f)
                val y = height - barHeight - 4f

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(barTop, barBottom),
                        startY = y,
                        endY = height
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }
        }

        val points = bands.mapIndexed { index, band ->
            val normY = (12f - band.gainDb) / 24f
            val y = (normY * (height - 16f)) + 8f
            Offset(index * stepX, y)
        }

        val path = Path()
        val fillPath = Path()

        path.moveTo(points.first().x, points.first().y)
        fillPath.moveTo(points.first().x, points.first().y)

        for (i in 0 until points.size - 1) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val controlPoint1 = Offset(p0.x + (p1.x - p0.x) / 2f, p0.y)
            val controlPoint2 = Offset(p0.x + (p1.x - p0.x) / 2f, p1.y)
            path.cubicTo(controlPoint1.x, controlPoint1.y, controlPoint2.x, controlPoint2.y, p1.x, p1.y)
            fillPath.cubicTo(controlPoint1.x, controlPoint1.y, controlPoint2.x, controlPoint2.y, p1.x, p1.y)
        }

        fillPath.lineTo(width, midY)
        fillPath.lineTo(0f, midY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.24f),
                    lineColor.copy(alpha = 0.03f)
                )
            )
        )

        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        points.forEach { pt ->
            drawCircle(nodeOuter, radius = 4.dp.toPx(), center = pt)
            drawCircle(nodeInner, radius = 2.5.dp.toPx(), center = pt)
        }
    }
}
