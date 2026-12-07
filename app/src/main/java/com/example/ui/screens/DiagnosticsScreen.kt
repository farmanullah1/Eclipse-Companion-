package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SurroundSound
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioRouteInfo
import com.example.bluetooth.ConnectionState
import com.example.bluetooth.DiscoveredGattCharacteristic
import com.example.bluetooth.DiscoveredGattService
import com.example.domain.AudioCodecInfo
import com.example.domain.BatteryState
import com.example.domain.ErrorLogSanitizer
import com.example.domain.LinkStabilityState
import com.example.domain.LinkStabilityStatus
import com.example.domain.ListeningMode
import com.example.domain.ProtocolCapabilities
import com.example.ui.components.EclipseCodecBadge
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseSectionLabel
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseStatusPill
import com.example.ui.components.EclipseStudioQuickSwitchBar
import com.example.ui.components.EclipseTopBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel
import java.util.Locale

private enum class LogFilter(val label: String) {
    ALL("All"),
    GATT("GATT"),
    ERRORS("Errors")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosticsScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val connectionState by viewModel.bluetoothRepository.connectionState.collectAsState()
    val capabilities by viewModel.bluetoothRepository.capabilities.collectAsState()
    val batteryState by viewModel.bluetoothRepository.batteryState.collectAsState()
    val logs by viewModel.bluetoothRepository.diagnosticsLogs.collectAsState()
    val discoveredServices by viewModel.bluetoothRepository.discoveredServices.collectAsState()
    val routeInfo by viewModel.audioRouteMonitor.routeState.collectAsState()
    val listeningMode by viewModel.bluetoothRepository.currentListeningMode.collectAsState()
    val audioCodecInfo by viewModel.audioCodecInfo.collectAsState()
    val linkStabilityState by viewModel.linkStabilityState.collectAsState()
    val errorLogs by viewModel.errorLogs.collectAsState()
    val openErrorCount = remember(errorLogs) {
        errorLogs.count { it.status == com.example.domain.ErrorLogStatus.OPEN }
    }
    val crashErrorCount = remember(errorLogs) {
        errorLogs.count { it.severity == com.example.domain.ErrorLogSeverity.CRASH }
    }
    val clipboardManager = LocalClipboardManager.current
    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current

    var selectedFilter by rememberSaveable { mutableStateOf(LogFilter.ALL) }

    val filteredLogs by remember(logs, selectedFilter) {
        derivedStateOf {
            when (selectedFilter) {
                LogFilter.ALL -> logs
                LogFilter.GATT -> logs.filter { line ->
                    line.contains("GATT", ignoreCase = true) ||
                        line.contains("service", ignoreCase = true) ||
                        line.contains("char", ignoreCase = true) ||
                        line.contains("0x", ignoreCase = true) ||
                        line.contains("uuid", ignoreCase = true)
                }
                LogFilter.ERRORS -> logs.filter { line ->
                    line.contains("error", ignoreCase = true) ||
                        line.contains("fail", ignoreCase = true) ||
                        line.contains("reject", ignoreCase = true) ||
                        line.contains("timeout", ignoreCase = true) ||
                        line.contains("warn", ignoreCase = true)
                }
            }
        }
    }

    val copyReportAction: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val aliases = listOfNotNull(connectionState.deviceName)
        val report = buildString {
            appendLine("=== RONIN ECLIPSE (R-7065) DIAGNOSTIC REPORT ===")
            appendLine("OS: Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${connectionState.deviceName ?: "Unknown"} (${connectionState.deviceId?.let { maskAddress(it) } ?: "None"})")
            appendLine("Phase: ${connectionState.phase}")
            appendLine("A2DP Media Audio: ${connectionState.isAudioConnected}")
            appendLine("Audio Codec: ${audioCodecInfo.formatSummary()}")
            appendLine("Link Stability: ${linkStabilityState.status.label} (Guard=${linkStabilityState.guardEnabled}, Drops=${linkStabilityState.dropoutCount}, Recoveries=${linkStabilityState.recoveryCount})")
            appendLine("Reported Battery: L=${batteryState.left.valueOrNull()}%, R=${batteryState.right.valueOrNull()}%")
            appendLine("Discovered Services: ${discoveredServices.size}")
            discoveredServices.forEach { s ->
                appendLine(" - Service: ${s.name} (${s.uuid})")
                s.characteristics.forEach { c ->
                    appendLine("   * Char: ${c.name} (${c.uuid}) [${c.propertiesText}] Val=${c.lastValueHex ?: "null"}")
                }
            }
            appendLine("--- Event Logs ---")
            logs.forEach { line ->
                appendLine(ErrorLogSanitizer.sanitizeText(line, sensitiveAliases = aliases))
            }
        }
        clipboardManager.setText(AnnotatedString(report))
        viewModel.showNotification("Diagnostic report copied to clipboard")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("diagnostics_screen")
    ) {
        EclipseTopBar(
            title = stringResource(R.string.title_diagnostics),
            onBack = { viewModel.navigateBack() }
        )

        EclipseStudioQuickSwitchBar(
            currentScreen = AppScreen.DIAGNOSTICS,
            onSelectStudioTab = { viewModel.navigateStudioTab(it) }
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
                            .weight(0.5f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
                    ) {
                        DeviceIdentityCard(
                            connectionState = connectionState,
                            batteryState = batteryState,
                            routeInfo = routeInfo,
                            listeningMode = listeningMode,
                            codecInfo = audioCodecInfo,
                            linkStability = linkStabilityState
                        )
                        CodecLinkGuardDiagnosticsCard(
                            codecInfo = audioCodecInfo,
                            linkStability = linkStabilityState,
                            borderWidth = eclipseColors.cardBorderWidth,
                            onToggleGuard = { viewModel.setLinkStabilityGuard(it) },
                            onRefreshLink = { viewModel.triggerLinkRefresh() },
                            onReconnect = { viewModel.reconnectLastDevice() }
                        )
                        CommandTesterCard(
                            onSelectMode = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectListeningMode(it)
                            },
                            onRefreshBattery = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.refreshBattery()
                            },
                            onQueryFirmware = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.queryFirmwareVersion()
                            },
                            borderWidth = eclipseColors.cardBorderWidth
                        )
                        DiscoveredGattCard(discoveredServices = discoveredServices)
                        Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.5f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
                    ) {
                        CapabilitiesClassificationCard(
                            connectionState = connectionState,
                            capabilities = capabilities
                        )
                        ErrorLogHubCard(
                            totalCount = errorLogs.size,
                            openCount = openErrorCount,
                            crashCount = crashErrorCount,
                            onOpenErrorLog = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.navigateTo(AppScreen.ERROR_LOG)
                            }
                        )
                        DiagnosticsLogSection(
                            selectedFilter = selectedFilter,
                            onSelectFilter = { selectedFilter = it },
                            filteredLogs = filteredLogs,
                            onCopyReport = copyReportAction,
                            onClearLogs = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.clearDiagnosticsLogs()
                            },
                            borderWidth = eclipseColors.cardBorderWidth,
                            consoleHeight = 300.dp
                        )
                        Spacer(modifier = Modifier.height(EclipseSpacing.BottomClearance))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap),
                    contentPadding = PaddingValues(bottom = EclipseSpacing.BottomClearance)
                ) {
                    item {
                        DeviceIdentityCard(
                            connectionState = connectionState,
                            batteryState = batteryState,
                            routeInfo = routeInfo,
                            listeningMode = listeningMode,
                            codecInfo = audioCodecInfo,
                            linkStability = linkStabilityState
                        )
                    }
                    item {
                        CodecLinkGuardDiagnosticsCard(
                            codecInfo = audioCodecInfo,
                            linkStability = linkStabilityState,
                            borderWidth = eclipseColors.cardBorderWidth,
                            onToggleGuard = { viewModel.setLinkStabilityGuard(it) },
                            onRefreshLink = { viewModel.triggerLinkRefresh() },
                            onReconnect = { viewModel.reconnectLastDevice() }
                        )
                    }
                    item {
                        CommandTesterCard(
                            onSelectMode = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.selectListeningMode(it)
                            },
                            onRefreshBattery = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.refreshBattery()
                            },
                            onQueryFirmware = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.queryFirmwareVersion()
                            },
                            borderWidth = eclipseColors.cardBorderWidth
                        )
                    }
                    item {
                        DiscoveredGattCard(discoveredServices = discoveredServices)
                    }
                    item {
                        CapabilitiesClassificationCard(
                            connectionState = connectionState,
                            capabilities = capabilities
                        )
                    }
                    item {
                        ErrorLogHubCard(
                            totalCount = errorLogs.size,
                            openCount = openErrorCount,
                            crashCount = crashErrorCount,
                            onOpenErrorLog = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.navigateTo(AppScreen.ERROR_LOG)
                            }
                        )
                    }
                    item {
                        DiagnosticsLogSection(
                            selectedFilter = selectedFilter,
                            onSelectFilter = { selectedFilter = it },
                            filteredLogs = filteredLogs,
                            onCopyReport = copyReportAction,
                            onClearLogs = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.clearDiagnosticsLogs()
                            },
                            borderWidth = eclipseColors.cardBorderWidth,
                            consoleHeight = 250.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceIdentityCard(
    connectionState: ConnectionState,
    batteryState: BatteryState,
    routeInfo: AudioRouteInfo,
    listeningMode: ListeningMode?,
    codecInfo: AudioCodecInfo,
    linkStability: LinkStabilityState
) {
    EclipseMinimalCard {
        EclipseSectionLabel(text = stringResource(R.string.diag_identity_title))
        Spacer(modifier = Modifier.height(6.dp))
        DiagnosticItem("Device Name", connectionState.deviceName ?: "Not Connected")
        DiagnosticItem("Device Address", connectionState.deviceId?.let { maskAddress(it) } ?: "None", mono = true)
        DiagnosticItem("Connection Phase", connectionState.phase.name, mono = true)
        DiagnosticItem("Active Media Audio", if (connectionState.isAudioConnected) "A2DP Active" else "Inactive")
        DiagnosticItem("Negotiated Codec", codecInfo.formatSummary(), mono = true)
        DiagnosticItem("Link Guard Status", "${linkStability.status.label} (${linkStability.dropoutCount} drops)", mono = true)
        DiagnosticItem("Audio Route", routeInfo.currentRouteName)
        DiagnosticItem("Reported ANC Mode", listeningMode?.displayName ?: "Standby")
        DiagnosticItem(
            "Battery Telemetry",
            "L: ${batteryState.left.valueOrNull()?.let { "$it%" } ?: "N/A"}, R: ${batteryState.right.valueOrNull()?.let { "$it%" } ?: "N/A"}",
            mono = true
        )
        DiagnosticItem("Case Telemetry", batteryState.case.valueOrNull()?.let { "$it%" } ?: "Unavailable (Lid closed)", mono = true)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CodecLinkGuardDiagnosticsCard(
    codecInfo: AudioCodecInfo,
    linkStability: LinkStabilityState,
    borderWidth: Dp,
    onToggleGuard: (Boolean) -> Unit,
    onRefreshLink: () -> Unit,
    onReconnect: () -> Unit
) {
    EclipseMinimalCard(modifier = Modifier.testTag("diag_codec_link_card")) {
        EclipseSectionLabel(text = stringResource(R.string.codec_link_title).uppercase(Locale.US))
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
            verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
        ) {
            EclipseCodecBadge(
                codecInfo = codecInfo,
                stabilityStatus = linkStability.status,
                modifier = Modifier.testTag("diag_codec_badge")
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
        Spacer(modifier = Modifier.height(10.dp))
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
                modifier = Modifier.testTag("diag_link_guard_switch")
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 290.dp) {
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
                            .testTag("diag_refresh_link_button")
                    ) {
                        Text(
                            text = stringResource(R.string.link_refresh_cta),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onReconnect,
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("diag_reconnect_button")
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
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
                    verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                ) {
                    OutlinedButton(
                        onClick = onRefreshLink,
                        enabled = linkStability.status != LinkStabilityStatus.RECOVERING,
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("diag_refresh_link_button")
                    ) {
                        Text(stringResource(R.string.link_refresh_cta), style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onReconnect,
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("diag_reconnect_button")
                    ) {
                        Text(stringResource(R.string.link_reconnect_cta), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CommandTesterCard(
    onSelectMode: (ListeningMode) -> Unit,
    onRefreshBattery: () -> Unit,
    onQueryFirmware: () -> Unit,
    borderWidth: Dp
) {
    EclipseMinimalCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.BugReport,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            EclipseSectionLabel(text = stringResource(R.string.diag_cmd_title))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.diag_cmd_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 310.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                ) {
                    Button(
                        onClick = { onSelectMode(ListeningMode.ANC) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ANC ON",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = { onSelectMode(ListeningMode.NORMAL) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ANC OFF",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = { onSelectMode(ListeningMode.TRANSPARENCY) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(Icons.Default.SurroundSound, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Ambient",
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
                    Button(
                        onClick = { onSelectMode(ListeningMode.ANC) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ANC ON", style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = { onSelectMode(ListeningMode.NORMAL) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ANC OFF", style = MaterialTheme.typography.labelMedium)
                    }

                    Button(
                        onClick = { onSelectMode(ListeningMode.TRANSPARENCY) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    ) {
                        Icon(Icons.Default.SurroundSound, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ambient", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(EclipseSpacing.ChipGap))

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 290.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                ) {
                    OutlinedButton(
                        onClick = onRefreshBattery,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Query Battery",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onQueryFirmware,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = "Query Firmware",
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
                        onClick = onRefreshBattery,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Query Battery", style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = onQueryFirmware,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                        border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline)
                    ) {
                        Text("Query Firmware", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveredGattCard(discoveredServices: List<DiscoveredGattService>) {
    val eclipseColors = LocalEclipseColors.current
    EclipseMinimalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            EclipseSectionLabel(
                text = "DISCOVERED GATT SERVICES (${discoveredServices.size})",
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (discoveredServices.isNotEmpty()) "Inspected live" else "Waiting",
                style = MaterialTheme.typography.labelSmall,
                color = if (discoveredServices.isNotEmpty()) MaterialTheme.colorScheme.tertiary else eclipseColors.warningAccent
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (discoveredServices.isEmpty()) {
            Text(
                text = "Connect to your Ronin Eclipse earbuds to inspect exposed GATT services, characteristic handles, and notifications.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                discoveredServices.forEach { service ->
                    GattServiceCard(service = service)
                }
            }
        }
    }
}

@Composable
private fun CapabilitiesClassificationCard(
    connectionState: ConnectionState,
    capabilities: ProtocolCapabilities
) {
    EclipseMinimalCard {
        EclipseSectionLabel(text = "PROTOCOL CAPABILITY CLASSIFICATION")
        Spacer(modifier = Modifier.height(6.dp))
        CapabilityRow("Bluetooth Audio (A2DP)", isSupported = connectionState.isAudioConnected, note = "Verified standard Android audio path")
        CapabilityRow("Battery Reporting (0x180F)", isSupported = capabilities.batteryLeft, note = "Standard Bluetooth SIG Battery service")
        CapabilityRow("Hardware ANC / Mode Switching", isSupported = capabilities.listeningModes.isNotEmpty(), note = if (capabilities.listeningModes.isNotEmpty()) "GATT write channel active" else "Firmware control channel pending")
        CapabilityRow("Hardware 10-Band EQ", isSupported = capabilities.hardwareEq, note = if (capabilities.hardwareEq) "Active" else "Saved locally on phone")
        CapabilityRow("Touch Gesture Customization", isSupported = capabilities.touchMapping, note = if (capabilities.touchMapping) "Active" else "Saved locally in DataStore")
        CapabilityRow("Hearing Assist (Phone Mic)", isSupported = true, note = "100% local phone DSP pipeline (No cloud)")
        CapabilityRow("Relaxation Generator", isSupported = true, note = "100% local audio synthesizer")
        CapabilityRow("Acoustic Cleaning Sweeps", isSupported = true, note = "100% local audio sweeps (15s)")
        CapabilityRow("OTA Firmware Updates", isSupported = false, note = "Locked: Requires vendor private signing key")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagnosticsLogSection(
    selectedFilter: LogFilter,
    onSelectFilter: (LogFilter) -> Unit,
    filteredLogs: List<String>,
    onCopyReport: () -> Unit,
    onClearLogs: () -> Unit,
    borderWidth: Dp,
    consoleHeight: Dp
) {
    val eclipseColors = LocalEclipseColors.current

    EclipseMinimalCard {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 380.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EclipseSectionLabel(
                        text = stringResource(R.string.diag_logs_title),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)) {
                        OutlinedButton(
                            onClick = onClearLogs,
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("diag_clear_logs_button")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.diag_clear_logs), style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = onCopyReport,
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Report", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EclipseSectionLabel(text = stringResource(R.string.diag_logs_title))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ChipGap)
                    ) {
                        OutlinedButton(
                            onClick = onClearLogs,
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                            border = BorderStroke(borderWidth, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("diag_clear_logs_button")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.diag_clear_logs), style = MaterialTheme.typography.labelMedium)
                        }
                        Button(
                            onClick = onCopyReport,
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(imageVector = Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Report", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(EclipseSpacing.ElementGap))

        EclipseFilterBar(scrollable = false) {
            LogFilter.entries.forEach { filter ->
                EclipseFilterChip(
                    label = filter.label,
                    selected = selectedFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    showCheckWhenSelected = true,
                    testTag = "diag_filter_${filter.name.lowercase(Locale.US)}"
                )
            }
        }

        Spacer(modifier = Modifier.height(EclipseSpacing.ElementGap))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(consoleHeight)
                .clip(RoundedCornerShape(EclipseSpacing.ControlRadius))
                .background(eclipseColors.codeSurface)
                .padding(12.dp),
            contentAlignment = if (filteredLogs.isEmpty()) Alignment.Center else Alignment.TopStart
        ) {
            if (filteredLogs.isEmpty()) {
                Text(
                    text = stringResource(R.string.diag_empty_logs),
                    style = MaterialTheme.typography.bodySmall,
                    color = eclipseColors.onCodeSurface.copy(alpha = 0.7f)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    filteredLogs.forEach { log ->
                        Text(
                            text = log,
                            color = eclipseColors.onCodeSurface,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GattServiceCard(service: DiscoveredGattService) {
    var isExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(role = Role.Button) { isExpanded = !isExpanded }
            .padding(10.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = service.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = service.uuid,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 8.dp)) {
                    service.characteristics.forEach { char ->
                        GattCharacteristicItem(char)
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun GattCharacteristicItem(char: DiscoveredGattCharacteristic) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(8.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = char.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "[${char.propertiesText}]",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = char.uuid,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (char.lastValueHex != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Hex: ${char.lastValueHex} ${if (!char.lastValueAscii.isNullOrBlank()) "(\"${char.lastValueAscii}\")" else ""}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
private fun DiagnosticItem(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = if (mono) {
                MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
            },
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CapabilityRow(name: String, isSupported: Boolean, note: String) {
    val eclipseColors = LocalEclipseColors.current
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isSupported) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (isSupported) MaterialTheme.colorScheme.tertiary else eclipseColors.warningAccent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isSupported) "Supported" else "Conditional / Local",
                    color = if (isSupported) MaterialTheme.colorScheme.tertiary else eclipseColors.warningAccent,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ErrorLogHubCard(
    totalCount: Int,
    openCount: Int,
    crashCount: Int,
    onOpenErrorLog: () -> Unit
) {
    EclipseMinimalCard(modifier = Modifier.testTag("diag_error_log_hub_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Default.BugReport,
                    contentDescription = null,
                    tint = if (openCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                EclipseSectionLabel(text = stringResource(R.string.error_log_hub_title).uppercase(Locale.US))
            }
            EclipseStatusPill(
                text = if (openCount > 0) "$openCount Open" else "Healthy",
                accentColor = if (openCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                mono = true
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.error_log_hub_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EclipseStatusPill(text = "Stored: $totalCount", mono = true)
            if (crashCount > 0) {
                EclipseStatusPill(
                    text = "Crashes: $crashCount",
                    accentColor = MaterialTheme.colorScheme.error,
                    mono = true
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onOpenErrorLog,
            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("diag_open_error_log_button")
        ) {
            Icon(Icons.Default.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.error_log_open_cta), style = MaterialTheme.typography.labelLarge)
        }
    }
}

private fun maskAddress(addr: String): String {
    val parts = addr.split(":")
    return if (parts.size == 6) {
        "XX:XX:XX:${parts[3]}:${parts[4]}:${parts[5]}"
    } else addr
}
