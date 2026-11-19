package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.AudioScene
import com.example.domain.BatteryHealthStatus
import com.example.domain.BatteryRuntimeEstimator
import com.example.domain.ConnectionPhase
import com.example.domain.EqProfile
import com.example.domain.ErrorScope
import com.example.domain.ListeningMode
import com.example.domain.ReportedValue
import com.example.domain.VolumeExposureZone
import com.example.domain.VolumeHealthSnapshot
import com.example.ui.components.EarbudBatteryRow
import com.example.ui.components.EclipseArtwork
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseInlineErrorBanner
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseSearchField
import com.example.ui.components.EclipseSignalMeter
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EqMiniSparkline
import com.example.ui.components.ListeningModeSelector
import com.example.ui.components.eclipseOutlinedTextFieldColors
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel
import kotlin.math.roundToInt

private enum class HomeToolFilter(val label: String) {
    ALL("All"),
    AUDIO("Audio"),
    CONTROLS("Controls"),
    CARE("Care")
}

private data class HomeFeatureEntry(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val category: HomeToolFilter,
    val keywords: String,
    val testTag: String? = null,
    val onClick: () -> Unit
)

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
    val volumeHealth by viewModel.volumeHealthSnapshot.collectAsState()
    val activeError by viewModel.activeError.collectAsState()

    val homeError = activeError?.takeIf {
        it.scope == ErrorScope.HOME || it.scope == ErrorScope.GLOBAL
    }

    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current

    var showMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf("") }
    var renameError by remember { mutableStateOf<String?>(null) }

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
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_screen")
    ) {
        val isWide = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = EclipseSpacing.ScreenHorizontal)
        ) {
            if (!isConnected) {
                // Top Bar for Disconnected Devices Screen
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = EclipseSpacing.TopBarTopPadding,
                            bottom = EclipseSpacing.TopBarBottomPadding
                        ),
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

                EclipseInlineErrorBanner(
                    error = homeError,
                    onRecoveryClick = { viewModel.performErrorRecovery(it) },
                    onDismiss = { viewModel.clearError(ErrorScope.HOME) }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Centered Devices Hero
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .align(Alignment.CenterHorizontally),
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Text(
                            text = if (lastDeviceAddr != null) "SAVED • READY TO RECONNECT" else "STANDBY • NOT CONNECTED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 1.5.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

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

                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.connectVirtualDemoDevice()
                        },
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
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

                if (!quickStartDismissed) {
                    Spacer(modifier = Modifier.height(14.dp))
                    GuidedQuickStartCard(
                        onConnectDemo = { viewModel.connectVirtualDemoDevice() },
                        onOpenFitTest = { viewModel.navigateTo(AppScreen.FIT_TEST) },
                        onOpenSettings = { viewModel.navigateTo(AppScreen.SETTINGS) },
                        onDismiss = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.dismissQuickStart()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .align(Alignment.CenterHorizontally)
                    )
                }

                Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
            } else {
                // Connected Device Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = EclipseSpacing.TopBarTopPadding,
                            bottom = EclipseSpacing.TopBarBottomPadding
                        ),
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

                EclipseInlineErrorBanner(
                    error = homeError,
                    onRecoveryClick = { viewModel.performErrorRecovery(it) },
                    onDismiss = { viewModel.clearError(ErrorScope.HOME) }
                )

                // Header Section with Device Title, Battery pills, and Earbuds Artwork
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
                                        .border(1.dp, eclipseColors.warningBorder, RoundedCornerShape(6.dp))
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

                        // Estimated Remaining Playback Runtime Pill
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

                        Spacer(modifier = Modifier.height(8.dp))
                        val healthColor = when (batteryHealthInsights.healthStatus) {
                            BatteryHealthStatus.OPTIMAL -> MaterialTheme.colorScheme.tertiary
                            BatteryHealthStatus.GOOD -> MaterialTheme.colorScheme.primary
                            BatteryHealthStatus.AGING -> eclipseColors.warningAccent
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button) { viewModel.navigateTo(AppScreen.HEARING_HEALTH) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("home_battery_health_badge")
                        ) {
                            Text(
                                text = "Cell ${batteryHealthInsights.healthStatus.label} (${batteryHealthInsights.estimatedCapacityPercent}%)" +
                                    if (smartChargeGuardEnabled) " • 80% Guard" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = healthColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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

                // Low-Battery Warning Banner
                val lowComponents = buildList {
                    val leftPct = (batteryState.left as? ReportedValue.Available)?.value
                    val rightPct = (batteryState.right as? ReportedValue.Available)?.value
                    val casePct = (batteryState.case as? ReportedValue.Available)?.value
                    if (leftPct != null && leftPct <= lowBatteryThreshold) add("Left ($leftPct%)")
                    if (rightPct != null && rightPct <= lowBatteryThreshold) add("Right ($rightPct%)")
                    if (casePct != null && casePct <= lowBatteryThreshold) add("Case ($casePct%)")
                }
                if (lowComponents.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(eclipseColors.warningContainer)
                            .border(1.dp, eclipseColors.warningBorder, RoundedCornerShape(14.dp))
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

                Spacer(modifier = Modifier.height(EclipseSpacing.SectionGap))

                // Listening Mode Selector Capsule
                ListeningModeSelector(
                    activeMode = listeningMode,
                    pendingMode = pendingMode,
                    onSelectMode = { viewModel.selectListeningMode(it) }
                )

                // ANC Fine-Tuning Panel (shown cleanly when ANC is active)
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

                Spacer(modifier = Modifier.height(EclipseSpacing.SectionGap))

                // Smart 1-Tap Audio Scenes Strip
                SmartAudioSceneStrip(
                    activeScene = activeAudioScene,
                    onSelectScene = { scene ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.applyAudioScene(scene)
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Quick 1-Tap EQ Preset Strip
                QuickEqPresetStrip(
                    presets = savedEqProfiles,
                    activeProfileId = activeEqProfile.id,
                    onSelectPreset = { profile ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.selectEqProfile(profile)
                    },
                    onOpenEqualizer = { viewModel.navigateTo(AppScreen.EQUALIZER) }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Listening Volume & Ear Health Summary Card
                VolumeHealthSummaryCard(
                    snapshot = volumeHealth,
                    onOpenHearingHealth = { viewModel.navigateTo(AppScreen.HEARING_HEALTH) }
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Quick-Search & Category Filter Bar for Tools & Utilities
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
                            testTag = "home_filter_${cat.name.lowercase()}"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                val queryTrimmed = homeSearchQuery.trim()
                val matchesEntry: (HomeToolFilter, String) -> Boolean = { category, searchable ->
                    val catOk = homeToolFilter == HomeToolFilter.ALL || homeToolFilter == category
                    val qOk = queryTrimmed.isEmpty() || searchable.contains(queryTrimmed, ignoreCase = true)
                    catOk && qOk
                }

                val showTouchTile = matchesEntry(HomeToolFilter.CONTROLS, "Touch Controls Gestures tap actions single double triple")
                val showAudioTile = matchesEntry(HomeToolFilter.AUDIO, "Audio Studio 10-band EQ presets curves sound")

                if (showTouchTile || showAudioTile) {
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
                    Spacer(modifier = Modifier.height(18.dp))
                }

                val callVoiceTitle = stringResource(R.string.title_call_voice_studio)
                val callVoiceSubtitle = stringResource(R.string.call_voice_subtitle)
                val channelLatencyTitle = stringResource(R.string.title_channel_latency)

                val audioEntries = listOf(
                    HomeFeatureEntry(
                        icon = Icons.Default.Equalizer,
                        title = "10-Band Equalizer Studio",
                        subtitle = "Custom curves, A/B compare & bass boost",
                        category = HomeToolFilter.AUDIO,
                        keywords = "equalizer eq studio custom curves ab bass boost virtualizer",
                        onClick = { viewModel.navigateTo(AppScreen.EQUALIZER) }
                    ),
                    HomeFeatureEntry(
                        icon = Icons.Default.SurroundSound,
                        title = "Spatial Soundstage Studio",
                        subtitle = "Adjust virtual room width & warmth",
                        category = HomeToolFilter.AUDIO,
                        keywords = "spatial soundstage room width warmth 3d surround",
                        onClick = { viewModel.navigateTo(AppScreen.SPATIAL_AUDIO) }
                    ),
                    HomeFeatureEntry(
                        icon = Icons.Default.Hearing,
                        title = "Hearing Assist",
                        subtitle = "Live mic clarity amplification",
                        category = HomeToolFilter.AUDIO,
                        keywords = "hearing assist mic ambient amplification clarity",
                        onClick = { viewModel.navigateTo(AppScreen.HEARING_ASSIST) }
                    ),
                    HomeFeatureEntry(
                        icon = Icons.Default.Spa,
                        title = "Soundscapes & Focus",
                        subtitle = "Ambient rain, forest & brown noise",
                        category = HomeToolFilter.AUDIO,
                        keywords = "soundscapes sleep relaxation rain forest brown noise fade",
                        onClick = { viewModel.navigateTo(AppScreen.RELAXATION) }
                    ),
                    HomeFeatureEntry(
                        icon = Icons.Default.PhoneInTalk,
                        title = callVoiceTitle,
                        subtitle = callVoiceSubtitle,
                        category = HomeToolFilter.AUDIO,
                        keywords = "call voice clarity studio mic test microphone",
                        testTag = "open_call_voice_studio",
                        onClick = { viewModel.navigateTo(AppScreen.CALL_VOICE_STUDIO) }
                    ),
                    HomeFeatureEntry(
                        icon = Icons.Default.Speed,
                        title = channelLatencyTitle,
                        subtitle = "L/R driver check, sweep, balance trim & sync gauge",
                        category = HomeToolFilter.AUDIO,
                        keywords = "channel balance left right latency sync frequency sweep 20hz 16khz",
                        onClick = { viewModel.navigateTo(AppScreen.CHANNEL_LATENCY) }
                    )
                ).filter { matchesEntry(it.category, "${it.title} ${it.subtitle} ${it.keywords}") }

                val careEntries = listOf(
                    HomeFeatureEntry(
                        icon = Icons.Default.Radar,
                        title = "Find My Earbuds",
                        subtitle = "Proximity radar & locator chirp",
                        category = HomeToolFilter.CARE,
                        keywords = "find lost earbuds radar chirp beacon",
                        onClick = { viewModel.navigateTo(AppScreen.FIND_MY_EARBUDS) }
                    ),
                    HomeFeatureEntry(
                        icon = Icons.Default.Verified,
                        title = "Ear Tip Fit Test",
                        subtitle = "Acoustic seal & ANC check",
                        category = HomeToolFilter.CARE,
                        keywords = "ear tip fit seal anc test",
                        onClick = { viewModel.navigateTo(AppScreen.FIT_TEST) }
                    ),
                    HomeFeatureEntry(
                        icon = Icons.Default.HealthAndSafety,
                        title = "Hearing Health & Sound Dose",
                        subtitle = "WHO 85 dBA exposure limiter & battery cycles",
                        category = HomeToolFilter.CARE,
                        keywords = "hearing health sound dose volume limiter battery cycles charge guard care",
                        onClick = { viewModel.navigateTo(AppScreen.HEARING_HEALTH) }
                    ),
                    HomeFeatureEntry(
                        icon = Icons.Default.CleaningServices,
                        title = "Clean Dust",
                        subtitle = "Resonant grille cleaning pulse",
                        category = HomeToolFilter.CARE,
                        keywords = "clean dust grille mesh sound pulse",
                        onClick = { viewModel.openSoundTool(com.example.audio.ToolMode.CLEAN_DUST) }
                    ),
                    HomeFeatureEntry(
                        icon = Icons.Default.Opacity,
                        title = "Drain Moisture",
                        subtitle = "145 Hz droplet expulsion sweep",
                        category = HomeToolFilter.CARE,
                        keywords = "drain water moisture 145hz eject",
                        onClick = { viewModel.openSoundTool(com.example.audio.ToolMode.DRAIN_MOISTURE) }
                    )
                ).filter { matchesEntry(it.category, "${it.title} ${it.subtitle} ${it.keywords}") }

                val deviceEntries = listOf(
                    HomeFeatureEntry(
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
                        icon = Icons.Default.Tune,
                        title = "Device Info & Diagnostics",
                        subtitle = "GATT services & command logs",
                        category = HomeToolFilter.CARE,
                        keywords = "diagnostics gatt services logs info firmware",
                        onClick = { viewModel.navigateTo(AppScreen.DIAGNOSTICS) }
                    ),
                    HomeFeatureEntry(
                        icon = Icons.Default.HelpOutline,
                        title = "Help & Offline Manual",
                        subtitle = "Troubleshooting & pairing guide",
                        category = HomeToolFilter.CONTROLS,
                        keywords = "help manual guide faq troubleshooting pairing",
                        onClick = { viewModel.navigateTo(AppScreen.HELP) }
                    )
                ).filter { matchesEntry(it.category, "${it.title} ${it.subtitle} ${it.keywords}") }

                val nothingMatches = !showTouchTile && !showAudioTile &&
                    audioEntries.isEmpty() && careEntries.isEmpty() && deviceEntries.isEmpty()

                if (nothingMatches) {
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
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("home_reset_filters_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_reset_filters), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else if (isWide) {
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
                } else {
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

                    if (careEntries.isNotEmpty()) {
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

                Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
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

@Composable
private fun VolumeHealthSummaryCard(
    snapshot: VolumeHealthSnapshot,
    onOpenHearingHealth: () -> Unit
) {
    val eclipseColors = LocalEclipseColors.current
    val zoneColor = when (snapshot.zone) {
        VolumeExposureZone.QUIET -> MaterialTheme.colorScheme.tertiary
        VolumeExposureZone.SAFE -> MaterialTheme.colorScheme.primary
        VolumeExposureZone.LOUD -> eclipseColors.warningAccent
    }
    EclipseMinimalCard(
        onClick = onOpenHearingHealth,
        modifier = Modifier.testTag("home_volume_health_card")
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
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = zoneColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.volume_health_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(zoneColor.copy(alpha = 0.16f))
                    .border(1.dp, zoneColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${snapshot.estimatedDba} dBA • ${snapshot.zone.label}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = zoneColor
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Media Level: ${snapshot.volumePercent}%",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "WHO Daily Dose: ${snapshot.dailyDosePercent}%",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        LinearProgressIndicator(
            progress = { (snapshot.dailyDosePercent / 100f).coerceIn(0f, 1f) },
            color = zoneColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = snapshot.guidance,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.volume_health_open),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun QuickThemeToggleButton(
    isDark: Boolean,
    onToggle: () -> Unit
) {
    val label = if (isDark) "Switch to Light mode" else "Switch to Dark mode"
    IconButton(
        onClick = onToggle,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .semantics { contentDescription = label }
            .testTag("quick_theme_toggle")
    ) {
        Icon(
            imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun SmartAudioSceneStrip(
    activeScene: AudioScene?,
    onSelectScene: (AudioScene) -> Unit
) {
    val eclipseColors = LocalEclipseColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.home_scenes_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp
            )
            Text(
                text = activeScene?.subtitle ?: stringResource(R.string.home_scenes_subtitle),
                style = MaterialTheme.typography.labelSmall,
                color = if (activeScene != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_smart_scenes_strip"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(AudioScene.entries, key = { it.name }) { scene ->
                val isSelected = scene == activeScene
                val bg = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                val fg = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                val borderCol = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline

                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bg)
                        .border(eclipseColors.cardBorderWidth, borderCol, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button) { onSelectScene(scene) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("audio_scene_${scene.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = scene.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun GuidedQuickStartCard(
    onConnectDemo: () -> Unit,
    onOpenFitTest: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val eclipseColors = LocalEclipseColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            .padding(16.dp)
            .testTag("guided_quick_start_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.quickstart_badge),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.sp
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("dismiss_quick_start_button")
            ) {
                Text(
                    text = stringResource(R.string.quickstart_dismiss),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = stringResource(R.string.quickstart_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.quickstart_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onConnectDemo,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("1. Try Demo", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenFitTest,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("2. Fit Test", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("3. Themes", style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun QuickEqPresetStrip(
    presets: List<EqProfile>,
    activeProfileId: String,
    onSelectPreset: (EqProfile) -> Unit,
    onOpenEqualizer: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "QUICK EQ PRESETS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp
            )
            TextButton(
                onClick = onOpenEqualizer,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = "Open Studio",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_quick_eq_strip"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(presets.take(8), key = { it.id }) { profile ->
                val isSelected = profile.id == activeProfileId
                val bg = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface
                val fg = if (isSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface
                val borderCol = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline

                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bg)
                        .border(1.dp, borderCol, RoundedCornerShape(14.dp))
                        .clickable(role = Role.Button) { onSelectPreset(profile) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EqMiniSparkline(
                        bands = profile.bands,
                        lineColor = if (isSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(width = 28.dp, height = 16.dp)
                    )
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun UtilityCategorySection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "chevron_rot"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp
            )
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(rotation)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun ActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    containerColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .heightIn(min = 128.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconTint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FeatureRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(LocalEclipseColors.current.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart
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
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}
