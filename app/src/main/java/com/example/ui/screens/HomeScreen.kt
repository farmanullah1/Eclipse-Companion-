package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.example.R
import com.example.domain.BatteryHealthStatus
import com.example.domain.BatteryRuntimeEstimator
import com.example.domain.ConnectionPhase
import com.example.domain.DeviceAcousticProfile
import com.example.domain.ErrorScope
import com.example.domain.ListeningMode
import com.example.domain.OnboardingStep
import com.example.domain.ReportedValue
import com.example.ui.components.EarbudBatteryRow
import com.example.ui.components.EclipseArtwork
import com.example.ui.components.EclipseCodecBadge
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseInlineErrorBanner
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseSearchField
import com.example.ui.components.EclipseSignalMeter
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseStatusPill
import com.example.ui.components.ListeningModeSelector
import com.example.ui.components.LoudVolumeSafetyBanner
import com.example.ui.components.eclipseOutlinedTextFieldColors
import com.example.ui.screens.home.ActionTile
import com.example.ui.screens.home.DeviceProfileMemoryBadge
import com.example.ui.screens.home.FeatureRowItem
import com.example.ui.screens.home.FitReminderBanner
import com.example.ui.screens.home.HomeFeatureEntry
import com.example.ui.screens.home.HomeToolFilter
import com.example.ui.screens.home.InteractiveOnboardingChecklistCard
import com.example.ui.screens.home.PinnedActivityContextStrip
import com.example.ui.screens.home.QuickEqPresetStrip
import com.example.ui.screens.home.QuickThemeToggleButton
import com.example.ui.screens.home.SmartAudioSceneStrip
import com.example.ui.screens.home.UtilityCategorySection
import com.example.ui.screens.home.VolumeHealthSummaryCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val connectionState by viewModel.bluetoothRepository.connectionState.collectAsState()
    val batteryState by viewModel.bluetoothRepository.batteryState.collectAsState()
    val listeningMode by viewModel.bluetoothRepository.currentListeningMode.collectAsState()
    val pendingMode by viewModel.pendingListeningMode.collectAsState()
    val isVirtualDemoActive by viewModel.isVirtualDemoActive.collectAsState()
    val lowBatteryThreshold by viewModel.settingsRepository.lowBatteryWarningThreshold.collectAsState(initial = 20)
    val lastDeviceName by viewModel.settingsRepository.lastConnectedDeviceName.collectAsState(initial = null)
    val lastDeviceAddr by viewModel.settingsRepository.lastConnectedDeviceAddress.collectAsState(initial = null)
    val activeEqProfile by viewModel.activeEqProfile.collectAsState()
    val savedEqProfiles by viewModel.savedEqProfiles.collectAsState()
    val earbudFinish by viewModel.earbudFinish.collectAsState()
    val activeAudioScene by viewModel.activeAudioScene.collectAsState()
    val spatialAudioEnabled by viewModel.spatialAudioEnabled.collectAsState()
    val quickStartDismissed by viewModel.quickStartDismissed.collectAsState()
    val ancStrengthPercent by viewModel.ancStrengthPercent.collectAsState()
    val windNoiseReduction by viewModel.windNoiseReductionEnabled.collectAsState()
    val batteryHealthInsights by viewModel.batteryHealthInsights.collectAsState()
    val smartChargeGuardEnabled by viewModel.smartChargeGuardEnabled.collectAsState()
    val signalQuality by viewModel.signalQualityState.collectAsState()
    val audioCodecInfo by viewModel.audioCodecInfo.collectAsState()
    val linkStabilityState by viewModel.linkStabilityState.collectAsState()
    val onboardingState by viewModel.onboardingState.collectAsState()
    val fitReminderSnoozed by viewModel.fitReminderSnoozed.collectAsState()
    val activeAutomationRule by viewModel.activeAutomationRule.collectAsState()
    val activeActivityContext by viewModel.activeActivityContext.collectAsState()
    val volumeHealth by viewModel.volumeHealthSnapshot.collectAsState()
    val showLoudVolumeBanner by viewModel.showLoudVolumeBanner.collectAsState()
    val rememberedProfiles by viewModel.rememberedDeviceProfiles.collectAsState()
    val activeError by viewModel.activeError.collectAsState()

    val homeError = activeError?.takeIf {
        it.scope == ErrorScope.HOME || it.scope == ErrorScope.GLOBAL
    }

    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current
    val lazyListState = rememberLazyListState()

    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by rememberSaveable { mutableStateOf(false) }
    var renameInput by rememberSaveable { mutableStateOf("") }
    var renameError by rememberSaveable { mutableStateOf<String?>(null) }

    var homeSearchQuery by rememberSaveable { mutableStateOf("") }
    var homeToolFilter by rememberSaveable { mutableStateOf(HomeToolFilter.ALL) }

    var ancStrengthDraft by remember { mutableStateOf(ancStrengthPercent.toFloat()) }
    LaunchedEffect(ancStrengthPercent) {
        ancStrengthDraft = ancStrengthPercent.toFloat()
    }

    var audioGroupExpanded by rememberSaveable { mutableStateOf(true) }
    var careGroupExpanded by rememberSaveable { mutableStateOf(true) }
    var deviceGroupExpanded by rememberSaveable { mutableStateOf(true) }

    val isConnected = connectionState.phase == ConnectionPhase.READY
    val hasSavedDeviceProfile by remember(connectionState.deviceId, rememberedProfiles) {
        derivedStateOf {
            val norm = DeviceAcousticProfile.normalizeAddress(connectionState.deviceId)
            norm != null && rememberedProfiles.containsKey(norm)
        }
    }

    val callVoiceTitle = stringResource(R.string.title_call_voice_studio)
    val callVoiceSubtitle = stringResource(R.string.call_voice_subtitle)
    val channelLatencyTitle = stringResource(R.string.title_channel_latency)
    val queryTrimmed = homeSearchQuery.trim()

    val matchesEntry: (HomeToolFilter, String) -> Boolean = { category, searchable ->
        val catOk = homeToolFilter == HomeToolFilter.ALL || homeToolFilter == category
        val qOk = queryTrimmed.isEmpty() || searchable.contains(queryTrimmed, ignoreCase = true)
        catOk && qOk
    }

    val showTouchTile = matchesEntry(HomeToolFilter.CONTROLS, "Touch Controls Gestures tap actions single double triple")
    val showAudioTile = matchesEntry(HomeToolFilter.AUDIO, "Audio Studio 10-band EQ presets curves sound")

    val audioEntries = remember(callVoiceTitle, callVoiceSubtitle, channelLatencyTitle, queryTrimmed, homeToolFilter) {
        listOf(
            HomeFeatureEntry(
                id = "equalizer",
                icon = Icons.Default.Equalizer,
                title = "10-Band Equalizer Studio",
                subtitle = "Custom curves, A/B compare & bass boost",
                category = HomeToolFilter.AUDIO,
                keywords = "equalizer eq studio custom curves ab bass boost virtualizer",
                onClick = { viewModel.navigateTo(AppScreen.EQUALIZER) }
            ),
            HomeFeatureEntry(
                id = "spatial",
                icon = Icons.Default.SurroundSound,
                title = "Spatial Soundstage Studio",
                subtitle = "Adjust virtual room width & warmth",
                category = HomeToolFilter.AUDIO,
                keywords = "spatial soundstage room width warmth 3d surround",
                onClick = { viewModel.navigateTo(AppScreen.SPATIAL_AUDIO) }
            ),
            HomeFeatureEntry(
                id = "hearing_assist",
                icon = Icons.Default.Hearing,
                title = "Hearing Assist",
                subtitle = "Live mic clarity amplification",
                category = HomeToolFilter.AUDIO,
                keywords = "hearing assist mic ambient amplification clarity",
                onClick = { viewModel.navigateTo(AppScreen.HEARING_ASSIST) }
            ),
            HomeFeatureEntry(
                id = "relaxation",
                icon = Icons.Default.Spa,
                title = "Soundscapes & Focus",
                subtitle = "Ambient rain, forest & brown noise",
                category = HomeToolFilter.AUDIO,
                keywords = "soundscapes sleep relaxation rain forest brown noise fade",
                onClick = { viewModel.navigateTo(AppScreen.RELAXATION) }
            ),
            HomeFeatureEntry(
                id = "call_voice",
                icon = Icons.Default.PhoneInTalk,
                title = callVoiceTitle,
                subtitle = callVoiceSubtitle,
                category = HomeToolFilter.AUDIO,
                keywords = "call voice clarity studio mic test microphone",
                testTag = "open_call_voice_studio",
                onClick = { viewModel.navigateTo(AppScreen.CALL_VOICE_STUDIO) }
            ),
            HomeFeatureEntry(
                id = "channel_latency",
                icon = Icons.Default.Speed,
                title = channelLatencyTitle,
                subtitle = "L/R driver check, sweep, balance trim & sync gauge",
                category = HomeToolFilter.AUDIO,
                keywords = "channel balance left right latency sync frequency sweep 20hz 16khz",
                onClick = { viewModel.navigateTo(AppScreen.CHANNEL_LATENCY) }
            )
        ).filter { matchesEntry(it.category, "${it.title} ${it.subtitle} ${it.keywords}") }
    }

    val careEntries = remember(queryTrimmed, homeToolFilter) {
        listOf(
            HomeFeatureEntry(
                id = "find_earbuds",
                icon = Icons.Default.Radar,
                title = "Find My Earbuds",
                subtitle = "Proximity radar & locator chirp",
                category = HomeToolFilter.CARE,
                keywords = "find lost earbuds radar chirp beacon",
                onClick = { viewModel.navigateTo(AppScreen.FIND_MY_EARBUDS) }
            ),
            HomeFeatureEntry(
                id = "fit_test",
                icon = Icons.Default.Verified,
                title = "Ear Tip Fit Test",
                subtitle = "Acoustic seal & ANC check",
                category = HomeToolFilter.CARE,
                keywords = "ear tip fit seal anc test",
                onClick = { viewModel.navigateTo(AppScreen.FIT_TEST) }
            ),
            HomeFeatureEntry(
                id = "hearing_health",
                icon = Icons.Default.HealthAndSafety,
                title = "Hearing Health & Sound Dose",
                subtitle = "WHO 85 dBA exposure limiter & battery cycles",
                category = HomeToolFilter.CARE,
                keywords = "hearing health sound dose volume limiter battery cycles charge guard care",
                onClick = { viewModel.navigateTo(AppScreen.HEARING_HEALTH) }
            ),
            HomeFeatureEntry(
                id = "clean_dust",
                icon = Icons.Default.CleaningServices,
                title = "Clean Dust",
                subtitle = "Resonant grille cleaning pulse",
                category = HomeToolFilter.CARE,
                keywords = "clean dust grille mesh sound pulse",
                onClick = { viewModel.openSoundTool(com.example.audio.ToolMode.CLEAN_DUST) }
            ),
            HomeFeatureEntry(
                id = "drain_moisture",
                icon = Icons.Default.Opacity,
                title = "Drain Moisture",
                subtitle = "145 Hz droplet expulsion sweep",
                category = HomeToolFilter.CARE,
                keywords = "drain water moisture 145hz eject",
                onClick = { viewModel.openSoundTool(com.example.audio.ToolMode.DRAIN_MOISTURE) }
            )
        ).filter { matchesEntry(it.category, "${it.title} ${it.subtitle} ${it.keywords}") }
    }

    val deviceEntries = remember(connectionState.deviceName, queryTrimmed, homeToolFilter) {
        listOf(
            HomeFeatureEntry(
                id = "rename",
                icon = Icons.Default.Edit,
                title = "Rename Earbuds",
                subtitle = connectionState.deviceName ?: "Ronin Eclipse",
                category = HomeToolFilter.CONTROLS,
                keywords = "rename device alias earbuds name",
                onClick = {
                    renameInput = connectionState.deviceName ?: "Ronin Eclipse"
                    showRenameDialog = true
                }
            ),
            HomeFeatureEntry(
                id = "diagnostics",
                icon = Icons.Default.Tune,
                title = "Device Info & Diagnostics",
                subtitle = "GATT services & command logs",
                category = HomeToolFilter.CARE,
                keywords = "diagnostics gatt services logs info firmware",
                onClick = { viewModel.navigateTo(AppScreen.DIAGNOSTICS) }
            ),
            HomeFeatureEntry(
                id = "help",
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                title = "Help & Offline Manual",
                subtitle = "Troubleshooting & pairing guide",
                category = HomeToolFilter.CONTROLS,
                keywords = "help manual guide faq troubleshooting pairing",
                onClick = { viewModel.navigateTo(AppScreen.HELP) }
            )
        ).filter { matchesEntry(it.category, "${it.title} ${it.subtitle} ${it.keywords}") }
    }

    val currentTimeMs = remember(onboardingState.lastFitTestEpochMs, fitReminderSnoozed) {
        System.currentTimeMillis()
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_screen")
    ) {
        val isWide = maxWidth >= 600.dp

        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = EclipseSpacing.ScreenHorizontal,
                end = EclipseSpacing.ScreenHorizontal,
                top = EclipseSpacing.TopBarTopPadding,
                bottom = EclipseSpacing.BottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)
        ) {
            if (!isConnected) {
                item(key = "disconnected_topbar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QuickThemeToggleButton(
                            isDark = eclipseColors.isDark,
                            onToggle = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleQuickDarkLight(eclipseColors.isDark)
                            }
                        )

                        Text(
                            text = stringResource(R.string.title_devices),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Box {
                            IconButton(
                                onClick = { showMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .testTag("more_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = stringResource(R.string.cd_more_options),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Scan for Earbuds", color = MaterialTheme.colorScheme.onSurface) },
                                    onClick = {
                                        showMenu = false
                                        viewModel.navigateTo(AppScreen.SCAN)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Hardware Diagnostics", color = MaterialTheme.colorScheme.onSurface) },
                                    onClick = {
                                        showMenu = false
                                        viewModel.navigateTo(AppScreen.DIAGNOSTICS)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Help & Offline Manual", color = MaterialTheme.colorScheme.onSurface) },
                                    onClick = {
                                        showMenu = false
                                        viewModel.navigateTo(AppScreen.HELP)
                                    },
                                    modifier = Modifier.testTag("menu_help_item")
                                )
                                DropdownMenuItem(
                                    text = { Text("App Settings", color = MaterialTheme.colorScheme.onSurface) },
                                    onClick = {
                                        showMenu = false
                                        viewModel.navigateTo(AppScreen.SETTINGS)
                                    }
                                )
                            }
                        }
                    }
                }

                if (homeError != null) {
                    item(key = "home_error_disconnected") {
                        EclipseInlineErrorBanner(
                            error = homeError,
                            onRecoveryClick = { viewModel.performErrorRecovery(it) },
                            onDismiss = { viewModel.clearError(ErrorScope.HOME) }
                        )
                    }
                }

                if (showLoudVolumeBanner) {
                    item(key = "loud_volume_banner_disconnected") {
                        LoudVolumeSafetyBanner(
                            snapshot = volumeHealth,
                            onCapVolume = { viewModel.capMediaVolumeToSafeLevel() },
                            onDismiss = { viewModel.dismissLoudVolumeWarning() }
                        )
                    }
                }

                item(key = "disconnected_hero") {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 540.dp)
                                .padding(top = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(220.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                                                Color.Transparent
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                EclipseArtwork(height = 190.dp, finish = earbudFinish)
                            }

                            Text(
                                text = lastDeviceName ?: "RONiN ECLIPSE",
                                style = MaterialTheme.typography.headlineMedium,
                                letterSpacing = 1.5.sp,
                                color = MaterialTheme.colorScheme.onBackground
                            )

                            val isConnecting = connectionState.phase == ConnectionPhase.CONNECTING ||
                                connectionState.phase == ConnectionPhase.DISCOVERING_SERVICES

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isConnecting) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.primary
                                        )
                                )
                                Text(
                                    text = when {
                                        connectionState.phase == ConnectionPhase.DISCOVERING_SERVICES -> "CONNECTED • SYNCING SERVICES…"
                                        connectionState.phase == ConnectionPhase.CONNECTING -> "CONNECTING TO EARBUDS…"
                                        lastDeviceAddr != null -> "SAVED • READY TO RECONNECT"
                                        else -> "STANDBY • NOT CONNECTED"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    letterSpacing = 1.5.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val targetId = connectionState.deviceId ?: lastDeviceAddr
                                    if (targetId != null) {
                                        viewModel.connectDevice(targetId)
                                    } else {
                                        viewModel.navigateTo(AppScreen.SCAN)
                                    }
                                },
                                enabled = !isConnecting,
                                shape = RoundedCornerShape(32.dp),
                                modifier = Modifier
                                    .fillMaxWidth(0.88f)
                                    .heightIn(min = 56.dp)
                                    .testTag("connect_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                )
                            ) {
                                if (isConnecting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onSecondary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (connectionState.phase == ConnectionPhase.DISCOVERING_SERVICES) {
                                            "SYNCING SERVICES…"
                                        } else {
                                            "CONNECTING…"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        letterSpacing = 1.2.sp
                                    )
                                } else {
                                    Text(
                                        text = if (lastDeviceAddr != null) "RECONNECT" else "CONNECT EARBUDS",
                                        style = MaterialTheme.typography.labelLarge,
                                        letterSpacing = 1.5.sp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.connectVirtualDemoDevice()
                                },
                                shape = RoundedCornerShape(28.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                                border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth(0.88f)
                                    .heightIn(min = 48.dp)
                                    .testTag("home_virtual_demo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Science,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Try Virtual Emulator Mode",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            TextButton(
                                onClick = { viewModel.navigateTo(AppScreen.SCAN) },
                                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("add_device_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Scan & Pair New Device",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (!onboardingState.isDismissed && !quickStartDismissed) {
                    item(key = "onboarding_disconnected") {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            InteractiveOnboardingChecklistCard(
                                state = onboardingState,
                                isConnected = false,
                                onToggleCollapse = { viewModel.setOnboardingCollapsed(!onboardingState.isCollapsed) },
                                onDismiss = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.dismissOnboarding()
                                },
                                onStepAction = { step ->
                                    when (step) {
                                        OnboardingStep.PAIR_OR_DEMO -> viewModel.connectVirtualDemoDevice()
                                        OnboardingStep.FIT_TEST -> viewModel.navigateTo(AppScreen.FIT_TEST)
                                        OnboardingStep.CHANNEL_SWEEP -> viewModel.navigateTo(AppScreen.CHANNEL_LATENCY)
                                        OnboardingStep.EQ_CONFIGURED -> viewModel.navigateTo(AppScreen.SOUND_SETTINGS)
                                        OnboardingStep.TOUCH_OR_GUARD -> viewModel.navigateTo(AppScreen.TOUCH_SETTINGS)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 560.dp)
                            )
                        }
                    }
                }
            } else {
                item(key = "connected_topbar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.navigateTo(AppScreen.SCAN) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .testTag("devices_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Air,
                                contentDescription = "Manage devices",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Text(
                            text = "RONiN",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QuickThemeToggleButton(
                                isDark = eclipseColors.isDark,
                                onToggle = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.toggleQuickDarkLight(eclipseColors.isDark)
                                }
                            )

                            Box {
                                IconButton(
                                    onClick = { showMenu = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .testTag("more_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = stringResource(R.string.cd_more_options),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false },
                                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Refresh Battery", color = MaterialTheme.colorScheme.onSurface) },
                                        onClick = {
                                            showMenu = false
                                            viewModel.refreshBattery()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Hardware Diagnostics", color = MaterialTheme.colorScheme.onSurface) },
                                        onClick = {
                                            showMenu = false
                                            viewModel.navigateTo(AppScreen.DIAGNOSTICS)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Help & Offline Manual", color = MaterialTheme.colorScheme.onSurface) },
                                        onClick = {
                                            showMenu = false
                                            viewModel.navigateTo(AppScreen.HELP)
                                        },
                                        modifier = Modifier.testTag("menu_help_item")
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Disconnect", color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            showMenu = false
                                            viewModel.disconnectDevice()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                if (homeError != null) {
                    item(key = "home_error_connected") {
                        EclipseInlineErrorBanner(
                            error = homeError,
                            onRecoveryClick = { viewModel.performErrorRecovery(it) },
                            onDismiss = { viewModel.clearError(ErrorScope.HOME) }
                        )
                    }
                }

                if (showLoudVolumeBanner) {
                    item(key = "loud_volume_banner_connected") {
                        LoudVolumeSafetyBanner(
                            snapshot = volumeHealth,
                            onCapVolume = { viewModel.capMediaVolumeToSafeLevel() },
                            onDismiss = { viewModel.dismissLoudVolumeWarning() }
                        )
                    }
                }

                item(key = "connected_device_hero") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.15f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = connectionState.deviceName ?: "RONiN ECLIPSE",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isVirtualDemoActive) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(eclipseColors.warningContainer)
                                            .border(eclipseColors.cardBorderWidth, eclipseColors.warningBorder, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "DEMO",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = eclipseColors.onWarningContainer
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            EarbudBatteryRow(
                                batteryState = batteryState,
                                lowBatteryThreshold = lowBatteryThreshold
                            )

                            val leftPct = batteryState.left.valueOrNull()
                            val rightPct = batteryState.right.valueOrNull()
                            val casePct = batteryState.case.valueOrNull()
                            val minBud = listOfNotNull(leftPct, rightPct).minOrNull()
                            val ancOn = listeningMode == ListeningMode.ANC || listeningMode == ListeningMode.TRANSPARENCY
                            if (minBud != null) {
                                val budHours = BatteryRuntimeEstimator.estimateBudHoursRemaining(
                                    percent = minBud,
                                    ancActive = ancOn,
                                    spatialActive = spatialAudioEnabled
                                )
                                val totalHours = BatteryRuntimeEstimator.estimateTotalWithCaseHours(
                                    leftPercent = leftPct,
                                    rightPercent = rightPct,
                                    casePercent = casePct,
                                    ancActive = ancOn,
                                    spatialActive = spatialAudioEnabled
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (totalHours != null && casePct != null) {
                                        "Est. ${BatteryRuntimeEstimator.formatDuration(budHours)} left • ${BatteryRuntimeEstimator.formatDuration(totalHours)} w/ case"
                                    } else {
                                        "Est. ${BatteryRuntimeEstimator.formatDuration(budHours)} playback left"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("battery_runtime_estimate")
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            EclipseSignalMeter(
                                signalQuality = signalQuality,
                                modifier = Modifier.testTag("home_signal_meter")
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            EclipseCodecBadge(
                                codecInfo = audioCodecInfo,
                                stabilityStatus = linkStabilityState.status,
                                onClick = { viewModel.navigateTo(AppScreen.DIAGNOSTICS) },
                                modifier = Modifier.testTag("home_codec_badge")
                            )

                            if (hasSavedDeviceProfile) {
                                Spacer(modifier = Modifier.height(6.dp))
                                DeviceProfileMemoryBadge()
                            }

                            activeAutomationRule?.let { rule ->
                                Spacer(modifier = Modifier.height(6.dp))
                                EclipseStatusPill(
                                    text = "Auto: ${rule.name}",
                                    accentColor = MaterialTheme.colorScheme.primary,
                                    icon = Icons.Default.Schedule,
                                    onClick = { viewModel.navigateTo(AppScreen.SOUND_SETTINGS) },
                                    modifier = Modifier.testTag("home_active_rule_pill")
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            val healthColor = when (batteryHealthInsights.healthStatus) {
                                BatteryHealthStatus.OPTIMAL -> MaterialTheme.colorScheme.tertiary
                                BatteryHealthStatus.GOOD -> MaterialTheme.colorScheme.primary
                                BatteryHealthStatus.AGING -> eclipseColors.warningAccent
                            }
                            EclipseStatusPill(
                                text = "Cell ${batteryHealthInsights.healthStatus.label} (${batteryHealthInsights.estimatedCapacityPercent}%)" +
                                    if (smartChargeGuardEnabled) " • 80% Guard" else "",
                                accentColor = healthColor,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                borderColor = MaterialTheme.colorScheme.outline,
                                onClick = { viewModel.navigateTo(AppScreen.HEARING_HEALTH) },
                                modifier = Modifier.testTag("home_battery_health_badge")
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Box(
                            modifier = Modifier
                                .weight(0.85f)
                                .height(126.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EclipseArtwork(height = 126.dp, finish = earbudFinish)
                        }
                    }
                }

                val lowComponents = buildList {
                    val leftPct = (batteryState.left as? ReportedValue.Available)?.value
                    val rightPct = (batteryState.right as? ReportedValue.Available)?.value
                    val casePct = (batteryState.case as? ReportedValue.Available)?.value
                    if (leftPct != null && leftPct <= lowBatteryThreshold) add("Left ($leftPct%)")
                    if (rightPct != null && rightPct <= lowBatteryThreshold) add("Right ($rightPct%)")
                    if (casePct != null && casePct <= lowBatteryThreshold) add("Case ($casePct%)")
                }
                if (lowComponents.isNotEmpty()) {
                    item(key = "low_battery_banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(eclipseColors.warningContainer)
                                .border(eclipseColors.cardBorderWidth, eclipseColors.warningBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("low_battery_warning_banner"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "Low battery warning",
                                tint = eclipseColors.warningAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Low battery alert (≤ $lowBatteryThreshold%): ${lowComponents.joinToString(", ")}. Place in charging case soon.",
                                style = MaterialTheme.typography.bodySmall,
                                color = eclipseColors.onWarningContainer
                            )
                        }
                    }
                }

                val isFitDue = !fitReminderSnoozed && onboardingState.isFitReminderDue(currentTimeMs)
                if (isFitDue) {
                    item(key = "fit_reminder_banner") {
                        FitReminderBanner(
                            daysSince = onboardingState.daysSinceLastFitTest(currentTimeMs),
                            onTestFit = { viewModel.navigateTo(AppScreen.FIT_TEST) },
                            onLater = { viewModel.snoozeFitReminder() }
                        )
                    }
                }

                item(key = "listening_mode_selector") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ListeningModeSelector(
                            activeMode = listeningMode,
                            pendingMode = pendingMode,
                            onSelectMode = { viewModel.selectListeningMode(it) }
                        )

                        AnimatedVisibility(
                            visible = listeningMode == ListeningMode.ANC,
                            enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
                            exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
                        ) {
                            EclipseMinimalCard(
                                modifier = Modifier
                                    .padding(top = EclipseSpacing.ElementGap)
                                    .testTag("anc_tuning_card")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.anc_tuning_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        letterSpacing = 1.sp
                                    )
                                    Text(
                                        text = "${ancStrengthDraft.roundToInt()}%",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = stringResource(R.string.anc_strength_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Slider(
                                    value = ancStrengthDraft,
                                    onValueChange = { ancStrengthDraft = it },
                                    onValueChangeFinished = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.setAncTuning(ancStrengthDraft.roundToInt(), windNoiseReduction)
                                    },
                                    valueRange = 25f..100f,
                                    steps = 2,
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.primary,
                                        activeTrackColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("anc_strength_slider")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 10.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.anc_wind_title),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(R.string.anc_wind_subtitle),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = windNoiseReduction,
                                        onCheckedChange = { enabled ->
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.setAncTuning(ancStrengthPercent, enabled)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                            checkedTrackColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.testTag("wind_reduction_switch")
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "smart_scenes_strip") {
                    SmartAudioSceneStrip(
                        activeScene = activeAudioScene,
                        onSelectScene = { scene ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.applyAudioScene(scene)
                        }
                    )
                }

                item(key = "pinned_contexts_strip") {
                    PinnedActivityContextStrip(
                        activeContext = activeActivityContext,
                        onSelectContext = { contextId ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.applyPinnedActivityContext(contextId)
                        }
                    )
                }

                if (!onboardingState.isDismissed && !quickStartDismissed && !onboardingState.isAllComplete) {
                    item(key = "onboarding_connected") {
                        InteractiveOnboardingChecklistCard(
                            state = onboardingState,
                            isConnected = true,
                            onToggleCollapse = { viewModel.setOnboardingCollapsed(!onboardingState.isCollapsed) },
                            onDismiss = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.dismissOnboarding()
                            },
                            onStepAction = { step ->
                                when (step) {
                                    OnboardingStep.PAIR_OR_DEMO -> viewModel.navigateTo(AppScreen.SCAN)
                                    OnboardingStep.FIT_TEST -> viewModel.navigateTo(AppScreen.FIT_TEST)
                                    OnboardingStep.CHANNEL_SWEEP -> viewModel.navigateTo(AppScreen.CHANNEL_LATENCY)
                                    OnboardingStep.EQ_CONFIGURED -> viewModel.navigateTo(AppScreen.SOUND_SETTINGS)
                                    OnboardingStep.TOUCH_OR_GUARD -> viewModel.navigateTo(AppScreen.TOUCH_SETTINGS)
                                }
                            }
                        )
                    }
                }

                item(key = "quick_eq_strip") {
                    QuickEqPresetStrip(
                        presets = savedEqProfiles,
                        activeProfileId = activeEqProfile.id,
                        onSelectPreset = { profile ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.selectEqProfile(profile)
                        },
                        onOpenEqualizer = { viewModel.navigateTo(AppScreen.EQUALIZER) }
                    )
                }

                item(key = "volume_health_summary") {
                    VolumeHealthSummaryCard(
                        snapshot = volumeHealth,
                        onOpenHearingHealth = { viewModel.navigateTo(AppScreen.HEARING_HEALTH) }
                    )
                }

                item(key = "home_search_and_filter") {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        EclipseSearchField(
                            query = homeSearchQuery,
                            onQueryChange = { homeSearchQuery = it },
                            placeholder = stringResource(R.string.home_search_hint),
                            testTag = "home_search_field",
                            clearTestTag = "home_clear_search_button"
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        EclipseFilterBar(scrollable = true) {
                            HomeToolFilter.entries.forEach { cat ->
                                EclipseFilterChip(
                                    label = cat.label,
                                    selected = homeToolFilter == cat,
                                    onClick = { homeToolFilter = cat },
                                    showCheckWhenSelected = true,
                                    testTag = "home_filter_${cat.name.lowercase(Locale.US)}"
                                )
                            }
                        }
                    }
                }

                if (showTouchTile || showAudioTile) {
                    item(key = "primary_action_tiles") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (showTouchTile) {
                                ActionTile(
                                    title = "Touch Controls",
                                    subtitle = "Gestures & tap actions",
                                    icon = Icons.Default.TouchApp,
                                    containerColor = eclipseColors.touchTileContainer,
                                    borderColor = eclipseColors.touchTileBorder,
                                    iconTint = eclipseColors.touchTileAccent,
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.navigateTo(AppScreen.TOUCH_SETTINGS) }
                                )
                            }
                            if (showAudioTile) {
                                ActionTile(
                                    title = "Audio Studio",
                                    subtitle = "10-band EQ & presets",
                                    icon = Icons.Default.GraphicEq,
                                    containerColor = eclipseColors.soundTileContainer,
                                    borderColor = eclipseColors.soundTileBorder,
                                    iconTint = eclipseColors.soundTileAccent,
                                    modifier = Modifier.weight(1f),
                                    onClick = { viewModel.navigateTo(AppScreen.SOUND_SETTINGS) }
                                )
                            }
                        }
                    }
                }

                val nothingMatches = !showTouchTile && !showAudioTile &&
                    audioEntries.isEmpty() && careEntries.isEmpty() && deviceEntries.isEmpty()

                if (nothingMatches) {
                    item(key = "home_empty_search") {
                        EclipseMinimalCard(modifier = Modifier.testTag("home_empty_search_card")) {
                            Text(
                                text = stringResource(R.string.search_empty_results),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    homeSearchQuery = ""
                                    homeToolFilter = HomeToolFilter.ALL
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                                border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("home_reset_filters_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_reset_filters), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                } else if (isWide) {
                    item(key = "wide_feature_groups") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                if (audioEntries.isNotEmpty()) {
                                    UtilityCategorySection(
                                        title = "Audio & Acoustics",
                                        expanded = audioGroupExpanded || queryTrimmed.isNotEmpty(),
                                        onToggle = { audioGroupExpanded = !audioGroupExpanded }
                                    ) {
                                        audioEntries.forEach { item ->
                                            FeatureRowItem(
                                                icon = item.icon,
                                                title = item.title,
                                                subtitle = item.subtitle,
                                                modifier = item.testTag?.let { Modifier.testTag(it) } ?: Modifier,
                                                onClick = item.onClick
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                }

                                if (deviceEntries.isNotEmpty()) {
                                    UtilityCategorySection(
                                        title = "Device & Support",
                                        expanded = deviceGroupExpanded || queryTrimmed.isNotEmpty(),
                                        onToggle = { deviceGroupExpanded = !deviceGroupExpanded }
                                    ) {
                                        deviceEntries.forEach { item ->
                                            FeatureRowItem(
                                                icon = item.icon,
                                                title = item.title,
                                                subtitle = item.subtitle,
                                                modifier = item.testTag?.let { Modifier.testTag(it) } ?: Modifier,
                                                onClick = item.onClick
                                            )
                                        }
                                    }
                                }
                            }

                            if (careEntries.isNotEmpty()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    UtilityCategorySection(
                                        title = "Care & Diagnostics",
                                        expanded = careGroupExpanded || queryTrimmed.isNotEmpty(),
                                        onToggle = { careGroupExpanded = !careGroupExpanded }
                                    ) {
                                        careEntries.forEach { item ->
                                            FeatureRowItem(
                                                icon = item.icon,
                                                title = item.title,
                                                subtitle = item.subtitle,
                                                modifier = item.testTag?.let { Modifier.testTag(it) } ?: Modifier,
                                                onClick = item.onClick
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (audioEntries.isNotEmpty()) {
                        item(key = "section_audio") {
                            UtilityCategorySection(
                                title = "Audio & Acoustics",
                                expanded = audioGroupExpanded || queryTrimmed.isNotEmpty(),
                                onToggle = { audioGroupExpanded = !audioGroupExpanded }
                            ) {
                                audioEntries.forEach { item ->
                                    FeatureRowItem(
                                        icon = item.icon,
                                        title = item.title,
                                        subtitle = item.subtitle,
                                        modifier = item.testTag?.let { Modifier.testTag(it) } ?: Modifier,
                                        onClick = item.onClick
                                    )
                                }
                            }
                        }
                    }

                    if (careEntries.isNotEmpty()) {
                        item(key = "section_care") {
                            UtilityCategorySection(
                                title = "Care & Diagnostics",
                                expanded = careGroupExpanded || queryTrimmed.isNotEmpty(),
                                onToggle = { careGroupExpanded = !careGroupExpanded }
                            ) {
                                careEntries.forEach { item ->
                                    FeatureRowItem(
                                        icon = item.icon,
                                        title = item.title,
                                        subtitle = item.subtitle,
                                        modifier = item.testTag?.let { Modifier.testTag(it) } ?: Modifier,
                                        onClick = item.onClick
                                    )
                                }
                            }
                        }
                    }

                    if (deviceEntries.isNotEmpty()) {
                        item(key = "section_device") {
                            UtilityCategorySection(
                                title = "Device & Support",
                                expanded = deviceGroupExpanded || queryTrimmed.isNotEmpty(),
                                onToggle = { deviceGroupExpanded = !deviceGroupExpanded }
                            ) {
                                deviceEntries.forEach { item ->
                                    FeatureRowItem(
                                        icon = item.icon,
                                        title = item.title,
                                        subtitle = item.subtitle,
                                        modifier = item.testTag?.let { Modifier.testTag(it) } ?: Modifier,
                                        onClick = item.onClick
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = {
                showRenameDialog = false
                renameError = null
            },
            title = {
                Text(
                    text = "Rename Earbuds",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column {
                    Text(
                        text = "Enter a custom display alias (1–28 characters) for your Ronin Eclipse earbuds:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = renameInput,
                        onValueChange = {
                            renameInput = it.take(28)
                            renameError = null
                        },
                        isError = renameError != null,
                        supportingText = renameError?.let { err ->
                            { Text(err, color = MaterialTheme.colorScheme.error) }
                        },
                        colors = eclipseOutlinedTextFieldColors(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rename_earbuds_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = renameInput.trim()
                        if (cleaned.isEmpty()) {
                            renameError = "Enter at least 1 character."
                        } else {
                            renameError = null
                            showRenameDialog = false
                            viewModel.renameEarbuds(cleaned)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRenameDialog = false
                        renameError = null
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
