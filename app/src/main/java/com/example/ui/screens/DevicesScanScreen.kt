package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Tune
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.bluetooth.Compatibility
import com.example.bluetooth.NearbyDevice
import com.example.domain.AppError
import com.example.domain.AudioCodecInfo
import com.example.domain.ConnectionPhase
import com.example.domain.ErrorScope
import com.example.domain.ErrorSeverity
import com.example.domain.LinkStabilityState
import com.example.domain.LinkStabilityStatus
import com.example.domain.RecoveryActionType
import com.example.domain.SignalQualityState
import com.example.ui.components.EclipseArtwork
import com.example.ui.components.EclipseCodecBadge
import com.example.ui.components.EclipseInlineErrorBanner
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseSectionLabel
import com.example.ui.components.EclipseSignalMeter
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseStatusPill
import com.example.ui.components.EclipseTopBar
import com.example.ui.theme.EarbudFinish
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel

@Composable
fun DevicesScanScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val connectionState by viewModel.bluetoothRepository.connectionState.collectAsState()
    val nearbyDevices by viewModel.bluetoothRepository.nearbyDevices.collectAsState()
    val earbudFinish by viewModel.earbudFinish.collectAsState()
    val signalQuality by viewModel.signalQualityState.collectAsState()
    val audioCodecInfo by viewModel.audioCodecInfo.collectAsState()
    val linkStabilityState by viewModel.linkStabilityState.collectAsState()
    val activeError by viewModel.activeError.collectAsState()
    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current

    val scanError = activeError?.takeIf { it.scope == ErrorScope.SCAN }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.isNotEmpty() && permissions.values.all { it }
        if (allGranted) {
            viewModel.clearError(ErrorScope.SCAN)
            viewModel.startBleScan()
        } else {
            viewModel.reportError(
                AppError(
                    title = "Bluetooth Permission Needed",
                    message = "Allow Nearby Devices / Bluetooth access to discover real earbuds, or try Virtual Emulator Mode.",
                    severity = ErrorSeverity.ERROR,
                    recoveryLabel = "Use Virtual Demo",
                    recoveryAction = RecoveryActionType.USE_VIRTUAL_DEMO,
                    scope = ErrorScope.SCAN
                )
            )
        }
    }

    val isScanning = connectionState.phase == ConnectionPhase.SCANNING
    val isConnecting = connectionState.phase == ConnectionPhase.CONNECTING ||
        connectionState.phase == ConnectionPhase.DISCOVERING_SERVICES
    val isConnected = connectionState.phase == ConnectionPhase.READY

    val primaryAction: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val target = nearbyDevices.firstOrNull { it.compatibility == Compatibility.VERIFIED_ECLIPSE }
            ?: nearbyDevices.firstOrNull()
        if (isConnected) {
            viewModel.disconnectDevice()
        } else if (target != null) {
            viewModel.connectDevice(target.id)
        } else {
            requestScanPermissions(permissionLauncher)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("devices_scan_screen")
    ) {
        EclipseTopBar(
            title = stringResource(R.string.title_devices),
            onBack = { viewModel.navigateBack() },
            trailingIcon = Icons.Default.Tune,
            trailingContentDescription = stringResource(R.string.title_diagnostics),
            trailingTestTag = "scan_diagnostics_button",
            onTrailingClick = { viewModel.navigateTo(AppScreen.DIAGNOSTICS) }
        )

        EclipseInlineErrorBanner(
            error = scanError,
            onRecoveryClick = { err ->
                viewModel.performErrorRecovery(
                    error = err,
                    onRequestBlePermission = { requestScanPermissions(permissionLauncher) }
                )
            },
            onDismiss = { viewModel.clearError(ErrorScope.SCAN) },
            modifier = Modifier.padding(horizontal = EclipseSpacing.ScreenHorizontal)
        )

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = EclipseSpacing.ScreenHorizontal)
        ) {
            val isWide = maxWidth >= 600.dp

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.46f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ScanHeroPane(
                            earbudFinish = earbudFinish,
                            isConnected = isConnected,
                            isConnecting = isConnecting,
                            isScanning = isScanning,
                            signalQuality = signalQuality,
                            onPrimaryAction = primaryAction,
                            onScanClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                requestScanPermissions(permissionLauncher)
                            }
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(0.54f)
                            .fillMaxHeight()
                    ) {
                        item {
                            VirtualSandboxCard(
                                onConnectVirtual = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.connectVirtualDemoDevice()
                                }
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            CodecAndLinkGuardCard(
                                codecInfo = audioCodecInfo,
                                linkStability = linkStabilityState,
                                isConnected = isConnected,
                                borderWidth = eclipseColors.cardBorderWidth,
                                onToggleGuard = { viewModel.setLinkStabilityGuard(it) },
                                onRefreshLink = { viewModel.triggerLinkRefresh() },
                                onReconnect = { viewModel.reconnectLastDevice() }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        if (nearbyDevices.isNotEmpty()) {
                            item {
                                DetectedHeaderRow(
                                    isScanning = isScanning,
                                    onStopScan = { viewModel.stopBleScan() }
                                )
                            }
                            items(nearbyDevices) { device ->
                                DetectedDeviceRow(
                                    device = device,
                                    borderWidth = eclipseColors.cardBorderWidth,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.connectDevice(device.id)
                                    }
                                )
                            }
                        }
                        item { Spacer(modifier = Modifier.height(32.dp)) }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        ScanHeroPane(
                            earbudFinish = earbudFinish,
                            isConnected = isConnected,
                            isConnecting = isConnecting,
                            isScanning = isScanning,
                            signalQuality = signalQuality,
                            onPrimaryAction = primaryAction,
                            onScanClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                requestScanPermissions(permissionLauncher)
                            }
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        VirtualSandboxCard(
                            onConnectVirtual = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.connectVirtualDemoDevice()
                            }
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        CodecAndLinkGuardCard(
                            codecInfo = audioCodecInfo,
                            linkStability = linkStabilityState,
                            isConnected = isConnected,
                            borderWidth = eclipseColors.cardBorderWidth,
                            onToggleGuard = { viewModel.setLinkStabilityGuard(it) },
                            onRefreshLink = { viewModel.triggerLinkRefresh() },
                            onReconnect = { viewModel.reconnectLastDevice() }
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                    }

                    if (nearbyDevices.isNotEmpty()) {
                        item {
                            DetectedHeaderRow(
                                isScanning = isScanning,
                                onStopScan = { viewModel.stopBleScan() }
                            )
                        }
                        items(nearbyDevices) { device ->
                            DetectedDeviceRow(
                                device = device,
                                borderWidth = eclipseColors.cardBorderWidth,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.connectDevice(device.id)
                                }
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(40.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanHeroPane(
    earbudFinish: EarbudFinish,
    isConnected: Boolean,
    isConnecting: Boolean,
    isScanning: Boolean,
    signalQuality: SignalQualityState,
    onPrimaryAction: () -> Unit,
    onScanClick: () -> Unit
) {
    val eclipseColors = LocalEclipseColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EclipseArtwork(
            modifier = Modifier.fillMaxWidth(0.92f),
            height = 220.dp,
            finish = earbudFinish
        )
        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "RONiN ECLIPSE",
            style = MaterialTheme.typography.headlineSmall,
            letterSpacing = 2.sp,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isConnected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(
                    when {
                        isConnected -> R.string.scan_connected
                        isConnecting -> R.string.scan_connecting
                        else -> R.string.scan_ready
                    }
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.sp
            )
        }

        if (isConnected) {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(EclipseSpacing.CardRadius))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(EclipseSpacing.CardRadius))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("scan_signal_meter")
            ) {
                EclipseSignalMeter(
                    signalQuality = signalQuality,
                    showSummary = true
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        Button(
            onClick = onPrimaryAction,
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .heightIn(min = 54.dp)
                .clip(RoundedCornerShape(27.dp))
                .testTag("connect_primary_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            )
        ) {
            if (isConnecting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onSecondary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(stringResource(R.string.scan_connecting), style = MaterialTheme.typography.labelLarge, letterSpacing = 1.5.sp)
            } else {
                Text(
                    text = if (isConnected) "DISCONNECT" else "CONNECT",
                    style = MaterialTheme.typography.labelLarge,
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(
            onClick = onScanClick,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("add_device_button")
        ) {
            if (isScanning) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scanning nearby...", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            } else {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Add Device",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun VirtualSandboxCard(onConnectVirtual: () -> Unit) {
    val eclipseColors = LocalEclipseColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("emulator_test_mode_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = eclipseColors.warningContainer),
        border = BorderStroke(eclipseColors.cardBorderWidth, eclipseColors.warningBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(eclipseColors.warningAccent.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Science,
                        contentDescription = null,
                        tint = eclipseColors.warningAccent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.scan_emulator_title),
                    style = MaterialTheme.typography.labelSmall,
                    color = eclipseColors.onWarningContainer,
                    letterSpacing = 1.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.scan_emulator_body),
                style = MaterialTheme.typography.bodySmall,
                color = eclipseColors.onWarningContainer
            )

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onConnectVirtual,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("connect_virtual_device_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "Connect Virtual Ronin Eclipse",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun DetectedHeaderRow(
    isScanning: Boolean,
    onStopScan: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "DETECTED EARBUDS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 1.sp
        )
        if (isScanning) {
            TextButton(
                onClick = onStopScan,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Stop", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun DetectedDeviceRow(
    device: NearbyDevice,
    borderWidth: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(borderWidth, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(14.dp)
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
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Bluetooth,
                        contentDescription = null,
                        tint = if (device.compatibility == Compatibility.VERIFIED_ECLIPSE) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = device.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (device.isSystemPaired) "Paired Audio Device"
                        else if (device.rssi != null) "Signal: ${device.rssi} dBm"
                        else "Available",
                        style = if (device.rssi != null) {
                            MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                        } else {
                            MaterialTheme.typography.bodySmall
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (device.compatibility == Compatibility.VERIFIED_ECLIPSE) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "Eclipse Match",
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

private fun requestScanPermissions(
    launcher: androidx.activity.result.ActivityResultLauncher<Array<String>>
) {
    val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )
    } else {
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.BLUETOOTH,
            Manifest.permission.BLUETOOTH_ADMIN
        )
    }
    launcher.launch(perms)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CodecAndLinkGuardCard(
    codecInfo: AudioCodecInfo,
    linkStability: LinkStabilityState,
    isConnected: Boolean,
    borderWidth: androidx.compose.ui.unit.Dp,
    onToggleGuard: (Boolean) -> Unit,
    onRefreshLink: () -> Unit,
    onReconnect: () -> Unit
) {
    EclipseMinimalCard(modifier = Modifier.testTag("scan_codec_link_card")) {
        EclipseSectionLabel(text = stringResource(R.string.codec_link_title).uppercase())
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.codec_link_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
            verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
        ) {
            EclipseCodecBadge(
                codecInfo = codecInfo,
                stabilityStatus = linkStability.status,
                modifier = Modifier.testTag("scan_codec_badge")
            )
            EclipseStatusPill(
                text = "Drops: ${linkStability.dropoutCount}",
                mono = true
            )
            EclipseStatusPill(
                text = "Recoveries: ${linkStability.recoveryCount}",
                mono = true
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = linkStability.summary,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.link_guard_toggle_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.link_guard_toggle_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Switch(
                checked = linkStability.guardEnabled,
                onCheckedChange = onToggleGuard,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("scan_link_guard_switch")
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val useStacked = !isConnected && maxWidth < 340.dp
            if (isConnected) {
                OutlinedButton(
                    onClick = onRefreshLink,
                    enabled = linkStability.status != LinkStabilityStatus.RECOVERING,
                    shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                    border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("scan_refresh_link_button")
                ) {
                    Text(
                        text = stringResource(R.string.link_refresh_cta),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (useStacked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                ) {
                    OutlinedButton(
                        onClick = onRefreshLink,
                        enabled = linkStability.status != LinkStabilityStatus.RECOVERING,
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("scan_refresh_link_button")
                    ) {
                        Text(
                            text = stringResource(R.string.link_refresh_cta),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onReconnect,
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("scan_reconnect_button")
                    ) {
                        Text(
                            text = stringResource(R.string.link_reconnect_cta),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                ) {
                    OutlinedButton(
                        onClick = onRefreshLink,
                        enabled = linkStability.status != LinkStabilityStatus.RECOVERING,
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("scan_refresh_link_button")
                    ) {
                        Text(
                            text = stringResource(R.string.link_refresh_cta),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onReconnect,
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("scan_reconnect_button")
                    ) {
                        Text(
                            text = stringResource(R.string.link_reconnect_cta),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

