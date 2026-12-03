package com.example.audio

import com.example.domain.EqBand
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

class AudioProcessor(sampleRate: Int = 16000) {

    // First-order high-pass filter state for 120Hz cutoff
    private var hpState = 0.0f
    private val hpAlpha: Float = run {
        val dt = 1.0f / sampleRate
        val rc = 1.0f / (2.0f * Math.PI.toFloat() * 120.0f)
        rc / (rc + dt)
    }
    private var prevInput = 0.0f

    // First-order ~2kHz presence differentiator state
    private var presenceLpState = 0.0f
    private val presenceAlpha: Float = run {
        val dt = 1.0f / sampleRate
        val rc = 1.0f / (2.0f * Math.PI.toFloat() * 1800.0f)
        dt / (rc + dt)
    }

    // Soft limiter threshold (normalized float: -1.0 to 1.0)
    private val limitThreshold = 0.75f

    @Volatile
    var lastNormalizedLevel: Float = 0.0f
        private set

    @Volatile
    var lastSignalDb: Float = -60.0f
        private set

    @Volatile
    var lastPeakLimited: Boolean = false
        private set

    fun processBuffer(
        input: ShortArray,
        output: ShortArray,
        length: Int,
        settings: HearingAssistSettings
    ) {
        processCore(
            input = input,
            length = length,
            settings = settings,
            emitSample = { index, sample ->
                output[index] = (sample * 32767.0f).toInt().toShort()
            }
        )
    }

    fun processStereoBuffer(
        input: ShortArray,
        outputStereo: ShortArray,
        length: Int,
        settings: HearingAssistSettings
    ) {
        val balance = settings.channelBalance.coerceIn(-1.0f, 1.0f)
        val leftTrim = if (balance > 0f) (1.0f - balance).coerceIn(0.15f, 1.0f) else 1.0f
        val rightTrim = if (balance < 0f) (1.0f + balance).coerceIn(0.15f, 1.0f) else 1.0f

        processCore(
            input = input,
            length = length,
            settings = settings,
            emitSample = { index, sample ->
                val outIdx = index * 2
                if (outIdx + 1 < outputStereo.size) {
                    val left = (sample * leftTrim).coerceIn(-0.98f, 0.98f)
                    val right = (sample * rightTrim).coerceIn(-0.98f, 0.98f)
                    outputStereo[outIdx] = (left * 32767.0f).toInt().toShort()
                    outputStereo[outIdx + 1] = (right * 32767.0f).toInt().toShort()
                }
            }
        )
    }

    private inline fun processCore(
        input: ShortArray,
        length: Int,
        settings: HearingAssistSettings,
        emitSample: (index: Int, sample: Float) -> Unit
    ) {
        val inGain = settings.inputGain.coerceIn(HearingAssistSettings.MIN_INPUT_GAIN, HearingAssistSettings.MAX_INPUT_GAIN)
        val outGain = settings.outputGain.coerceIn(HearingAssistSettings.MIN_OUTPUT_GAIN, HearingAssistSettings.MAX_OUTPUT_GAIN)
        val useRumble = settings.rumbleReduction != RumbleReduction.OFF
        val clarityBoost = when (settings.speechClarity) {
            SpeechClarity.OFF -> 1.0f
            SpeechClarity.MILD -> 1.35f
            SpeechClarity.MODERATE -> 1.75f
        }
        val clampedPresenceDb = settings.presenceBoostDb.coerceIn(-4.0f, 6.0f)
        val presenceScale = if (abs(clampedPresenceDb) > 0.1f) {
            10.0f.pow(clampedPresenceDb / 20.0f) - 1.0f
        } else {
            0.0f
        }

        var sumSquares = 0.0
        var peakLimitedThisBuffer = false

        for (i in 0 until length) {
            // Normalize 16-bit PCM to [-1.0, 1.0]
            var sample = (input[i] / 32768.0f) * inGain

            // Apply high-pass rumble filter if enabled
            if (useRumble) {
                val filtered = hpAlpha * (hpState + sample - prevInput)
                prevInput = sample
                hpState = filtered
                sample = filtered
            }

            // Optional 2-8 kHz speech presence tilt derived from EQ / Hearing Calibration curve
            if (presenceScale != 0.0f) {
                presenceLpState += presenceAlpha * (sample - presenceLpState)
                val highBand = sample - presenceLpState
                sample += highBand * presenceScale
            }

            // Apply speech clarity boost
            sample *= clarityBoost

            // Apply output attenuation
            sample *= outGain

            // Soft Limiter (Hyperbolic / ArcTan curve prevents hard digital clipping)
            if (settings.limiterEnabled && abs(sample) > limitThreshold) {
                peakLimitedThisBuffer = true
                val sign = if (sample > 0) 1.0f else -1.0f
                val excess = abs(sample) - limitThreshold
                val compressed = (2.0f / Math.PI.toFloat()) * atan(excess * 1.5f) * (1.0f - limitThreshold)
                sample = sign * (limitThreshold + compressed)
            }

            // Safety hard clamp
            sample = sample.coerceIn(-0.98f, 0.98f)
            sumSquares += (sample * sample).toDouble()

            emitSample(i, sample)
        }

        if (length > 0) {
            val rms = sqrt(sumSquares / length).toFloat().coerceIn(0f, 1f)
            val db = if (rms > 0.0005f) (20.0f * log10(rms)).coerceIn(-60f, 0f) else -60f
            lastSignalDb = db
            lastNormalizedLevel = ((db + 60f) / 60f).coerceIn(0f, 1f)
            lastPeakLimited = peakLimitedThisBuffer
        }
    }

    fun reset() {
        hpState = 0.0f
        prevInput = 0.0f
        presenceLpState = 0.0f
        lastNormalizedLevel = 0.0f
        lastSignalDb = -60.0f
        lastPeakLimited = false
    }

    companion object {
        fun computeEqPresenceBoostDb(bands: List<EqBand>): Float {
            val speechBands = bands.filter { it.centerHz in 2000..8000 }
            if (speechBands.isEmpty()) return 0.0f
            val avg = speechBands.map { it.gainDb }.average().toFloat()
            return avg.coerceIn(-4.0f, 6.0f)
        }
    }
}
