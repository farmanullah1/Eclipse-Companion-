package com.example.viewmodel

import com.example.data.BreadcrumbTracker
import com.example.data.ErrorLogRepository
import com.example.domain.AppError
import com.example.domain.ErrorLogCause
import com.example.domain.ErrorLogCodec
import com.example.domain.ErrorLogEntry
import com.example.domain.ErrorLogSeverity
import com.example.domain.ErrorLogStatus
import com.example.domain.ErrorSeverity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Coordinates automatic non-fatal error capture, reproduction breadcrumbs,
 * status resolution, and privacy-sanitized exports.
 */
class ErrorLogCoordinator(
    scope: CoroutineScope,
    private val repository: ErrorLogRepository
) {
    val logs: StateFlow<List<ErrorLogEntry>> = repository.logs

    val unacknowledgedCrashCount: StateFlow<Int> = repository.unacknowledgedCrashCount

    val openErrorCount: StateFlow<Int> = repository.logs
        .map { list -> list.count { it.status == ErrorLogStatus.OPEN } }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), 0)

    private val dedupLock = Any()
    private var lastSignature: String = ""
    private var lastCaptureAtMs: Long = 0L

    fun recordBreadcrumb(step: String) {
        BreadcrumbTracker.record(step, repository.sensitiveAliasesSnapshot())
    }

    fun registerSensitiveAlias(alias: String?) {
        if (!alias.isNullOrBlank()) {
            repository.registerSensitiveAlias(alias)
        }
    }

    fun captureAppError(
        error: AppError,
        contextAttributes: Map<String, String>,
        isBluetoothEnabled: Boolean?
    ) {
        val mappedSeverity = when (error.severity) {
            ErrorSeverity.INFO -> ErrorLogSeverity.INFO
            ErrorSeverity.WARNING -> ErrorLogSeverity.WARNING
            ErrorSeverity.ERROR -> ErrorLogSeverity.ERROR
        }
        captureNonFatal(
            title = error.title,
            message = error.message,
            severity = mappedSeverity,
            scopeName = error.scope.name,
            contextSummary = error.recoveryLabel?.let { "Recovery CTA: $it" }.orEmpty(),
            contextAttributes = contextAttributes,
            isBluetoothEnabled = isBluetoothEnabled
        )
    }

    fun captureNonFatal(
        title: String,
        message: String,
        severity: ErrorLogSeverity = ErrorLogSeverity.ERROR,
        throwable: Throwable? = null,
        explicitCause: ErrorLogCause? = null,
        scopeName: String = "",
        contextSummary: String = "",
        contextAttributes: Map<String, String> = emptyMap(),
        isBluetoothEnabled: Boolean? = null
    ) {
        val now = System.currentTimeMillis()
        val signature = "${severity.name}|$title|$message|$scopeName"
        synchronized(dedupLock) {
            if (signature == lastSignature && now - lastCaptureAtMs < 2500L) {
                return
            }
            lastSignature = signature
            lastCaptureAtMs = now
        }

        repository.captureNonFatal(
            title = title,
            message = message,
            severity = severity,
            throwable = throwable,
            explicitCause = explicitCause,
            scopeName = scopeName,
            contextSummary = contextSummary,
            contextAttributes = contextAttributes,
            isBluetoothEnabled = isBluetoothEnabled
        )
    }

    fun markStatus(entryId: String, status: ErrorLogStatus) {
        repository.markStatus(entryId, status)
    }

    fun clearResolved() {
        repository.clearResolved()
    }

    fun clearAll() {
        repository.clearAll()
    }

    fun acknowledgeCrashes() {
        repository.acknowledgeCrashes()
    }

    fun exportAsJson(entries: List<ErrorLogEntry>): String {
        return ErrorLogCodec.exportAsJson(entries, repository.sensitiveAliasesSnapshot())
    }

    fun exportAsText(entries: List<ErrorLogEntry>): String {
        return ErrorLogCodec.exportAsTextReport(entries, repository.sensitiveAliasesSnapshot())
    }
}
