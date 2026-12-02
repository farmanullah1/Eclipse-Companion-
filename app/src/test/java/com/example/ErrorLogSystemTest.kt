package com.example

import com.example.data.BreadcrumbTracker
import com.example.data.DeviceEnvironmentSnapshot
import com.example.data.LocalFileErrorLogRepository
import com.example.domain.ErrorLogCause
import com.example.domain.ErrorLogClassifier
import com.example.domain.ErrorLogCodec
import com.example.domain.ErrorLogEntry
import com.example.domain.ErrorLogSanitizer
import com.example.domain.ErrorLogSeverity
import com.example.domain.ErrorLogStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.UnknownHostException

class ErrorLogSystemTest {

    @Before
    fun resetBreadcrumbs() {
        BreadcrumbTracker.clear()
    }

    @Test
    fun sanitizer_redactsMacEmailsTokensPathsAndAliases() {
        val raw = "Failed connecting AA:BB:CC:11:22:33 (Alice's Buds) for user test@example.com " +
            "with Bearer abc123SECRETtoken and key=supersecret99 at /data/user/0/com.example/files/out.json"
        val sanitized = ErrorLogSanitizer.sanitizeText(
            raw = raw,
            sensitiveAliases = listOf("Alice's Buds")
        )

        assertFalse(sanitized.contains("AA:BB:CC:11:22:33"))
        assertFalse(sanitized.contains("Alice's Buds"))
        assertFalse(sanitized.contains("test@example.com"))
        assertFalse(sanitized.contains("abc123SECRETtoken"))
        assertFalse(sanitized.contains("supersecret99"))
        assertFalse(sanitized.contains("/data/user/0/"))

        assertTrue(sanitized.contains("[REDACTED_MAC]"))
        assertTrue(sanitized.contains("[REDACTED_ALIAS]"))
        assertTrue(sanitized.contains("[REDACTED_EMAIL]"))
        assertTrue(sanitized.contains("Bearer [REDACTED_TOKEN]"))
        assertTrue(sanitized.contains("key=[REDACTED]"))
        assertTrue(sanitized.contains("/data/user/[REDACTED]/"))
    }

    @Test
    fun classifier_distinguishesAllFiveCauseCategories() {
        assertEquals(
            ErrorLogCause.NETWORK,
            ErrorLogClassifier.classify(
                title = "Socket Error",
                message = "DNS lookup failed",
                throwableClassName = UnknownHostException::class.java.name
            )
        )
        assertEquals(
            ErrorLogCause.THIRD_PARTY,
            ErrorLogClassifier.classify(
                title = "Focus Lost",
                message = "Another app or call claimed audio focus"
            )
        )
        assertEquals(
            ErrorLogCause.DEVICE,
            ErrorLogClassifier.classify(
                title = "Bluetooth Off",
                message = "Bluetooth is turned off",
                isBluetoothEnabled = false
            )
        )
        assertEquals(
            ErrorLogCause.APP,
            ErrorLogClassifier.classify(
                title = "JSON Import",
                message = "Malformed JSON syntax",
                throwableClassName = IllegalArgumentException::class.java.name
            )
        )
        assertEquals(
            ErrorLogCause.UNKNOWN,
            ErrorLogClassifier.classify(
                title = "Unexpected state",
                message = "Something unexpected happened"
            )
        )
    }

    @Test
    fun codec_enforces200EntryCapAndPreservesNewestAcrossRoundTrip() {
        val sampleEntries = (1..235).map { idx ->
            ErrorLogEntry(
                id = "err_$idx",
                timestampEpochMs = 1_700_000_000_000L + idx * 1000L,
                appVersion = "1.0 (1)",
                deviceModel = "Test Pixel",
                osVersion = "Android 15 (SDK 35)",
                severity = if (idx % 10 == 0) ErrorLogSeverity.CRASH else ErrorLogSeverity.ERROR,
                cause = ErrorLogCause.DEVICE,
                status = if (idx % 2 == 0) ErrorLogStatus.RESOLVED else ErrorLogStatus.OPEN,
                title = "Issue #$idx",
                message = "Message for AA:BB:CC:DD:EE:FF #$idx",
                stackTrace = "at com.example.Foo.bar(Foo.kt:$idx)",
                contextSummary = "Scope: TEST",
                contextAttributes = mapOf("screen" to "HOME", "deviceAddress" to "AA:BB:CC:DD:EE:FF"),
                reproductionSteps = listOf("Step A", "Step B"),
                isUncaughtCrash = idx % 10 == 0
            )
        }

        val encoded = ErrorLogCodec.encodeStore(sampleEntries)
        val decoded = ErrorLogCodec.decodeStore(encoded).getOrThrow()

        assertEquals(ErrorLogCodec.MAX_STORED_ENTRIES, decoded.size)
        // Newest entry (#235) must be first, oldest kept is #36
        assertEquals("err_235", decoded.first().id)
        assertEquals("err_36", decoded.last().id)

        val textReport = ErrorLogCodec.exportAsTextReport(decoded.take(2))
        assertFalse(textReport.contains("AA:BB:CC:DD:EE:FF"))
        assertTrue(textReport.contains("[REDACTED_MAC]"))
        assertTrue(textReport.contains("Steps to Reproduce:"))
    }

    @Test
    fun localFileRepository_capturesCrashesNonFatalsTogglesStatusAndClearsCleanly() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "eclipse_err_test_${System.nanoTime()}")
        tempDir.mkdirs()
        val storeFile = File(tempDir, "error_logs.json")
        val env = DeviceEnvironmentSnapshot(
            appVersion = "1.0 (1)",
            deviceModel = "Google Pixel 9",
            osVersion = "Android 15 (SDK 35)"
        )

        try {
            val repo = LocalFileErrorLogRepository(storeFile, environmentProvider = { env })
            repo.registerSensitiveAlias("MySecretBuds")
            BreadcrumbTracker.record("Opened Equalizer Studio")
            BreadcrumbTracker.record("Connected to MySecretBuds at 11:22:33:44:55:66")

            val nonFatal = repo.captureNonFatal(
                title = "GATT Write Rejected",
                message = "Timeout sending EQ to MySecretBuds (11:22:33:44:55:66)",
                severity = ErrorLogSeverity.ERROR,
                scopeName = "EQUALIZER",
                contextAttributes = mapOf("screen" to "EQUALIZER")
            )

            assertEquals(ErrorLogCause.DEVICE, nonFatal.cause)
            assertEquals(ErrorLogStatus.OPEN, nonFatal.status)
            assertFalse(nonFatal.message.contains("11:22:33:44:55:66"))
            assertFalse(nonFatal.message.contains("MySecretBuds"))
            assertEquals(2, nonFatal.reproductionSteps.size)

            val crash = repo.captureUncaughtCrash(
                threadName = "main",
                throwable = IllegalStateException("Crash test boom")
            )
            assertEquals(ErrorLogSeverity.CRASH, crash.severity)
            assertTrue(crash.isUncaughtCrash)
            assertEquals(1, repo.unacknowledgedCrashCount.value)

            // Mark non-fatal resolved and reload from disk to verify persistence
            repo.markStatus(nonFatal.id, ErrorLogStatus.RESOLVED)
            val reloaded = LocalFileErrorLogRepository(storeFile, environmentProvider = { env })
            assertEquals(2, reloaded.logs.value.size)
            assertEquals(
                ErrorLogStatus.RESOLVED,
                reloaded.logs.value.first { it.id == nonFatal.id }.status
            )

            // Clear resolved keeps open crash entry
            reloaded.clearResolved()
            assertEquals(1, reloaded.logs.value.size)
            assertEquals(crash.id, reloaded.logs.value.first().id)

            reloaded.acknowledgeCrashes()
            assertEquals(0, reloaded.unacknowledgedCrashCount.value)

            reloaded.clearAll()
            assertTrue(reloaded.logs.value.isEmpty())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
