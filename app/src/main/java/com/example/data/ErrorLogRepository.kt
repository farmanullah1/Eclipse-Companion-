package com.example.data

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.domain.ErrorLogCause
import com.example.domain.ErrorLogClassifier
import com.example.domain.ErrorLogCodec
import com.example.domain.ErrorLogEntry
import com.example.domain.ErrorLogSanitizer
import com.example.domain.ErrorLogSeverity
import com.example.domain.ErrorLogStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.concurrent.atomic.AtomicInteger

data class DeviceEnvironmentSnapshot(
    val appVersion: String,
    val deviceModel: String,
    val osVersion: String
) {
    companion object {
        fun fromAndroid(): DeviceEnvironmentSnapshot {
            val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
            val model = Build.MODEL?.trim().orEmpty()
            val fullModel = when {
                manufacturer.isEmpty() && model.isEmpty() -> "Android Device"
                model.startsWith(manufacturer, ignoreCase = true) -> model
                manufacturer.isEmpty() -> model
                else -> "$manufacturer $model"
            }
            return DeviceEnvironmentSnapshot(
                appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                deviceModel = fullModel,
                osVersion = "Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
            )
        }
    }
}

interface ErrorLogRepository {
    val logs: StateFlow<List<ErrorLogEntry>>
    val unacknowledgedCrashCount: StateFlow<Int>

    fun captureNonFatal(
        title: String,
        message: String,
        severity: ErrorLogSeverity = ErrorLogSeverity.ERROR,
        throwable: Throwable? = null,
        explicitCause: ErrorLogCause? = null,
        scopeName: String = "",
        contextSummary: String = "",
        contextAttributes: Map<String, String> = emptyMap(),
        isBluetoothEnabled: Boolean? = null,
        reproductionStepsOverride: List<String>? = null
    ): ErrorLogEntry

    fun captureUncaughtCrash(
        threadName: String,
        throwable: Throwable,
        contextAttributes: Map<String, String> = emptyMap(),
        isBluetoothEnabled: Boolean? = null
    ): ErrorLogEntry

    fun markStatus(entryId: String, status: ErrorLogStatus)
    fun clearResolved()
    fun clearAll()
    fun acknowledgeCrashes()
    fun registerSensitiveAlias(alias: String)
    fun sensitiveAliasesSnapshot(): List<String>
}

class LocalFileErrorLogRepository(
    private val storageFile: File,
    private val environmentProvider: () -> DeviceEnvironmentSnapshot = { DeviceEnvironmentSnapshot.fromAndroid() }
) : ErrorLogRepository {

    constructor(context: Context) : this(
        storageFile = File(context.filesDir, STORE_FILE_NAME),
        environmentProvider = { DeviceEnvironmentSnapshot.fromAndroid() }
    )

    private val lock = Any()
    private val seqCounter = AtomicInteger(0)
    private val sensitiveAliases = linkedSetOf<String>()

    private val _logs = MutableStateFlow<List<ErrorLogEntry>>(emptyList())
    override val logs: StateFlow<List<ErrorLogEntry>> = _logs.asStateFlow()

    private val _unacknowledgedCrashCount = MutableStateFlow(0)
    override val unacknowledgedCrashCount: StateFlow<Int> = _unacknowledgedCrashCount.asStateFlow()

    init {
        loadFromDisk()
    }

    override fun registerSensitiveAlias(alias: String) {
        val trimmed = alias.trim()
        if (trimmed.length >= 3) {
            synchronized(lock) {
                sensitiveAliases.add(trimmed)
            }
        }
    }

    override fun sensitiveAliasesSnapshot(): List<String> {
        return synchronized(lock) { sensitiveAliases.toList() }
    }

    override fun captureNonFatal(
        title: String,
        message: String,
        severity: ErrorLogSeverity,
        throwable: Throwable?,
        explicitCause: ErrorLogCause?,
        scopeName: String,
        contextSummary: String,
        contextAttributes: Map<String, String>,
        isBluetoothEnabled: Boolean?,
        reproductionStepsOverride: List<String>?
    ): ErrorLogEntry {
        val env = environmentProvider()
        val now = System.currentTimeMillis()
        val aliases = sensitiveAliasesSnapshot()
        val rawStack = if (throwable != null) {
            stackTraceToString(throwable)
        } else {
            captureLightweightCallerTrace()
        }
        val cleanTitle = title.ifBlank { "Runtime Issue" }
        val cleanMessage = message.ifBlank { throwable?.message ?: cleanTitle }
        val cause = explicitCause ?: ErrorLogClassifier.classify(
            title = cleanTitle,
            message = cleanMessage,
            stackTrace = rawStack,
            scopeName = scopeName,
            throwableClassName = throwable?.javaClass?.name,
            isBluetoothEnabled = isBluetoothEnabled
        )
        val steps = reproductionStepsOverride ?: BreadcrumbTracker.snapshot(aliases)
        val combinedContext = buildString {
            if (scopeName.isNotBlank()) append("Scope: $scopeName")
            if (contextSummary.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(contextSummary)
            }
        }
        val rawEntry = ErrorLogEntry(
            id = "err_${now}_${seqCounter.incrementAndGet()}",
            timestampEpochMs = now,
            appVersion = env.appVersion,
            deviceModel = env.deviceModel,
            osVersion = env.osVersion,
            severity = severity,
            cause = cause,
            status = ErrorLogStatus.OPEN,
            title = cleanTitle,
            message = cleanMessage,
            stackTrace = rawStack,
            contextSummary = combinedContext,
            contextAttributes = contextAttributes,
            reproductionSteps = steps,
            isUncaughtCrash = false
        )
        val sanitizedEntry = ErrorLogSanitizer.sanitizeEntry(rawEntry, aliases)
        appendAndPersist(sanitizedEntry)
        return sanitizedEntry
    }

    override fun captureUncaughtCrash(
        threadName: String,
        throwable: Throwable,
        contextAttributes: Map<String, String>,
        isBluetoothEnabled: Boolean?
    ): ErrorLogEntry {
        val env = environmentProvider()
        val now = System.currentTimeMillis()
        val aliases = sensitiveAliasesSnapshot()
        val rawStack = stackTraceToString(throwable)
        val title = "Uncaught Crash (${throwable.javaClass.simpleName.ifBlank { "Exception" }})"
        val message = throwable.localizedMessage?.takeIf { it.isNotBlank() }
            ?: throwable.message?.takeIf { it.isNotBlank() }
            ?: "Unhandled ${throwable.javaClass.simpleName} on thread '$threadName'"
        val cause = ErrorLogClassifier.classify(
            title = title,
            message = message,
            stackTrace = rawStack,
            scopeName = "CRASH",
            throwableClassName = throwable.javaClass.name,
            isBluetoothEnabled = isBluetoothEnabled
        )
        val mergedAttrs = LinkedHashMap(contextAttributes).apply {
            put("thread", threadName)
            put("exception", throwable.javaClass.simpleName.ifBlank { "Throwable" })
        }
        val rawEntry = ErrorLogEntry(
            id = "crash_${now}_${seqCounter.incrementAndGet()}",
            timestampEpochMs = now,
            appVersion = env.appVersion,
            deviceModel = env.deviceModel,
            osVersion = env.osVersion,
            severity = ErrorLogSeverity.CRASH,
            cause = cause,
            status = ErrorLogStatus.OPEN,
            title = title,
            message = message,
            stackTrace = rawStack,
            contextSummary = "Uncaught fatal exception on thread '$threadName'",
            contextAttributes = mergedAttrs,
            reproductionSteps = BreadcrumbTracker.snapshot(aliases),
            isUncaughtCrash = true
        )
        val sanitizedEntry = ErrorLogSanitizer.sanitizeEntry(rawEntry, aliases)
        appendAndPersist(sanitizedEntry)
        return sanitizedEntry
    }

    override fun markStatus(entryId: String, status: ErrorLogStatus) {
        synchronized(lock) {
            val updated = _logs.value.map { entry ->
                if (entry.id == entryId) entry.copy(status = status) else entry
            }
            persistLocked(updated)
        }
    }

    override fun clearResolved() {
        synchronized(lock) {
            val remaining = _logs.value.filter { it.status != ErrorLogStatus.RESOLVED }
            persistLocked(remaining)
        }
    }

    override fun clearAll() {
        synchronized(lock) {
            persistLocked(emptyList())
        }
    }

    override fun acknowledgeCrashes() {
        _unacknowledgedCrashCount.value = 0
    }

    private fun loadFromDisk() {
        synchronized(lock) {
            runCatching {
                if (!storageFile.exists()) {
                    _logs.value = emptyList()
                    _unacknowledgedCrashCount.value = 0
                    return
                }
                val raw = storageFile.readText(Charsets.UTF_8)
                val decoded = ErrorLogCodec.decodeStore(raw).getOrElse { emptyList() }
                val sanitized = decoded.map { ErrorLogSanitizer.sanitizeEntry(it, sensitiveAliases) }
                _logs.value = sanitized
                _unacknowledgedCrashCount.value = sanitized.count {
                    it.isUncaughtCrash && it.status == ErrorLogStatus.OPEN
                }
            }.onFailure {
                _logs.value = emptyList()
                _unacknowledgedCrashCount.value = 0
            }
        }
    }

    private fun appendAndPersist(entry: ErrorLogEntry) {
        synchronized(lock) {
            val updated = ErrorLogCodec.pruneToRetentionLimit(listOf(entry) + _logs.value)
            persistLocked(updated)
        }
    }

    private fun persistLocked(entries: List<ErrorLogEntry>) {
        val pruned = ErrorLogCodec.pruneToRetentionLimit(entries)
        _logs.value = pruned
        _unacknowledgedCrashCount.value = pruned.count {
            it.isUncaughtCrash && it.status == ErrorLogStatus.OPEN
        }
        runCatching {
            storageFile.parentFile?.mkdirs()
            val tmpFile = File(storageFile.parentFile, "${storageFile.name}.tmp")
            tmpFile.writeText(ErrorLogCodec.encodeStore(pruned), Charsets.UTF_8)
            if (storageFile.exists() && !tmpFile.renameTo(storageFile)) {
                tmpFile.copyTo(storageFile, overwrite = true)
                tmpFile.delete()
            } else if (!storageFile.exists()) {
                tmpFile.renameTo(storageFile)
            }
        }
    }

    private fun stackTraceToString(throwable: Throwable): String {
        val sw = StringWriter()
        val pw = PrintWriter(sw)
        throwable.printStackTrace(pw)
        pw.flush()
        return sw.toString()
    }

    private fun captureLightweightCallerTrace(): String {
        val frames = Thread.currentThread().stackTrace
            .drop(3)
            .filter { el ->
                !el.className.contains("LocalFileErrorLogRepository") &&
                    !el.className.contains("ErrorLogCoordinator")
            }
            .take(12)
        if (frames.isEmpty()) return ""
        return frames.joinToString("\n") { el ->
            "at ${el.className}.${el.methodName}(${el.fileName ?: "Unknown"}:${el.lineNumber})"
        }
    }

    companion object {
        const val STORE_FILE_NAME = "eclipse_error_logs_v1.json"

        fun writeShareReportToCache(
            context: Context,
            content: String,
            fileName: String
        ): File {
            val dir = File(context.cacheDir, "shared_logs").apply {
                mkdirs()
                // Clean up older temporary share files so cache never grows unbounded
                listFiles()?.forEach { existing ->
                    if (System.currentTimeMillis() - existing.lastModified() > 24 * 60 * 60 * 1000L) {
                        existing.delete()
                    }
                }
            }
            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val target = File(dir, safeName)
            target.writeText(content, Charsets.UTF_8)
            return target
        }
    }
}
