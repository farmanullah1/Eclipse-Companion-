package com.example.domain

import com.example.ui.theme.EarbudFinish
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Saved acoustic configuration remembered per paired earbud device (keyed by normalized MAC / virtual ID).
 */
data class DeviceAcousticProfile(
    val normalizedAddress: String,
    val deviceName: String,
    val listeningMode: ListeningMode = ListeningMode.ANC,
    val ancStrengthPercent: Int = 85,
    val windNoiseReduction: Boolean = false,
    val eqProfileId: String = "mood_default",
    val earbudFinish: EarbudFinish = EarbudFinish.AUTO,
    val bassBoostEnabled: Boolean = false,
    val bassBoostLevel: Int = 50,
    val virtualizerEnabled: Boolean = false,
    val virtualizerLevel: Int = 50,
    val spatialAudioEnabled: Boolean = false,
    val spatialRoomSize: Int = 50,
    val spatialWidth: Int = 65,
    val spatialWarmth: Int = 40,
    val updatedAtEpochMs: Long = System.currentTimeMillis()
) {
    companion object {
        fun normalizeAddress(rawAddress: String?): String? {
            val cleaned = rawAddress?.trim()?.uppercase(Locale.US)
            return if (cleaned.isNullOrEmpty()) null else cleaned
        }
    }
}

/**
 * Persisted calendar-day safe-listening accumulator aligned with WHO 85 dBA / 8-hour reference.
 */
data class DailyDoseLedger(
    val epochDay: Long = 0L,
    val accumulatedDosePercent: Float = 0f,
    val listeningSeconds: Int = 0,
    val peakEstimatedDba: Int = 42,
    val lastUpdatedEpochMs: Long = 0L
) {
    val listeningMinutes: Int
        get() = (listeningSeconds / 60).coerceAtLeast(0)

    val roundedDosePercent: Int
        get() = accumulatedDosePercent.roundToInt().coerceIn(0, 200)
}

object DailyDoseAccumulator {
    const val MIN_EXPOSURE_DBA = 68
    const val REFERENCE_DBA = 85
    const val MAX_DOSE_PERCENT = 200f

    fun currentEpochDay(epochMs: Long = System.currentTimeMillis()): Long {
        val dayMs = 86_400_000L
        return (epochMs / dayMs).coerceAtLeast(0L)
    }

    /**
     * WHO/NIOSH 3 dB exchange rule:
     * 85 dBA -> 100% dose over 8 hours (12.5% per hour).
     * Each +3 dB doubles dose rate; each -3 dB halves it.
     * Below 68 dBA ear fatigue risk is negligible (0%).
     */
    fun computeDoseIncrementPercent(estimatedDba: Int, elapsedMillis: Long): Float {
        if (elapsedMillis <= 0L || estimatedDba < MIN_EXPOSURE_DBA) return 0f
        val clampedElapsedMs = elapsedMillis.coerceAtMost(60_000L)
        val ratePerHour = (100.0 / 8.0) * 2.0.pow((estimatedDba - REFERENCE_DBA) / 3.0)
        val hours = clampedElapsedMs.toDouble() / 3_600_000.0
        return (ratePerHour * hours).toFloat().coerceAtLeast(0f)
    }

    fun accumulate(
        current: DailyDoseLedger,
        currentEpochDay: Long,
        estimatedDba: Int,
        elapsedMillis: Long,
        isActivelyStreaming: Boolean,
        nowEpochMs: Long
    ): DailyDoseLedger {
        val base = if (current.epochDay != currentEpochDay) {
            DailyDoseLedger(
                epochDay = currentEpochDay,
                accumulatedDosePercent = 0f,
                listeningSeconds = 0,
                peakEstimatedDba = estimatedDba.coerceIn(42, 95),
                lastUpdatedEpochMs = nowEpochMs
            )
        } else {
            current
        }

        if (!isActivelyStreaming || elapsedMillis <= 0L) {
            return base.copy(lastUpdatedEpochMs = nowEpochMs)
        }

        val deltaSeconds = (elapsedMillis / 1000L).toInt().coerceIn(0, 60)
        val increment = computeDoseIncrementPercent(estimatedDba, elapsedMillis)
        val newDose = (base.accumulatedDosePercent + increment).coerceIn(0f, MAX_DOSE_PERCENT)
        return base.copy(
            accumulatedDosePercent = newDose,
            listeningSeconds = (base.listeningSeconds + deltaSeconds).coerceAtLeast(0),
            peakEstimatedDba = maxOf(base.peakEstimatedDba, estimatedDba.coerceIn(42, 95)),
            lastUpdatedEpochMs = nowEpochMs
        )
    }

    /**
     * Estimates remaining safe listening hours at the current level before hitting 100% daily WHO dose.
     */
    fun estimateRemainingSafeHours(estimatedDba: Int, accumulatedDosePercent: Float): Float {
        val remainingDose = (100f - accumulatedDosePercent).coerceIn(0f, 100f)
        if (remainingDose <= 0f) return 0f
        if (estimatedDba < MIN_EXPOSURE_DBA) return 24f
        val ratePerHour = ((100.0 / 8.0) * 2.0.pow((estimatedDba - REFERENCE_DBA) / 3.0)).toFloat()
        if (ratePerHour <= 0.01f) return 24f
        return ((remainingDose / ratePerHour) * 10f).roundToInt() / 10f
    }
}

object NavigationDeepLinkContract {
    const val ACTION_QS_TILE_PREFERENCES = "android.service.quicksettings.action.QS_TILE_PREFERENCES"
    const val EXTRA_LAUNCH_DESTINATION = "com.example.extra.LAUNCH_DESTINATION"
    const val EXTRA_LAUNCH_SOURCE = "com.example.extra.LAUNCH_SOURCE"

    const val DEST_HOME = "HOME"
    const val DEST_SOUND_SETTINGS = "SOUND_SETTINGS"
    const val DEST_EQUALIZER = "EQUALIZER"
    const val DEST_FIT_TEST = "FIT_TEST"
    const val DEST_DIAGNOSTICS = "DIAGNOSTICS"
    const val DEST_CHANNEL_LATENCY = "CHANNEL_LATENCY"

    fun resolveDestinationName(destinationExtra: String?, action: String?): String? {
        if (action == ACTION_QS_TILE_PREFERENCES) {
            return DEST_SOUND_SETTINGS
        }
        val normalized = destinationExtra?.trim()?.uppercase(Locale.US) ?: return null
        return when (normalized) {
            DEST_SOUND_SETTINGS,
            DEST_EQUALIZER,
            DEST_FIT_TEST,
            DEST_DIAGNOSTICS,
            DEST_CHANNEL_LATENCY -> normalized
            else -> null
        }
    }
}
