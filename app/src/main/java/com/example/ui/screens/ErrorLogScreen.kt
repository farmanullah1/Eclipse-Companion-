package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.LocalFileErrorLogRepository
import com.example.domain.ErrorLogCause
import com.example.domain.ErrorLogCodec
import com.example.domain.ErrorLogEntry
import com.example.domain.ErrorLogSeverity
import com.example.domain.ErrorLogStatus
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseSearchField
import com.example.ui.components.EclipseSectionLabel
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.EclipseStatusPill
import com.example.ui.components.EclipseTopBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalEclipseColors
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ErrorLogScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val logs by viewModel.errorLogs.collectAsState()
    val eclipseColors = LocalEclipseColors.current
    val haptic = LocalHapticFeedback.current
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedSeverity by rememberSaveable { mutableStateOf<ErrorLogSeverity?>(null) }
    var selectedCause by rememberSaveable { mutableStateOf<ErrorLogCause?>(null) }
    var selectedStatus by rememberSaveable { mutableStateOf<ErrorLogStatus?>(null) }
    var selectedEntryId by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.acknowledgeCrashLogs()
    }

    val filteredLogs by remember(logs, searchQuery, selectedSeverity, selectedCause, selectedStatus) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase(Locale.US)
            logs.filter { entry ->
                val matchesSeverity = selectedSeverity == null || entry.severity == selectedSeverity
                val matchesCause = selectedCause == null || entry.cause == selectedCause
                val matchesStatus = selectedStatus == null || entry.status == selectedStatus
                val matchesQuery = q.isEmpty() ||
                    entry.title.lowercase(Locale.US).contains(q) ||
                    entry.message.lowercase(Locale.US).contains(q) ||
                    entry.stackTrace.lowercase(Locale.US).contains(q) ||
                    entry.contextSummary.lowercase(Locale.US).contains(q) ||
                    entry.cause.label.lowercase(Locale.US).contains(q) ||
                    entry.reproductionSteps.any { it.lowercase(Locale.US).contains(q) }
                matchesSeverity && matchesCause && matchesStatus && matchesQuery
            }
        }
    }

    val openCount = remember(logs) { logs.count { it.status == ErrorLogStatus.OPEN } }
    val crashCount = remember(logs) { logs.count { it.severity == ErrorLogSeverity.CRASH } }
    val errorCount = remember(logs) { logs.count { it.severity == ErrorLogSeverity.ERROR } }
    val warningCount = remember(logs) { logs.count { it.severity == ErrorLogSeverity.WARNING } }
    val resolvedCount = remember(logs) { logs.count { it.status == ErrorLogStatus.RESOLVED } }

    val selectedEntry = remember(filteredLogs, selectedEntryId) {
        filteredLogs.firstOrNull { it.id == selectedEntryId } ?: filteredLogs.firstOrNull()
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val payload = viewModel.exportErrorLogsJson(filteredLogs)
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(payload.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open destination file")
                        true
                    }.getOrDefault(false)
                }
                if (ok) {
                    viewModel.showNotification("Exported ${filteredLogs.size} redacted logs (.json)")
                } else {
                    viewModel.showNotification("Unable to write error log file", isError = true)
                }
            }
        }
    }

    val exportTextLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val payload = viewModel.exportErrorLogsText(filteredLogs)
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(payload.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open destination file")
                        true
                    }.getOrDefault(false)
                }
                if (ok) {
                    viewModel.showNotification("Exported ${filteredLogs.size} redacted logs (.txt)")
                } else {
                    viewModel.showNotification("Unable to write text report", isError = true)
                }
            }
        }
    }

    val shareEntriesAction: (List<ErrorLogEntry>) -> Unit = { entriesToShare ->
        if (entriesToShare.isEmpty()) {
            viewModel.showNotification("No logs selected to share", isError = true)
        } else {
            scope.launch {
                val reportText = viewModel.exportErrorLogsText(entriesToShare)
                val shareUri = withContext(Dispatchers.IO) {
                    runCatching {
                        val file = LocalFileErrorLogRepository.writeShareReportToCache(
                            context = context,
                            content = reportText,
                            fileName = "eclipse-error-report-${System.currentTimeMillis()}.txt"
                        )
                        FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                    }.getOrNull()
                }
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Eclipse Companion Offline Error Report (${entriesToShare.size})")
                    putExtra(Intent.EXTRA_TEXT, reportText.take(4000))
                    if (shareUri != null) {
                        putExtra(Intent.EXTRA_STREAM, shareUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
                runCatching {
                    context.startActivity(Intent.createChooser(shareIntent, "Share Redacted Error Report"))
                }.onFailure {
                    clipboardManager.setText(AnnotatedString(reportText))
                    viewModel.showNotification("No share app found — copied redacted report to clipboard")
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("error_log_screen")
    ) {
        EclipseTopBar(
            title = stringResource(R.string.title_error_log),
            onBack = { viewModel.navigateBack() },
            trailingContent = {
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("error_log_top_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = stringResource(R.string.error_log_clear_cta),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.error_log_clear_cta),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = EclipseSpacing.ScreenHorizontal)
        ) {
            val isWide = maxWidth >= 600.dp

            val controlsAndSummaryHeader: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)) {
                    // Privacy Guarantee Banner
                    EclipseMinimalCard(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f),
                        borderColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.error_log_privacy_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            EclipseStatusPill(
                                text = "${logs.size}/${ErrorLogCodec.MAX_STORED_ENTRIES}",
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                mono = true
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.error_log_privacy_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Summary Metrics Strip
                    EclipseMinimalCard {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EclipseStatusPill(
                                text = "Open: $openCount",
                                accentColor = if (openCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
                                mono = true
                            )
                            EclipseStatusPill(
                                text = "Crashes: $crashCount",
                                accentColor = MaterialTheme.colorScheme.error,
                                mono = true
                            )
                            EclipseStatusPill(
                                text = "Errors: $errorCount",
                                accentColor = MaterialTheme.colorScheme.error,
                                mono = true
                            )
                            EclipseStatusPill(
                                text = "Warnings: $warningCount",
                                accentColor = eclipseColors.warningAccent,
                                mono = true
                            )
                            EclipseStatusPill(
                                text = "Resolved: $resolvedCount",
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                mono = true
                            )
                        }
                    }

                    // Search
                    EclipseSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = stringResource(R.string.error_log_search_hint),
                        testTag = "error_log_search_input"
                    )

                    // Filter Bars: Status, Severity, Likely Cause
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        EclipseFilterBar(scrollable = true) {
                            EclipseFilterChip(
                                label = "All Status",
                                selected = selectedStatus == null,
                                onClick = { selectedStatus = null },
                                showCheckWhenSelected = true,
                                testTag = "error_filter_status_all"
                            )
                            ErrorLogStatus.entries.forEach { st ->
                                EclipseFilterChip(
                                    label = st.label,
                                    selected = selectedStatus == st,
                                    onClick = { selectedStatus = if (selectedStatus == st) null else st },
                                    showCheckWhenSelected = true,
                                    testTag = "error_filter_status_${st.name.lowercase(Locale.US)}"
                                )
                            }
                        }

                        EclipseFilterBar(scrollable = true) {
                            EclipseFilterChip(
                                label = "All Severities",
                                selected = selectedSeverity == null,
                                onClick = { selectedSeverity = null },
                                showCheckWhenSelected = true,
                                testTag = "error_filter_sev_all"
                            )
                            ErrorLogSeverity.entries.forEach { sev ->
                                EclipseFilterChip(
                                    label = sev.label,
                                    selected = selectedSeverity == sev,
                                    onClick = { selectedSeverity = if (selectedSeverity == sev) null else sev },
                                    showCheckWhenSelected = true,
                                    testTag = "error_filter_sev_${sev.name.lowercase(Locale.US)}"
                                )
                            }
                        }

                        EclipseFilterBar(scrollable = true) {
                            EclipseFilterChip(
                                label = "All Causes",
                                selected = selectedCause == null,
                                onClick = { selectedCause = null },
                                showCheckWhenSelected = true,
                                testTag = "error_filter_cause_all"
                            )
                            ErrorLogCause.entries.forEach { cause ->
                                EclipseFilterChip(
                                    label = cause.label,
                                    selected = selectedCause == cause,
                                    onClick = { selectedCause = if (selectedCause == cause) null else cause },
                                    showCheckWhenSelected = true,
                                    testTag = "error_filter_cause_${cause.name.lowercase(Locale.US)}"
                                )
                            }
                        }
                    }

                    // Export / Share / Copy Row
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                exportJsonLauncher.launch("eclipse-error-logs.json")
                            },
                            enabled = filteredLogs.isNotEmpty(),
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("error_log_export_json_button")
                        ) {
                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export .json", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                exportTextLauncher.launch("eclipse-error-logs.txt")
                            },
                            enabled = filteredLogs.isNotEmpty(),
                            border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("error_log_export_txt_button")
                        ) {
                            Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export .txt", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                shareEntriesAction(filteredLogs)
                            },
                            enabled = filteredLogs.isNotEmpty(),
                            border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("error_log_share_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                val report = viewModel.exportErrorLogsText(filteredLogs)
                                clipboardManager.setText(AnnotatedString(report))
                                viewModel.showNotification("Copied ${filteredLogs.size} redacted logs to clipboard")
                            },
                            enabled = filteredLogs.isNotEmpty(),
                            border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("error_log_copy_all_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.SectionGap)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.5f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap),
                        contentPadding = PaddingValues(bottom = EclipseSpacing.BottomClearance)
                    ) {
                        item { controlsAndSummaryHeader() }
                        if (filteredLogs.isEmpty()) {
                            item {
                                ErrorLogEmptyStateCard(
                                    hasStoredLogs = logs.isNotEmpty(),
                                    onResetFilters = {
                                        searchQuery = ""
                                        selectedSeverity = null
                                        selectedCause = null
                                        selectedStatus = null
                                    }
                                )
                            }
                        } else {
                            items(filteredLogs, key = { it.id }) { entry ->
                                ErrorLogEntryCard(
                                    entry = entry,
                                    isSelected = selectedEntry?.id == entry.id,
                                    onClick = { selectedEntryId = entry.id },
                                    onToggleStatus = {
                                        val next = if (entry.status == ErrorLogStatus.OPEN) {
                                            ErrorLogStatus.RESOLVED
                                        } else {
                                            ErrorLogStatus.OPEN
                                        }
                                        viewModel.markErrorLogStatus(entry.id, next)
                                    }
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(0.5f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = EclipseSpacing.BottomClearance)
                    ) {
                        if (selectedEntry != null) {
                            ErrorLogInspectorCard(
                                entry = selectedEntry,
                                onToggleStatus = {
                                    val next = if (selectedEntry.status == ErrorLogStatus.OPEN) {
                                        ErrorLogStatus.RESOLVED
                                    } else {
                                        ErrorLogStatus.OPEN
                                    }
                                    viewModel.markErrorLogStatus(selectedEntry.id, next)
                                },
                                onCopyEntry = {
                                    val single = viewModel.exportErrorLogsText(listOf(selectedEntry))
                                    clipboardManager.setText(AnnotatedString(single))
                                    viewModel.showNotification("Entry copied to clipboard")
                                },
                                onShareEntry = { shareEntriesAction(listOf(selectedEntry)) }
                            )
                        } else {
                            EclipseMinimalCard {
                                Text(
                                    text = "Select an error log entry to inspect device details, steps to reproduce, and stack trace.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap),
                    contentPadding = PaddingValues(bottom = EclipseSpacing.BottomClearance)
                ) {
                    item { controlsAndSummaryHeader() }
                    if (filteredLogs.isEmpty()) {
                        item {
                            ErrorLogEmptyStateCard(
                                hasStoredLogs = logs.isNotEmpty(),
                                onResetFilters = {
                                    searchQuery = ""
                                    selectedSeverity = null
                                    selectedCause = null
                                    selectedStatus = null
                                }
                            )
                        }
                    } else {
                        items(filteredLogs, key = { it.id }) { entry ->
                            ErrorLogEntryCard(
                                entry = entry,
                                isSelected = false,
                                onClick = { selectedEntryId = entry.id },
                                onToggleStatus = {
                                    val next = if (entry.status == ErrorLogStatus.OPEN) {
                                        ErrorLogStatus.RESOLVED
                                    } else {
                                        ErrorLogStatus.OPEN
                                    }
                                    viewModel.markErrorLogStatus(entry.id, next)
                                }
                            )
                        }
                    }
                }

                val compactEntry = logs.firstOrNull { it.id == selectedEntryId }
                if (compactEntry != null) {
                    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                    ModalBottomSheet(
                        onDismissRequest = { selectedEntryId = null },
                        sheetState = sheetState,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = EclipseSpacing.ScreenHorizontal)
                                .padding(bottom = 28.dp)
                        ) {
                            ErrorLogInspectorCard(
                                entry = compactEntry,
                                onToggleStatus = {
                                    val next = if (compactEntry.status == ErrorLogStatus.OPEN) {
                                        ErrorLogStatus.RESOLVED
                                    } else {
                                        ErrorLogStatus.OPEN
                                    }
                                    viewModel.markErrorLogStatus(compactEntry.id, next)
                                },
                                onCopyEntry = {
                                    val single = viewModel.exportErrorLogsText(listOf(compactEntry))
                                    clipboardManager.setText(AnnotatedString(single))
                                    viewModel.showNotification("Entry copied to clipboard")
                                },
                                onShareEntry = { shareEntriesAction(listOf(compactEntry)) }
                            )
                        }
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
                    text = stringResource(R.string.error_log_clear_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(R.string.error_log_clear_dialog_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (resolvedCount > 0) {
                        OutlinedButton(
                            onClick = {
                                showClearDialog = false
                                viewModel.clearResolvedErrorLogs()
                            },
                            border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("error_log_confirm_clear_resolved")
                        ) {
                            Text("Clear Resolved ($resolvedCount)")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDialog = false
                        selectedEntryId = null
                        viewModel.clearAllErrorLogs()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("error_log_confirm_clear_all")
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ErrorLogEntryCard(
    entry: ErrorLogEntry,
    isSelected: Boolean,
    onClick: () -> Unit,
    onToggleStatus: () -> Unit
) {
    val eclipseColors = LocalEclipseColors.current
    val sevAccent = severityAccentColor(entry.severity)
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline

    EclipseMinimalCard(
        borderColor = borderColor,
        containerColor = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = Modifier
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("error_log_item_${entry.id}")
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
                Icon(
                    imageVector = severityIcon(entry.severity),
                    contentDescription = entry.severity.label,
                    tint = sevAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            EclipseStatusPill(
                text = entry.status.label,
                accentColor = if (entry.status == ErrorLogStatus.OPEN) sevAccent else MaterialTheme.colorScheme.tertiary,
                onClick = onToggleStatus,
                modifier = Modifier.testTag("error_status_pill_${entry.id}")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = entry.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EclipseStatusPill(
                text = entry.severity.label.uppercase(Locale.US),
                accentColor = sevAccent,
                mono = true
            )
            EclipseStatusPill(
                text = "Cause: ${entry.cause.label}",
                accentColor = MaterialTheme.colorScheme.primary
            )
            if (entry.reproductionSteps.isNotEmpty()) {
                EclipseStatusPill(
                    text = "${entry.reproductionSteps.size} Repro Steps",
                    accentColor = MaterialTheme.colorScheme.secondary
                )
            }
            Text(
                text = ErrorLogCodec.formatReadableTimestamp(entry.timestampEpochMs),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ErrorLogInspectorCard(
    entry: ErrorLogEntry,
    onToggleStatus: () -> Unit,
    onCopyEntry: () -> Unit,
    onShareEntry: () -> Unit
) {
    val eclipseColors = LocalEclipseColors.current
    val sevAccent = severityAccentColor(entry.severity)
    var stackExpanded by remember(entry.id) { mutableStateOf(entry.isUncaughtCrash) }

    EclipseMinimalCard(modifier = Modifier.testTag("error_log_inspector")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = severityIcon(entry.severity),
                    contentDescription = null,
                    tint = sevAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            EclipseStatusPill(
                text = entry.severity.label.uppercase(Locale.US),
                accentColor = sevAccent,
                mono = true
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = entry.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Status & Action Row
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onToggleStatus,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (entry.status == ErrorLogStatus.OPEN) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (entry.status == ErrorLogStatus.OPEN) {
                        MaterialTheme.colorScheme.onTertiary
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    }
                ),
                shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("error_log_toggle_status_button")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (entry.status == ErrorLogStatus.OPEN) "Mark Resolved" else "Reopen Issue",
                    style = MaterialTheme.typography.labelMedium
                )
            }

            OutlinedButton(
                onClick = onCopyEntry,
                border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("error_log_copy_entry_button")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy", style = MaterialTheme.typography.labelMedium)
            }

            OutlinedButton(
                onClick = onShareEntry,
                border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("error_log_share_entry_button")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        // Likely Cause Classification
        EclipseSectionLabel(text = "LIKELY CAUSE CLASSIFICATION")
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            EclipseStatusPill(
                text = entry.cause.label,
                accentColor = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Status: ${entry.status.label}",
                style = MaterialTheme.typography.labelMedium,
                color = if (entry.status == ErrorLogStatus.OPEN) sevAccent else MaterialTheme.colorScheme.tertiary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = entry.cause.explanation,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(14.dp))
        EclipseSectionLabel(text = "ENVIRONMENT & METADATA")
        Spacer(modifier = Modifier.height(6.dp))
        InspectorMetadataRow("Timestamp", ErrorLogCodec.formatReadableTimestamp(entry.timestampEpochMs), mono = true)
        InspectorMetadataRow("UTC ISO", ErrorLogCodec.formatIsoTimestamp(entry.timestampEpochMs), mono = true)
        InspectorMetadataRow("App Version", entry.appVersion, mono = true)
        InspectorMetadataRow("Device Model", entry.deviceModel)
        InspectorMetadataRow("OS Version", entry.osVersion, mono = true)
        if (entry.contextSummary.isNotBlank()) {
            InspectorMetadataRow("Context", entry.contextSummary)
        }
        entry.contextAttributes.forEach { (k, v) ->
            InspectorMetadataRow(k, v, mono = true)
        }

        Spacer(modifier = Modifier.height(14.dp))
        EclipseSectionLabel(text = "STEPS TO REPRODUCE")
        Spacer(modifier = Modifier.height(6.dp))
        if (entry.reproductionSteps.isEmpty()) {
            Text(
                text = "No user steps recorded prior to this event.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                entry.reproductionSteps.forEachIndexed { idx, step ->
                    Text(
                        text = "${idx + 1}. $step",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(role = Role.Button) { stackExpanded = !stackExpanded }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("error_log_stack_toggle"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Stack Trace (${if (entry.stackTrace.isBlank()) "None" else "${entry.stackTrace.lines().size} lines"})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Icon(
                imageVector = if (stackExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (stackExpanded) "Collapse stack trace" else "Expand stack trace",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(visible = stackExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .heightIn(min = 80.dp, max = 260.dp)
                    .clip(RoundedCornerShape(EclipseSpacing.ControlRadius))
                    .background(eclipseColors.codeSurface)
                    .horizontalScroll(rememberScrollState())
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Text(
                    text = entry.stackTrace.ifBlank { "No exception stack trace attached to this event." },
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = eclipseColors.onCodeSurface
                )
            }
        }
    }
}

@Composable
private fun ErrorLogEmptyStateCard(
    hasStoredLogs: Boolean,
    onResetFilters: () -> Unit
) {
    val eclipseColors = LocalEclipseColors.current
    EclipseMinimalCard(modifier = Modifier.testTag("error_log_empty_state")) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (hasStoredLogs) {
                    stringResource(R.string.error_log_empty_filtered_title)
                } else {
                    stringResource(R.string.error_log_empty_title)
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (hasStoredLogs) {
                    stringResource(R.string.error_log_empty_filtered_body)
                } else {
                    stringResource(R.string.error_log_empty_body)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (hasStoredLogs) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onResetFilters,
                    border = BorderStroke(eclipseColors.cardBorderWidth, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("error_log_reset_filters_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_reset_filters), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun InspectorMetadataRow(
    label: String,
    value: String,
    mono: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 12.dp)
        )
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
private fun severityAccentColor(severity: ErrorLogSeverity): Color {
    val eclipseColors = LocalEclipseColors.current
    return when (severity) {
        ErrorLogSeverity.CRASH -> MaterialTheme.colorScheme.error
        ErrorLogSeverity.ERROR -> MaterialTheme.colorScheme.error
        ErrorLogSeverity.WARNING -> eclipseColors.warningAccent
        ErrorLogSeverity.INFO -> MaterialTheme.colorScheme.primary
    }
}

private fun severityIcon(severity: ErrorLogSeverity) = when (severity) {
    ErrorLogSeverity.CRASH -> Icons.Default.BugReport
    ErrorLogSeverity.ERROR -> Icons.Default.ErrorOutline
    ErrorLogSeverity.WARNING -> Icons.Default.WarningAmber
    ErrorLogSeverity.INFO -> Icons.Default.Info
}
