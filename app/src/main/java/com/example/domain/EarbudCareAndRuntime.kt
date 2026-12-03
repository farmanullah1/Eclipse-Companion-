package com.example.domain

import kotlin.math.pow
import kotlin.math.roundToInt

enum class CareTask(
    val id: String,
    val title: String,
    val frequencyLabel: String,
    val description: String
) {
    CLEAN_PINS(
        id = "care_pins",
        title = "Wipe gold charging pins",
        frequencyLabel = "Weekly",
        description = "Use a dry cotton swab or microfiber cloth on stem & dock contacts."
    ),
    INSPECT_TIPS(
        id = "care_tips",
        title = "Rinse & inspect silicone ear tips",
        frequencyLabel = "Bi-weekly",
        description = "Check for tears or loose stems to keep -30 dB ANC seal strong."
    ),
    CLEAR_MESH(
        id = "care_mesh",
        title = "Clean acoustic nozzle mesh",
        frequencyLabel = "Weekly",
        description = "Run Acoustic Maintenance tones with grilles facing down onto a tissue."
    ),
    CHARGE_CASE(
        id = "care_case",
        title = "Top up USB-C charging case",
        frequencyLabel = "As needed",
        description = "Keep case above 20% for reliable standby and balanced cell wear."
    )
}

enum class ChannelCheckMode(
    val label: String,
    val subtitle: String
) {
    LEFT_ONLY("Left Bud", "440 Hz chime routed 100% to Left channel"),
    RIGHT_ONLY("Right Bud", "523 Hz chime routed 100% to Right channel"),
    STEREO_CENTER("Stereo Center", "Balanced dual-channel harmonic tone"),
    PHASE_CHECK("Out-of-Phase", "Inverted R phase — should sound hollow/wide")
}

object BatteryRuntimeEstimator {
    private const val BASE_BUD_HOURS_OFF = 6.5f
    private const val BASE_BUD_HOURS_ANC = 5.0f
    private const val SPATIAL_OVERHEAD_MULTIPLIER = 0.90f
    private const val CASE_FULL_CYCLES = 3.8f

    fun estimateBudHoursRemaining(
        percent: Int,
        ancActive: Boolean,
        spatialActive: Boolean
    ): Float {
        val clampedPct = percent.coerceIn(0, 100) / 100f
        val baseHours = if (ancActive) BASE_BUD_HOURS_ANC else BASE_BUD_HOURS_OFF
        val spatialFactor = if (spatialActive) SPATIAL_OVERHEAD_MULTIPLIER else 1.0f
        return (baseHours * spatialFactor * clampedPct * 10f).roundToInt() / 10f
    }

    fun estimateTotalWithCaseHours(
        leftPercent: Int?,
        rightPercent: Int?,
        casePercent: Int?,
        ancActive: Boolean,
        spatialActive: Boolean
    ): Float? {
        val minBud = listOfNotNull(leftPercent, rightPercent).minOrNull() ?: return null
        val budHours = estimateBudHoursRemaining(minBud, ancActive, spatialActive)
        val fullBudHours = estimateBudHoursRemaining(100, ancActive, spatialActive)
        val caseFraction = (casePercent?.coerceIn(0, 100) ?: 0) / 100f
        val total = budHours + (caseFraction * CASE_FULL_CYCLES * fullBudHours)
        return (total * 10f).roundToInt() / 10f
    }

    fun formatDuration(hours: Float): String {
        val totalMins = (hours * 60f).roundToInt().coerceAtLeast(0)
        val h = totalMins / 60
        val m = totalMins % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }
}

enum class BatteryHealthStatus(val label: String, val summary: String) {
    OPTIMAL("Optimal", "Cells hold peak capacity with balanced wear."),
    GOOD("Good", "Healthy everyday performance with normal cycle wear."),
    AGING("Aging", "Consider enabling the 80% Charge Guard to slow wear.")
}

data class BatteryHealthInsights(
    val estimatedCycles: Int,
    val healthStatus: BatteryHealthStatus,
    val estimatedCapacityPercent: Int,
    val leftRightDeltaPercent: Int?,
    val isImbalanced: Boolean,
    val smartChargeGuardTriggered: Boolean
)

object BatteryHealthCalculator {
    fun compute(
        chargeCycles: Int,
        leftPercent: Int?,
        rightPercent: Int?,
        casePercent: Int?,
        smartChargeGuardEnabled: Boolean
    ): BatteryHealthInsights {
        val cycles = chargeCycles.coerceAtLeast(0)
        // Typical TWS Li-ion retention: ~100% down to ~80% around 400 cycles
        val capacityPct = (100 - (cycles / 20)).coerceIn(72, 100)
        val status = when {
            cycles < 120 && capacityPct >= 94 -> BatteryHealthStatus.OPTIMAL
            cycles < 300 && capacityPct >= 85 -> BatteryHealthStatus.GOOD
            else -> BatteryHealthStatus.AGING
        }
        val delta = if (leftPercent != null && rightPercent != null) {
            kotlin.math.abs(leftPercent - rightPercent)
        } else {
            null
        }
        val imbalanced = delta != null && delta >= 15
        val maxBud = listOfNotNull(leftPercent, rightPercent, casePercent).maxOrNull() ?: 0
        val guardTriggered = smartChargeGuardEnabled && maxBud >= 80
        return BatteryHealthInsights(
            estimatedCycles = cycles,
            healthStatus = status,
            estimatedCapacityPercent = capacityPct,
            leftRightDeltaPercent = delta,
            isImbalanced = imbalanced,
            smartChargeGuardTriggered = guardTriggered
        )
    }
}

data class ChargeCycleDeltaResult(
    val nextPendingChargePercent: Int,
    val cyclesGained: Int
)

object ChargeCycleTracker {
    fun accumulate(
        previousAveragePercent: Int?,
        currentAveragePercent: Int?,
        pendingChargePercent: Int
    ): ChargeCycleDeltaResult {
        val currentPending = pendingChargePercent.coerceIn(0, 99)
        if (previousAveragePercent == null || currentAveragePercent == null) {
            return ChargeCycleDeltaResult(currentPending, cyclesGained = 0)
        }
        val gain = (currentAveragePercent - previousAveragePercent).coerceAtLeast(0)
        // Ignore unrealistic single-jump telemetry spikes (>60%) caused by cold-start reads
        if (gain == 0 || gain > 60) {
            return ChargeCycleDeltaResult(currentPending, cyclesGained = 0)
        }
        val total = currentPending + gain
        return ChargeCycleDeltaResult(
            nextPendingChargePercent = total % 100,
            cyclesGained = total / 100
        )
    }
}

object SleepFadeCalculator {
    const val DEFAULT_FADE_WINDOW_SECONDS = 30

    fun computeFadeGain(
        elapsedMillis: Long,
        totalMillis: Long,
        fadeEnabled: Boolean,
        fadeWindowSeconds: Int = DEFAULT_FADE_WINDOW_SECONDS
    ): Float {
        if (!fadeEnabled || totalMillis <= 0L) return 1.0f
        val clampedElapsed = elapsedMillis.coerceIn(0L, totalMillis)
        val remainingMillis = totalMillis - clampedElapsed
        val fadeWindowMs = minOf(totalMillis / 2L, fadeWindowSeconds.coerceAtLeast(1) * 1000L)
        if (fadeWindowMs <= 0L || remainingMillis >= fadeWindowMs) return 1.0f
        return (remainingMillis.toFloat() / fadeWindowMs.toFloat()).coerceIn(0.0f, 1.0f)
    }

    fun isFadingOut(
        elapsedMillis: Long,
        totalMillis: Long,
        fadeEnabled: Boolean,
        fadeWindowSeconds: Int = DEFAULT_FADE_WINDOW_SECONDS
    ): Boolean {
        if (!fadeEnabled || totalMillis <= 0L) return false
        val remainingMillis = (totalMillis - elapsedMillis).coerceAtLeast(0L)
        val fadeWindowMs = minOf(totalMillis / 2L, fadeWindowSeconds.coerceAtLeast(1) * 1000L)
        return remainingMillis in 1L..fadeWindowMs
    }
}

enum class CallVoicePreset(
    val displayName: String,
    val subtitle: String,
    val bandsDb: List<Float>
) {
    CRISP_VOICE(
        displayName = "Crisp Voice",
        subtitle = "Elevates 1–4 kHz consonants for clear speech",
        bandsDb = listOf(-4f, -3f, -1.5f, 0f, 2f, 3.5f, 4f, 3f, 1f, 0f)
    ),
    WARM_STUDIO(
        displayName = "Warm Studio",
        subtitle = "Balanced chest warmth with gentle sibilance roll-off",
        bandsDb = listOf(-2f, -1f, 1.5f, 2.5f, 2f, 1.5f, 1f, -0.5f, -1.5f, -2f)
    ),
    WIND_CUT(
        displayName = "Wind Cut",
        subtitle = "Steep sub-bass cut to suppress outdoor breeze",
        bandsDb = listOf(-9f, -7f, -4f, -1f, 1.5f, 3f, 3.5f, 2f, 0.5f, -1f)
    ),
    NATURAL_CLEAR(
        displayName = "Natural",
        subtitle = "Neutral call curve with mild vocal presence",
        bandsDb = listOf(-1f, -0.5f, 0f, 0.5f, 1f, 1.5f, 1f, 0.5f, 0f, 0f)
    )
}

enum class SignalQualityBand(val label: String, val bars: Int) {
    EXCELLENT("Excellent", 4),
    GOOD("Good", 3),
    FAIR("Fair", 2),
    WEAK("Weak", 1),
    DEMO("Virtual Link", 4),
    UNAVAILABLE("No RSSI", 0)
}

data class SignalQualityState(
    val band: SignalQualityBand,
    val rssiDbm: Int?,
    val summary: String
)

object SignalQualityCalculator {
    fun evaluate(
        rssiDbm: Int?,
        isConnected: Boolean,
        isVirtualDemo: Boolean
    ): SignalQualityState {
        if (!isConnected) {
            return SignalQualityState(
                band = SignalQualityBand.UNAVAILABLE,
                rssiDbm = null,
                summary = "Connect earbuds to measure signal strength"
            )
        }
        if (isVirtualDemo) {
            return SignalQualityState(
                band = SignalQualityBand.DEMO,
                rssiDbm = null,
                summary = "Simulated test session (no physical radio)"
            )
        }
        if (rssiDbm == null) {
            return SignalQualityState(
                band = SignalQualityBand.UNAVAILABLE,
                rssiDbm = null,
                summary = "Connected audio (BLE RSSI not exposed)"
            )
        }
        val band = when {
            rssiDbm >= -58 -> SignalQualityBand.EXCELLENT
            rssiDbm >= -70 -> SignalQualityBand.GOOD
            rssiDbm >= -82 -> SignalQualityBand.FAIR
            else -> SignalQualityBand.WEAK
        }
        val hint = when (band) {
            SignalQualityBand.EXCELLENT -> "$rssiDbm dBm • Strong low-dropout link"
            SignalQualityBand.GOOD -> "$rssiDbm dBm • Stable everyday connection"
            SignalQualityBand.FAIR -> "$rssiDbm dBm • Moderate distance or interference"
            SignalQualityBand.WEAK -> "$rssiDbm dBm • Keep phone closer to prevent cutouts"
            SignalQualityBand.DEMO, SignalQualityBand.UNAVAILABLE -> ""
        }
        return SignalQualityState(band = band, rssiDbm = rssiDbm, summary = hint)
    }
}

enum class SweepChannel(val label: String) {
    BOTH("Both Buds"),
    LEFT("Left Only"),
    RIGHT("Right Only")
}

object FrequencySweepCalculator {
    const val MIN_HZ = 20
    const val MAX_HZ = 16000

    fun frequencyAtProgress(progress: Float): Int {
        val clamped = progress.coerceIn(0f, 1f).toDouble()
        val ratio = MAX_HZ.toDouble() / MIN_HZ.toDouble()
        val hz = MIN_HZ.toDouble() * ratio.pow(clamped)
        return hz.roundToInt().coerceIn(MIN_HZ, MAX_HZ)
    }
}

enum class VolumeExposureZone(val label: String) {
    QUIET("Quiet"),
    SAFE("Safe"),
    LOUD("High Output")
}

data class VolumeHealthSnapshot(
    val volumePercent: Int,
    val estimatedDba: Int,
    val zone: VolumeExposureZone,
    val dailyDosePercent: Int,
    val safeLimitEnabled: Boolean,
    val guidance: String
)

object VolumeHealthCalculator {
    fun compute(
        volumePercent: Int,
        dailyDosePercent: Int,
        safeLimitEnabled: Boolean
    ): VolumeHealthSnapshot {
        val vol = volumePercent.coerceIn(0, 100)
        val dose = dailyDosePercent.coerceIn(0, 200)
        val estimatedDba = (42 + (vol * 0.52f).roundToInt()).coerceIn(42, 95)
        val zone = when {
            estimatedDba >= 85 -> VolumeExposureZone.LOUD
            estimatedDba >= 70 -> VolumeExposureZone.SAFE
            else -> VolumeExposureZone.QUIET
        }
        val guidance = when {
            zone == VolumeExposureZone.LOUD && safeLimitEnabled ->
                "Above 85 dBA reference — consider lowering media volume a notch."
            zone == VolumeExposureZone.LOUD ->
                "High output can speed up ear fatigue during long sessions."
            zone == VolumeExposureZone.SAFE ->
                "Balanced daily volume within WHO 85 dBA comfort guidance."
            else ->
                "Low listening level preserves ear comfort for extended wear."
        }
        return VolumeHealthSnapshot(
            volumePercent = vol,
            estimatedDba = estimatedDba,
            zone = zone,
            dailyDosePercent = dose,
            safeLimitEnabled = safeLimitEnabled,
            guidance = guidance
        )
    }
}


