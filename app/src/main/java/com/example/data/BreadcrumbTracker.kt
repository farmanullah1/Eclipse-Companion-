package com.example.data

import com.example.domain.ErrorLogSanitizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Thread-safe, in-memory ring buffer tracking the last 15 sanitized user/system steps.
 * Nothing is persisted to disk unless an error or crash occurs, preserving user privacy.
 */
object BreadcrumbTracker {
    private const val MAX_STEPS = 15
    private val lock = Any()
    private val steps = ArrayDeque<String>()
    private val timeFormat: ThreadLocal<SimpleDateFormat> = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm:ss", Locale.US)
    }

    fun record(action: String, sensitiveAliases: Collection<String> = emptyList()) {
        val cleaned = ErrorLogSanitizer.sanitizeText(action, sensitiveAliases, maxLength = 150).trim()
        if (cleaned.isEmpty()) return
        val timestamp = timeFormat.get()?.format(Date()).orEmpty()
        val entry = "$timestamp — $cleaned"
        synchronized(lock) {
            // Avoid flooding identical consecutive screen/scroll steps
            if (steps.lastOrNull()?.endsWith("— $cleaned") == true) return
            if (steps.size >= MAX_STEPS) {
                steps.removeFirst()
            }
            steps.addLast(entry)
        }
    }

    fun snapshot(sensitiveAliases: Collection<String> = emptyList()): List<String> {
        val rawCopy = synchronized(lock) { steps.toList() }
        return ErrorLogSanitizer.sanitizeSteps(rawCopy, sensitiveAliases)
    }

    fun clear() {
        synchronized(lock) {
            steps.clear()
        }
    }
}
