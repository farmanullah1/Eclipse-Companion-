package com.example.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ErrorLogSeverity(val label: String) {
    CRASH("Crash"),
    ERROR("Error"),
    WARNING("Warning"),
    INFO("Info")
}

enum class ErrorLogCause(
    val label: String,
    val explanation: String
) {
    APP(
        label = "App",
        explanation = "Likely triggered by internal application state, parsing, or UI logic."
    ),
    DEVICE(
        label = "Device",
        explanation = "Likely caused by phone Bluetooth hardware, audio buffers, permissions, or earbud state."
    ),
    NETWORK(
        label = "Network",
        explanation = "Likely related to socket, timeout, or connectivity layer behavior."
    ),
    THIRD_PARTY(
        label = "Third-Party Service",
        explanation = "Likely triggered by Android system frameworks, OEM Bluetooth stack, or external audio/media focus."
    ),
    UNKNOWN(
        label = "Unknown",
        explanation = "Insufficient diagnostic signals to pinpoint a single subsystem."
    )
}

enum class ErrorLogStatus(val label: String) {
    OPEN("Open"),
    RESOLVED("Resolved")
}

data class ErrorLogEntry(
    val id: String,
    val timestampEpochMs: Long,
    val appVersion: String,
    val deviceModel: String,
    val osVersion: String,
    val severity: ErrorLogSeverity,
    val cause: ErrorLogCause,
    val status: ErrorLogStatus = ErrorLogStatus.OPEN,
    val title: String,
    val message: String,
    val stackTrace: String = "",
    val contextSummary: String = "",
    val contextAttributes: Map<String, String> = emptyMap(),
    val reproductionSteps: List<String> = emptyList(),
    val isUncaughtCrash: Boolean = false
)

object ErrorLogSanitizer {

    private val MAC_REGEX = Regex("""([0-9A-Fa-f]{2}[:\-]){5}[0-9A-Fa-f]{2}""")
    private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
    private val BEARER_REGEX = Regex("""(?i)\bBearer\s+[A-Za-z0-9\-._~+/]+=*""")
    private val SECRET_KV_REGEX = Regex("""(?i)\b(api_?key|key|token|secret|password|passwd|auth)\s*[:=]\s*[^\s,;\]}]+""")
    private val USER_DATA_PATH_REGEX = Regex("""/data/user/\d+/""")
    private val EMULATED_STORAGE_REGEX = Regex("""/storage/emulated/\d+/""")
    private val DESKTOP_USER_REGEX = Regex("""/(?:Users|home)/[^/\s]+/""")

    private val SAFE_DEVICE_NAMES = setOf(
        "ronin eclipse",
        "ronin eclipse (r-7065)",
        "virtual ronin eclipse",
        "bluetooth audio",
        "phone speaker",
        "earbuds"
    )

    fun sanitizeText(
        raw: String,
        sensitiveAliases: Collection<String> = emptyList(),
        maxLength: Int = 6000
    ): String {
        if (raw.isBlank()) return raw.trim()
        var out = raw
            .replace(MAC_REGEX, "[REDACTED_MAC]")
            .replace(EMAIL_REGEX, "[REDACTED_EMAIL]")
            .replace(BEARER_REGEX, "Bearer [REDACTED_TOKEN]")
            .replace(SECRET_KV_REGEX) { match ->
                val key = match.groupValues[1]
                "$key=[REDACTED]"
            }
            .replace(USER_DATA_PATH_REGEX, "/data/user/[REDACTED]/")
            .replace(EMULATED_STORAGE_REGEX, "/storage/emulated/[REDACTED]/")
            .replace(DESKTOP_USER_REGEX, "/user/[REDACTED]/")

        sensitiveAliases
            .asSequence()
            .map { it.trim() }
            .filter { it.length >= 3 && it.lowercase(Locale.US) !in SAFE_DEVICE_NAMES }
            .distinct()
            .forEach { alias ->
                out = out.replace(alias, "[REDACTED_ALIAS]", ignoreCase = true)
            }

        return if (out.length > maxLength) {
            out.take(maxLength) + "\n...[truncated for size]"
        } else {
            out
        }
    }

    fun sanitizeAttributes(
        attrs: Map<String, String>,
        sensitiveAliases: Collection<String> = emptyList()
    ): Map<String, String> {
        if (attrs.isEmpty()) return emptyMap()
        val result = linkedMapOf<String, String>()
        attrs.forEach { (key, value) ->
            val cleanKey = key.trim().take(48)
            if (cleanKey.isNotEmpty()) {
                val lower = cleanKey.lowercase(Locale.US)
                val cleanValue = if (
                    lower.contains("mac") ||
                    lower.contains("address") ||
                    lower.contains("email") ||
                    lower.contains("token") ||
                    lower.contains("secret") ||
                    lower.contains("password") ||
                    lower.contains("raw_hex")
                ) {
                    if (lower.contains("address") || lower.contains("mac")) "[REDACTED_MAC]" else "[REDACTED]"
                } else {
                    sanitizeText(value, sensitiveAliases, maxLength = 200)
                }
                result[cleanKey] = cleanValue
            }
        }
        return result
    }

    fun sanitizeSteps(
        steps: List<String>,
        sensitiveAliases: Collection<String> = emptyList()
    ): List<String> {
        return steps.mapNotNull { step ->
            val cleaned = sanitizeText(step, sensitiveAliases, maxLength = 180).trim()
            cleaned.takeIf { it.isNotEmpty() }
        }
    }

    fun sanitizeEntry(
        entry: ErrorLogEntry,
        sensitiveAliases: Collection<String> = emptyList()
    ): ErrorLogEntry {
        return entry.copy(
            title = sanitizeText(entry.title, sensitiveAliases, maxLength = 140),
            message = sanitizeText(entry.message, sensitiveAliases, maxLength = 1000),
            stackTrace = sanitizeText(entry.stackTrace, sensitiveAliases, maxLength = 6000),
            contextSummary = sanitizeText(entry.contextSummary, sensitiveAliases, maxLength = 500),
            contextAttributes = sanitizeAttributes(entry.contextAttributes, sensitiveAliases),
            reproductionSteps = sanitizeSteps(entry.reproductionSteps, sensitiveAliases)
        )
    }
}

object ErrorLogClassifier {

    fun classify(
        title: String,
        message: String,
        stackTrace: String = "",
        scopeName: String = "",
        throwableClassName: String? = null,
        isBluetoothEnabled: Boolean? = null
    ): ErrorLogCause {
        val combined = listOf(title, message, stackTrace, scopeName, throwableClassName.orEmpty())
            .joinToString(" ")
            .lowercase(Locale.US)

        val classLower = throwableClassName.orEmpty().lowercase(Locale.US)

        // 1. Network layer signals (explicit exceptions or connectivity terms outside BLE GATT)
        if (classLower.contains("unknownhostexception") ||
            classLower.contains("sockettimeoutexception") ||
            classLower.contains("connectexception") ||
            classLower.contains("sslexception") ||
            combined.contains("unknownhostexception") ||
            combined.contains("network unreachable") ||
            combined.contains("no internet") ||
            combined.contains("http status") ||
            combined.contains("dns lookup") ||
            (combined.contains("socket") && !combined.contains("bluetooth"))
        ) {
            return ErrorLogCause.NETWORK
        }

        // 2. Third-party / system external service or competing app signals
        if (combined.contains("com.google.android.gms") ||
            combined.contains("com.android.billing") ||
            combined.contains("firebase") ||
            combined.contains("another app or call claimed audio focus") ||
            combined.contains("audio focus unavailable") ||
            combined.contains("vendor private signing key") ||
            combined.contains("remoteexception") ||
            combined.contains("deadobjectexception") ||
            combined.contains("binder")
        ) {
            return ErrorLogCause.THIRD_PARTY
        }

        // 3. Device / Hardware / OS Permission / Audio Hardware / BLE Link signals
        if (isBluetoothEnabled == false ||
            classLower.contains("securityexception") ||
            combined.contains("bluetooth is off") ||
            combined.contains("bluetooth is turned off") ||
            combined.contains("bluetooth is disabled") ||
            combined.contains("permission") ||
            combined.contains("ble scanner unavailable") ||
            combined.contains("gatt") ||
            combined.contains("earbuds not connected") ||
            combined.contains("case lid") ||
            combined.contains("audiorecord") ||
            combined.contains("audiotrack") ||
            combined.contains("audio buffer") ||
            combined.contains("audio hardware") ||
            combined.contains("microphone") ||
            combined.contains("outofmemoryerror") ||
            combined.contains("hardware command failed") ||
            combined.contains("anc tuning failed") ||
            combined.contains("link dropout") ||
            combined.contains("route change")
        ) {
            return ErrorLogCause.DEVICE
        }

        // 4. App internal logic, Compose/Navigation, Serialization, or com.example stack origins
        if (classLower.contains("nullpointerexception") ||
            classLower.contains("illegalstateexception") ||
            classLower.contains("illegalargumentexception") ||
            classLower.contains("indexoutofboundsexception") ||
            classLower.contains("jsonexception") ||
            classLower.contains("classcastexception") ||
            combined.contains("malformed json") ||
            combined.contains("invalid backup") ||
            combined.contains("invalid device selection") ||
            combined.contains("cannot be empty") ||
            combined.contains("compose") ||
            combined.contains("navcontroller") ||
            combined.contains("com.example.")
        ) {
            return ErrorLogCause.APP
        }

        return ErrorLogCause.UNKNOWN
    }
}

object ErrorLogCodec {
    const val SCHEMA_NAME = "eclipse_error_log_store"
    const val SCHEMA_VERSION = 1
    const val MAX_STORED_ENTRIES = 200

    fun pruneToRetentionLimit(entries: List<ErrorLogEntry>, maxEntries: Int = MAX_STORED_ENTRIES): List<ErrorLogEntry> {
        if (entries.size <= maxEntries) {
            return entries.sortedByDescending { it.timestampEpochMs }
        }
        return entries
            .sortedByDescending { it.timestampEpochMs }
            .take(maxEntries.coerceAtLeast(1))
    }

    fun encodeStore(entries: List<ErrorLogEntry>): String {
        val pruned = pruneToRetentionLimit(entries)
        return buildString {
            append("{\n")
            append("  \"schema\": ").append(jsonString(SCHEMA_NAME)).append(",\n")
            append("  \"version\": ").append(SCHEMA_VERSION).append(",\n")
            append("  \"retentionCap\": ").append(MAX_STORED_ENTRIES).append(",\n")
            append("  \"exportedAtEpochMs\": ").append(System.currentTimeMillis()).append(",\n")
            append("  \"entries\": ")
            appendEntriesArrayJson(pruned, indent = "  ")
            append("\n}")
        }
    }

    fun decodeStore(rawJson: String): Result<List<ErrorLogEntry>> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return Result.success(emptyList())
        return try {
            val root = OfflineJsonParser(trimmed).parseRoot() as? Map<*, *>
                ?: return Result.failure(IllegalArgumentException("Root JSON must be an object"))
            val rawEntries = root["entries"] as? List<*> ?: return Result.success(emptyList())
            val parsed = rawEntries.mapNotNull { item ->
                val map = item as? Map<*, *> ?: return@mapNotNull null
                mapToEntry(map)
            }
            Result.success(pruneToRetentionLimit(parsed))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportAsJson(
        entries: List<ErrorLogEntry>,
        sensitiveAliases: Collection<String> = emptyList()
    ): String {
        val sanitized = pruneToRetentionLimit(entries).map {
            ErrorLogSanitizer.sanitizeEntry(it, sensitiveAliases)
        }
        return buildString {
            append("{\n")
            append("  \"schema\": \"eclipse_error_log_export\",\n")
            append("  \"version\": ").append(SCHEMA_VERSION).append(",\n")
            append("  \"privacyNotice\": ").append(jsonString("All MAC addresses, personal device aliases, tokens, emails, and user paths have been automatically redacted offline.")).append(",\n")
            append("  \"exportedAtIso\": ").append(jsonString(formatIsoTimestamp(System.currentTimeMillis()))).append(",\n")
            append("  \"entryCount\": ").append(sanitized.size).append(",\n")
            append("  \"entries\": ")
            appendEntriesArrayJson(sanitized, indent = "  ")
            append("\n}")
        }
    }

    fun exportAsTextReport(
        entries: List<ErrorLogEntry>,
        sensitiveAliases: Collection<String> = emptyList()
    ): String {
        val sanitized = pruneToRetentionLimit(entries).map {
            ErrorLogSanitizer.sanitizeEntry(it, sensitiveAliases)
        }
        return buildString {
            appendLine("=== ECLIPSE COMPANION OFFLINE ERROR REPORT ===")
            appendLine("Exported: ${formatReadableTimestamp(System.currentTimeMillis())} (${formatIsoTimestamp(System.currentTimeMillis())})")
            appendLine("Privacy: Sensitive identifiers (MAC addresses, aliases, paths, tokens) are automatically redacted.")
            appendLine("Entries Included: ${sanitized.size} (Max retention: $MAX_STORED_ENTRIES)")
            appendLine()
            if (sanitized.isEmpty()) {
                appendLine("No matching error log entries.")
            } else {
                sanitized.forEachIndexed { index, entry ->
                    appendLine("------------------------------------------------------------")
                    appendLine("[#${index + 1}] ${entry.severity.label.uppercase(Locale.US)} | ${entry.status.label.uppercase(Locale.US)} | Cause: ${entry.cause.label}")
                    appendLine("ID: ${entry.id}")
                    appendLine("Timestamp: ${formatReadableTimestamp(entry.timestampEpochMs)} (${formatIsoTimestamp(entry.timestampEpochMs)})")
                    appendLine("App Version: ${entry.appVersion}")
                    appendLine("Device Model: ${entry.deviceModel}")
                    appendLine("OS Version: ${entry.osVersion}")
                    appendLine("Title: ${entry.title}")
                    appendLine("Message: ${entry.message}")
                    if (entry.contextSummary.isNotBlank()) {
                        appendLine("Context: ${entry.contextSummary}")
                    }
                    if (entry.contextAttributes.isNotEmpty()) {
                        appendLine("Attributes: ${entry.contextAttributes.entries.joinToString(", ") { "${it.key}=${it.value}" }}")
                    }
                    if (entry.reproductionSteps.isNotEmpty()) {
                        appendLine("Steps to Reproduce:")
                        entry.reproductionSteps.forEachIndexed { stepIdx, step ->
                            appendLine("  ${stepIdx + 1}. $step")
                        }
                    } else {
                        appendLine("Steps to Reproduce: Not available")
                    }
                    if (entry.stackTrace.isNotBlank()) {
                        appendLine("Stack Trace:")
                        appendLine(entry.stackTrace)
                    } else {
                        appendLine("Stack Trace: None (non-exception status/hardware event)")
                    }
                    appendLine()
                }
            }
        }
    }

    private val isoFormatter: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
    }

    private val readableFormatter: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
    }

    fun formatIsoTimestamp(epochMs: Long): String {
        return isoFormatter.get()?.format(Date(epochMs)).orEmpty()
    }

    fun formatReadableTimestamp(epochMs: Long): String {
        return readableFormatter.get()?.format(Date(epochMs)).orEmpty()
    }

    private fun StringBuilder.appendEntriesArrayJson(entries: List<ErrorLogEntry>, indent: String) {
        if (entries.isEmpty()) {
            append("[]")
            return
        }
        append("[\n")
        entries.forEachIndexed { idx, entry ->
            appendEntryJson(entry, "$indent  ")
            if (idx < entries.lastIndex) append(",")
            append("\n")
        }
        append("$indent]")
    }

    private fun StringBuilder.appendEntryJson(entry: ErrorLogEntry, indent: String) {
        val inner = "$indent  "
        append("$indent{\n")
        append("${inner}\"id\": ").append(jsonString(entry.id)).append(",\n")
        append("${inner}\"timestampEpochMs\": ").append(entry.timestampEpochMs).append(",\n")
        append("${inner}\"timestampIso\": ").append(jsonString(formatIsoTimestamp(entry.timestampEpochMs))).append(",\n")
        append("${inner}\"appVersion\": ").append(jsonString(entry.appVersion)).append(",\n")
        append("${inner}\"deviceModel\": ").append(jsonString(entry.deviceModel)).append(",\n")
        append("${inner}\"osVersion\": ").append(jsonString(entry.osVersion)).append(",\n")
        append("${inner}\"severity\": ").append(jsonString(entry.severity.name)).append(",\n")
        append("${inner}\"cause\": ").append(jsonString(entry.cause.name)).append(",\n")
        append("${inner}\"status\": ").append(jsonString(entry.status.name)).append(",\n")
        append("${inner}\"title\": ").append(jsonString(entry.title)).append(",\n")
        append("${inner}\"message\": ").append(jsonString(entry.message)).append(",\n")
        append("${inner}\"stackTrace\": ").append(jsonString(entry.stackTrace)).append(",\n")
        append("${inner}\"contextSummary\": ").append(jsonString(entry.contextSummary)).append(",\n")
        append("${inner}\"contextAttributes\": {")
        if (entry.contextAttributes.isNotEmpty()) {
            append("\n")
            val attrEntries = entry.contextAttributes.entries.toList()
            attrEntries.forEachIndexed { idx, (k, v) ->
                append("${inner}  ").append(jsonString(k)).append(": ").append(jsonString(v))
                if (idx < attrEntries.lastIndex) append(",")
                append("\n")
            }
            append(inner)
        }
        append("},\n")
        append("${inner}\"reproductionSteps\": [")
        if (entry.reproductionSteps.isNotEmpty()) {
            append("\n")
            entry.reproductionSteps.forEachIndexed { idx, step ->
                append("${inner}  ").append(jsonString(step))
                if (idx < entry.reproductionSteps.lastIndex) append(",")
                append("\n")
            }
            append(inner)
        }
        append("],\n")
        append("${inner}\"isUncaughtCrash\": ").append(entry.isUncaughtCrash).append("\n")
        append("$indent}")
    }

    private fun jsonString(value: String): String {
        val sb = StringBuilder(value.length + 8)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format(Locale.US, "\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun mapToEntry(map: Map<*, *>): ErrorLogEntry {
        val attrsRaw = map["contextAttributes"] as? Map<*, *>
        val attrs = linkedMapOf<String, String>()
        attrsRaw?.forEach { (k, v) ->
            val key = k?.toString()?.takeIf { it.isNotBlank() } ?: return@forEach
            attrs[key] = v?.toString().orEmpty()
        }
        val stepsRaw = map["reproductionSteps"] as? List<*>
        val steps = stepsRaw?.mapNotNull { it?.toString()?.takeIf { s -> s.isNotBlank() } }.orEmpty()

        val ts = when (val rawTs = map["timestampEpochMs"]) {
            is Number -> rawTs.toLong()
            is String -> rawTs.toLongOrNull() ?: System.currentTimeMillis()
            else -> System.currentTimeMillis()
        }

        return ErrorLogEntry(
            id = map["id"]?.toString()?.ifBlank { null } ?: "err_$ts",
            timestampEpochMs = ts,
            appVersion = map["appVersion"]?.toString() ?: "Unknown",
            deviceModel = map["deviceModel"]?.toString() ?: "Unknown",
            osVersion = map["osVersion"]?.toString() ?: "Unknown",
            severity = map["severity"]?.toString()?.let { raw ->
                ErrorLogSeverity.entries.firstOrNull { it.name == raw }
            } ?: ErrorLogSeverity.ERROR,
            cause = map["cause"]?.toString()?.let { raw ->
                ErrorLogCause.entries.firstOrNull { it.name == raw }
            } ?: ErrorLogCause.UNKNOWN,
            status = map["status"]?.toString()?.let { raw ->
                ErrorLogStatus.entries.firstOrNull { it.name == raw }
            } ?: ErrorLogStatus.OPEN,
            title = map["title"]?.toString() ?: "Error Event",
            message = map["message"]?.toString() ?: "",
            stackTrace = map["stackTrace"]?.toString() ?: "",
            contextSummary = map["contextSummary"]?.toString() ?: "",
            contextAttributes = attrs,
            reproductionSteps = steps,
            isUncaughtCrash = (map["isUncaughtCrash"] as? Boolean) ?: false
        )
    }
}
