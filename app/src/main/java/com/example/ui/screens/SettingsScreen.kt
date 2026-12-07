package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Brightness2
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale
import com.example.R
import com.example.domain.BatteryState
import com.example.domain.FontScalePreference
import com.example.domain.ListeningMode
import com.example.domain.ReportedValue
import com.example.ui.components.EarbudBatteryRow
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSearchField
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EqMiniSparkline
import com.example.ui.components.ListeningModeSelector
import com.example.ui.components.eclipseOutlinedTextFieldColors
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SettingsCategoryFilter(val label: String) {
    ALL("All"),
    THEME("Theme"),
    AUDIO("Audio"),
    DEVICE("Device")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val lowBattThreshold by viewModel.settingsRepository.lowBatteryWarningThreshold.collectAsState(initial = 20)
    val activeTheme by viewModel.activeTheme.collectAsState()
    val appearanceMode by viewModel.appearanceMode.collectAsState()
    val amoledDarkEnabled by viewModel.amoledDarkEnabled.collectAsState()
    val dynamicColorEnabled by viewModel.dynamicColorEnabled.collectAsState()
    val highContrastEnabled by viewModel.highContrastEnabled.collectAsState()
    val darkScheduleEnabled by viewModel.darkScheduleEnabled.collectAsState()
    val darkScheduleStartHour by viewModel.darkScheduleStartHour.collectAsState()
    val darkScheduleEndHour by viewModel.darkScheduleEndHour.collectAsState()
    val fontScalePreference by viewModel.fontScalePreference.collectAsState()
    val onboardingState by viewModel.onboardingState.collectAsState()
    val earbudFinish by viewModel.earbudFinish.collectAsState()
    val activeEqProfile by viewModel.activeEqProfile.collectAsState()
    val eqImportError by viewModel.eqImportError.collectAsState()
    val openErrorLogCount by viewModel.openErrorLogCount.collectAsState()
    val errorLogs by viewModel.errorLogs.collectAsState()
    val autoReconnectOnLaunch by viewModel.autoReconnectOnLaunch.collectAsState()
    val eclipseColors = LocalEclipseColors.current

    var showClearDialog by rememberSaveable { mutableStateOf(false) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var importInputText by rememberSaveable { mutableStateOf("") }
    var previewListeningMode by rememberSaveable { mutableStateOf(ListeningMode.ANC) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(SettingsCategoryFilter.ALL) }
    val clipboardManager = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        val json = viewModel.exportFullBackupJson()
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open destination file")
                    }.isSuccess
                }
                if (ok) {
                    viewModel.showNotification("Saved full Eclipse backup (.json)")
                } else {
                    viewModel.showNotification("Could not save backup file", isError = true)
                }
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                }
                if (raw.isNullOrBlank()) {
                    viewModel.showNotification("Selected backup file was empty or unreadable", isError = true)
                } else {
                    viewModel.importFullBackupJson(raw)
                }
            }
        }
    }

    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val q = searchQuery.trim()
    val matchesSection: (SettingsCategoryFilter, String) -> Boolean = { cat, keywords ->
        val catMatch = selectedFilter == SettingsCategoryFilter.ALL || selectedFilter == cat
        val qMatch = q.isEmpty() || keywords.contains(q, ignoreCase = true)
        catMatch && qMatch
    }

    val showPreviewCard = matchesSection(SettingsCategoryFilter.THEME, "live theme preview light dark amoled contrast schedule mode typography scale")
    val showAppearanceCard = matchesSection(SettingsCategoryFilter.THEME, "appearance system light dark amoled pure black dynamic color high contrast accessibility schedule evening night typography font scale readable")
    val showFinishCard = matchesSection(SettingsCategoryFilter.DEVICE, "hardware colorway finish titanium gold obsidian artwork earbuds")
    val showPaletteCard = matchesSection(SettingsCategoryFilter.THEME, "visual palette obsidian cyberpunk studio gold colors theme")
    val showBatteryCard = matchesSection(SettingsCategoryFilter.DEVICE, "low battery alert threshold warning percent ear tip seal fit reminder cadence auto reconnect launch bluetooth earbuds")
    val showEqPortabilityCard = matchesSection(SettingsCategoryFilter.AUDIO, "eq equalizer 10-band json export import backup restore full settings file audio")
    val showPrivacyCard = matchesSection(SettingsCategoryFilter.DEVICE, "privacy permissions offline quick start checklist tour help manual guide error log crash bug diagnostics")
    val showClearButton = matchesSection(SettingsCategoryFilter.DEVICE, "clear local data reset delete preferences")

    EclipseScreenScaffold(
        title = stringResource(R.string.title_settings),
        modifier = modifier.testTag("settings_screen")
    ) {
        EclipseSearchField(
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            placeholder = stringResource(R.string.settings_search_hint),
            testTag = "settings_search_field",
            clearTestTag = "settings_clear_search_button"
        )

        EclipseFilterBar(scrollable = true) {
            SettingsCategoryFilter.entries.forEach { cat ->
                EclipseFilterChip(
                    label = cat.label,
                    selected = selectedFilter == cat,
                    onClick = { selectedFilter = cat },
                    showCheckWhenSelected = true,
                    testTag = "settings_filter_${cat.name.lowercase()}"
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 600.dp

            Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)) {

            val appearanceCard: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (showPreviewCard) {
                    // Live Theme Preview Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                            .testTag("live_theme_preview_card")
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Preview,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.settings_preview_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                    val modeLabel = buildString {
                                        append(if (eclipseColors.isAmoled) "AMOLED" else if (eclipseColors.isDark) "Dark" else "Light")
                                        if (darkScheduleEnabled) append(" • Auto")
                                        if (eclipseColors.isHighContrast) append(" • HC")
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.secondaryContainer)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = modeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.settings_preview_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                EarbudBatteryRow(
                                    batteryState = BatteryState(
                                        left = ReportedValue.Available(92, reportedAtEpochMillis = 0L),
                                        right = ReportedValue.Available(88, reportedAtEpochMillis = 0L),
                                        case = ReportedValue.Available(64, reportedAtEpochMillis = 0L)
                                    ),
                                    lowBatteryThreshold = lowBattThreshold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                EqMiniSparkline(
                                    bands = activeEqProfile.bands,
                                    lineColor = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(width = 52.dp, height = 24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            ListeningModeSelector(
                                activeMode = previewListeningMode,
                                pendingMode = null,
                                onSelectMode = { previewListeningMode = it }
                            )
                        }
                    }
                    }

                    if (showAppearanceCard) {
                    // Appearance Mode + AMOLED + Dynamic Color Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Contrast,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.settings_appearance_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.settings_appearance_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                if (maxWidth >= 290.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                                    ) {
                                        EclipseFilterChip(
                                            label = "System",
                                            leadingIcon = Icons.Default.BrightnessAuto,
                                            selected = appearanceMode == AppearanceMode.SYSTEM,
                                            onClick = { viewModel.setAppearanceMode(AppearanceMode.SYSTEM) },
                                            modifier = Modifier.weight(1f),
                                            testTag = "appearance_mode_system"
                                        )
                                        EclipseFilterChip(
                                            label = "Light",
                                            leadingIcon = Icons.Default.LightMode,
                                            selected = appearanceMode == AppearanceMode.LIGHT,
                                            onClick = { viewModel.setAppearanceMode(AppearanceMode.LIGHT) },
                                            modifier = Modifier.weight(1f),
                                            testTag = "appearance_mode_light"
                                        )
                                        EclipseFilterChip(
                                            label = "Dark",
                                            leadingIcon = Icons.Default.DarkMode,
                                            selected = appearanceMode == AppearanceMode.DARK,
                                            onClick = { viewModel.setAppearanceMode(AppearanceMode.DARK) },
                                            modifier = Modifier.weight(1f),
                                            testTag = "appearance_mode_dark"
                                        )
                                    }
                                } else {
                                    EclipseFilterBar(scrollable = false) {
                                        EclipseFilterChip(
                                            label = "System",
                                            leadingIcon = Icons.Default.BrightnessAuto,
                                            selected = appearanceMode == AppearanceMode.SYSTEM,
                                            onClick = { viewModel.setAppearanceMode(AppearanceMode.SYSTEM) },
                                            testTag = "appearance_mode_system"
                                        )
                                        EclipseFilterChip(
                                            label = "Light",
                                            leadingIcon = Icons.Default.LightMode,
                                            selected = appearanceMode == AppearanceMode.LIGHT,
                                            onClick = { viewModel.setAppearanceMode(AppearanceMode.LIGHT) },
                                            testTag = "appearance_mode_light"
                                        )
                                        EclipseFilterChip(
                                            label = "Dark",
                                            leadingIcon = Icons.Default.DarkMode,
                                            selected = appearanceMode == AppearanceMode.DARK,
                                            onClick = { viewModel.setAppearanceMode(AppearanceMode.DARK) },
                                            testTag = "appearance_mode_dark"
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // AMOLED Pure Black Toggle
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
                                        imageVector = Icons.Default.Brightness2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_amoled_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_amoled_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = amoledDarkEnabled,
                                    onCheckedChange = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setAmoledDarkEnabled(it)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                                        checkedTrackColor = MaterialTheme.colorScheme.secondary
                                    ),
                                    modifier = Modifier.testTag("amoled_dark_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Material You Dynamic Color Toggle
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
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_dynamic_color_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(
                                                if (supportsDynamicColor) R.string.settings_dynamic_color_subtitle
                                                else R.string.settings_dynamic_color_unsupported
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = dynamicColorEnabled && supportsDynamicColor,
                                    enabled = supportsDynamicColor,
                                    onCheckedChange = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setDynamicColorEnabled(it)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                                        checkedTrackColor = MaterialTheme.colorScheme.secondary
                                    ),
                                    modifier = Modifier.testTag("dynamic_color_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // High-Contrast Accessibility Toggle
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
                                        imageVector = Icons.Default.Contrast,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_high_contrast_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_high_contrast_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = highContrastEnabled,
                                    onCheckedChange = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setHighContrastEnabled(it)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                                        checkedTrackColor = MaterialTheme.colorScheme.secondary
                                    ),
                                    modifier = Modifier.testTag("high_contrast_switch")
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Scheduled Evening Dark Mode Toggle & Hours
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
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.settings_schedule_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_schedule_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = darkScheduleEnabled,
                                    onCheckedChange = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setDarkScheduleEnabled(it)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MaterialTheme.colorScheme.onSecondary,
                                        checkedTrackColor = MaterialTheme.colorScheme.secondary
                                    ),
                                    modifier = Modifier.testTag("dark_schedule_switch")
                                )
                            }

                            if (darkScheduleEnabled) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                        .padding(12.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = String.format(Locale.US, "Evening window: %02d:00 → %02d:00", darkScheduleStartHour, darkScheduleEndHour),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        EclipseFilterBar(scrollable = false) {
                                            listOf(
                                                "Sunset (19–07)" to (19 to 7),
                                                "Evening (20–07)" to (20 to 7),
                                                "Late (22–06)" to (22 to 6)
                                            ).forEach { (label, pair) ->
                                                val isSel = darkScheduleStartHour == pair.first && darkScheduleEndHour == pair.second
                                                EclipseFilterChip(
                                                    label = label,
                                                    selected = isSel,
                                                    onClick = { viewModel.setDarkScheduleHours(pair.first, pair.second) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Typography & Readability Scale Selector
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.FormatSize,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_font_scale_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_font_scale_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            EclipseFilterBar(scrollable = false) {
                                FontScalePreference.entries.forEach { scale ->
                                    EclipseFilterChip(
                                        label = "${scale.label} (${(scale.multiplier * 100).toInt()}%)",
                                        selected = fontScalePreference == scale,
                                        onClick = { viewModel.setFontScalePreference(scale) },
                                        showCheckWhenSelected = true,
                                        testTag = "font_scale_${scale.name.lowercase()}"
                                    )
                                }
                            }
                        }
                    }
                    }

                    if (showFinishCard) {
                    // Earbuds Hardware Colorway Selector Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Headphones,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.settings_finish_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.settings_finish_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                EarbudFinish.entries.forEach { finishOption ->
                                    val isSel = finishOption == earbudFinish
                                    val borderCol by animateColorAsState(
                                        targetValue = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "finish_border"
                                    )
                                    val optionBorderWidth = if (isSel) maxOf(1.5.dp, eclipseColors.cardBorderWidth) else eclipseColors.cardBorderWidth
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isSel) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                                else MaterialTheme.colorScheme.background
                                            )
                                            .border(optionBorderWidth, borderCol, RoundedCornerShape(12.dp))
                                            .clickable(role = Role.RadioButton) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.setEarbudFinish(finishOption)
                                            }
                                            .padding(12.dp)
                                            .testTag("earbud_finish_${finishOption.name.lowercase()}"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = finishOption.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = finishOption.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (isSel) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }
                }
            }

            val preferencesCard: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (showPaletteCard) {
                    // Visual Palette Selector Card
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.settings_palette_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.settings_palette_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (themeOption in AppThemeOption.values()) {
                                    val isSelected = themeOption == activeTheme && !dynamicColorEnabled
                                    val borderColor by animateColorAsState(
                                        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "palette_border"
                                    )
                                    val paletteBorderWidth = if (isSelected) maxOf(1.5.dp, eclipseColors.cardBorderWidth) else eclipseColors.cardBorderWidth

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                                else MaterialTheme.colorScheme.background
                                            )
                                            .border(
                                                width = paletteBorderWidth,
                                                color = borderColor,
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable(role = Role.RadioButton) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                if (dynamicColorEnabled) {
                                                    viewModel.setDynamicColorEnabled(false)
                                                }
                                                viewModel.setTheme(themeOption)
                                            }
                                            .padding(12.dp)
                                            .testTag("theme_option_${themeOption.name.lowercase()}")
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
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(14.dp)
                                                            .clip(CircleShape)
                                                            .background(themeOption.lightPreviewColor)
                                                            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, CircleShape)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(14.dp)
                                                            .clip(CircleShape)
                                                            .background(themeOption.darkPreviewColor)
                                                            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, CircleShape)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(14.dp)
                                                            .clip(CircleShape)
                                                            .background(themeOption.primaryPreviewColor)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                Column {
                                                    Text(
                                                        text = themeOption.displayName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = themeOption.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (isSelected) {
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = "Selected",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    }

                    if (showBatteryCard) {
                    // Battery Threshold & Fit Reminder Cadence Card
                    var draftLowBattThreshold by remember(lowBattThreshold) { mutableFloatStateOf(lowBattThreshold.toFloat()) }
                    EclipseMinimalCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.settings_battery_alert_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${draftLowBattThreshold.toInt()}%",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_battery_alert_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Slider(
                            value = draftLowBattThreshold,
                            onValueChange = { newValue ->
                                draftLowBattThreshold = newValue
                            },
                            onValueChangeFinished = {
                                viewModel.setLowBatteryThreshold(draftLowBattThreshold.toInt())
                            },
                            valueRange = 10f..40f,
                            steps = 5,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.secondary
                            ),
                            modifier = Modifier.testTag("low_battery_threshold_slider")
                        )

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.settings_fit_reminder_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.settings_fit_reminder_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        EclipseFilterBar(scrollable = false) {
                            listOf(
                                "Off" to 0,
                                "14 Days" to 14,
                                "30 Days" to 30
                            ).forEach { (label, days) ->
                                EclipseFilterChip(
                                    label = label,
                                    selected = onboardingState.fitReminderIntervalDays == days,
                                    onClick = { viewModel.setFitReminderIntervalDays(days) },
                                    showCheckWhenSelected = true,
                                    testTag = "fit_reminder_interval_$days"
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = stringResource(R.string.settings_auto_reconnect_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.settings_auto_reconnect_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = autoReconnectOnLaunch,
                                onCheckedChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setAutoReconnectOnLaunch(it)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag("auto_reconnect_switch")
                            )
                        }
                    }
                    }

                    if (showEqPortabilityCard) {
                    // Full Settings & EQ Backup (v2) Card
                    EclipseMinimalCard(modifier = Modifier.testTag("full_backup_card")) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Backup,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.settings_backup_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.settings_backup_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val wideEnoughForPairs = maxWidth >= 290.dp
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (wideEnoughForPairs) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                exportFileLauncher.launch("eclipse-companion-backup.json")
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("export_backup_file_button"),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                                        ) {
                                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Save .json",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("import_backup_file_button"),
                                            border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                                        ) {
                                            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Restore File",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    val json = viewModel.exportFullBackupJson()
                                                    clipboardManager.setText(AnnotatedString(json))
                                                    viewModel.showNotification("Full backup JSON copied to clipboard")
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("copy_full_backup_button"),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.primary
                                            ),
                                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                                        ) {
                                            Text(
                                                text = "Copy JSON",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Button(
                                            onClick = { showImportDialog = true },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("paste_full_backup_button"),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = MaterialTheme.colorScheme.primary
                                            ),
                                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                                        ) {
                                            Text(
                                                text = "Paste JSON",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            exportFileLauncher.launch("eclipse-companion-backup.json")
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("export_backup_file_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                                    ) {
                                        Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save .json", style = MaterialTheme.typography.labelLarge)
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("import_backup_file_button"),
                                        border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                                    ) {
                                        Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Restore File", style = MaterialTheme.typography.labelLarge)
                                    }

                                    Button(
                                        onClick = {
                                            scope.launch {
                                                val json = viewModel.exportFullBackupJson()
                                                clipboardManager.setText(AnnotatedString(json))
                                                viewModel.showNotification("Full backup JSON copied to clipboard")
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("copy_full_backup_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        ),
                                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                                    ) {
                                        Text("Copy JSON", style = MaterialTheme.typography.labelLarge)
                                    }

                                    Button(
                                        onClick = { showImportDialog = true },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("paste_full_backup_button"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.primary
                                        ),
                                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius)
                                    ) {
                                        Text("Paste JSON", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                    }

                    if (showPrivacyCard) {
                    // Privacy Policy & Permissions Card
                    EclipseMinimalCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.settings_privacy_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.settings_privacy_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.replayOnboardingChecklist()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("replay_quick_start_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Replay,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Show Setup Checklist (${onboardingState.completedCount}/${onboardingState.totalCount})",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.navigateTo(AppScreen.ERROR_LOG)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_open_error_log_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BugReport,
                                    contentDescription = null,
                                    tint = if (openErrorLogCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (openErrorLogCount > 0) {
                                        "${stringResource(R.string.error_log_hub_title)} ($openErrorLogCount Open)"
                                    } else {
                                        "${stringResource(R.string.error_log_hub_title)} (${errorLogs.size})"
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.navigateTo(AppScreen.HELP)
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_open_help_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.settings_open_help),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                    }
                }
            }
            }

            val hasLeftCards = showPreviewCard || showAppearanceCard || showFinishCard
            val hasRightCards = showPaletteCard || showBatteryCard || showEqPortabilityCard || showPrivacyCard

            if (!hasLeftCards && !hasRightCards && !showClearButton) {
                EclipseMinimalCard(modifier = Modifier.testTag("settings_empty_search_card")) {
                    Text(
                        text = stringResource(R.string.search_empty_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            searchQuery = ""
                            selectedFilter = SettingsCategoryFilter.ALL
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("settings_reset_filters_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_reset_filters), style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else if (isWide && hasLeftCards && hasRightCards) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(modifier = Modifier.weight(1f)) { appearanceCard() }
                    Box(modifier = Modifier.weight(1f)) { preferencesCard() }
                }
            } else {
                if (hasLeftCards) appearanceCard()
                if (hasRightCards) preferencesCard()
            }

            if (showClearButton) {
                // Clear Local Data Button
                Button(
                    onClick = { showClearDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .testTag("clear_local_data_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_clear_data),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = {
                Text(
                    text = "Clear Local Data?",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = "This will reset all locally stored EQ profiles, touch preferences, appearance settings, and device aliases on this phone. It does not alter your physical earbuds.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        viewModel.clearLocalData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearDialog = false },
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

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = {
                showImportDialog = false
                viewModel.clearEqImportError()
            },
            title = {
                Text(
                    text = "Restore Backup / EQ JSON",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column {
                    Text(
                        text = "Paste an Eclipse v2 Full Backup object ({...}) or a v1 EQ preset array ([...]):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = importInputText,
                        onValueChange = {
                            importInputText = it
                            if (eqImportError != null) viewModel.clearEqImportError()
                        },
                        isError = eqImportError != null,
                        supportingText = eqImportError?.let { err ->
                            {
                                Text(
                                    text = err,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("settings_eq_import_error")
                                )
                            }
                        },
                        colors = eclipseOutlinedTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp)
                            .testTag("settings_eq_import_input"),
                        placeholder = {
                            Text(
                                text = "{\"schema\":\"eclipse_companion_backup\",\"version\":2,...}",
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
                        viewModel.importCustomProfilesJson(importInputText) { ok ->
                            if (ok) {
                                showImportDialog = false
                                importInputText = ""
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text("Import")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showImportDialog = false
                        viewModel.clearEqImportError()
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
