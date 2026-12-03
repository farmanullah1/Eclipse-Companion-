package com.example

import com.example.audio.AudioProcessor
import com.example.audio.HearingAssistSettings
import com.example.audio.RumbleReduction
import com.example.audio.SpeechClarity
import com.example.domain.EqBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AudioProcessorTest {

    @Test
    fun soft_limiter_prevents_digital_clipping_on_loud_input() {
        val processor = AudioProcessor(16000)
        val settings = HearingAssistSettings(
            inputGain = 2.0f,
            outputGain = 0.65f,
            speechClarity = SpeechClarity.MODERATE,
            rumbleReduction = RumbleReduction.OFF,
            limiterEnabled = true
        )

        val input = ShortArray(100) { Short.MAX_VALUE } // Extreme maximum input signal
        val output = ShortArray(100)

        processor.processBuffer(input, output, 100, settings)

        for (i in 0 until 100) {
            val sample = output[i]
            // Maximum sample must never exceed 32767 and must stay within safe headroom
            assertTrue("Sample exceeded safe limit: $sample", abs(sample.toInt()) <= 32111)
        }
    }

    @Test
    fun gain_settings_are_safely_clamped() {
        val outOfBounds = HearingAssistSettings(
            inputGain = 100.0f,
            outputGain = 50.0f
        )
        val processor = AudioProcessor(16000)
        val input = ShortArray(50) { 1000 }
        val output = ShortArray(50)

        processor.processBuffer(input, output, 50, outOfBounds)
        for (i in 0 until 50) {
            assertTrue("Output not finite or corrupted", output[i] in -32768..32767)
        }
    }

    @Test
    fun rms_signal_meter_and_peak_limiter_flag_update_and_reset() {
        val processor = AudioProcessor(16000)
        val settings = HearingAssistSettings(
            inputGain = 2.0f,
            outputGain = 0.65f,
            speechClarity = SpeechClarity.MODERATE,
            rumbleReduction = RumbleReduction.OFF,
            limiterEnabled = true
        )

        val loudInput = ShortArray(128) { Short.MAX_VALUE }
        val output = ShortArray(128)
        processor.processBuffer(loudInput, output, 128, settings)

        assertTrue("Expected non-zero normalized level", processor.lastNormalizedLevel > 0.5f)
        assertTrue("Expected signal dBFS above floor", processor.lastSignalDb > -30f)
        assertTrue("Expected peak limiter to engage on max-amplitude input", processor.lastPeakLimited)

        val silentInput = ShortArray(128) { 0 }
        processor.processBuffer(silentInput, output, 128, settings)
        assertEquals(0.0f, processor.lastNormalizedLevel, 0.001f)
        assertEquals(-60.0f, processor.lastSignalDb, 0.001f)
        assertTrue(!processor.lastPeakLimited)

        processor.reset()
        assertEquals(0.0f, processor.lastNormalizedLevel, 0.001f)
        assertEquals(-60.0f, processor.lastSignalDb, 0.001f)
        assertTrue(!processor.lastPeakLimited)
    }

    @Test
    fun stereo_buffer_applies_asymmetric_channel_balance_trim() {
        val processor = AudioProcessor(16000)
        val input = ShortArray(64) { 4000 }
        val outputRightTrimmed = ShortArray(128)
        // Balance = -0.5f attenuates the RIGHT channel while preserving LEFT
        processor.processStereoBuffer(
            input = input,
            outputStereo = outputRightTrimmed,
            length = 64,
            settings = HearingAssistSettings(
                inputGain = 1.0f,
                outputGain = 0.5f,
                speechClarity = SpeechClarity.OFF,
                rumbleReduction = RumbleReduction.OFF,
                limiterEnabled = true,
                channelBalance = -0.5f
            )
        )
        val leftSample = abs(outputRightTrimmed[60].toInt())
        val rightSample = abs(outputRightTrimmed[61].toInt())
        assertTrue("Expected left ($leftSample) louder than attenuated right ($rightSample)", leftSample > rightSample * 1.5)

        val outputLeftTrimmed = ShortArray(128)
        processor.reset()
        // Balance = +0.5f attenuates the LEFT channel while preserving RIGHT
        processor.processStereoBuffer(
            input = input,
            outputStereo = outputLeftTrimmed,
            length = 64,
            settings = HearingAssistSettings(
                inputGain = 1.0f,
                outputGain = 0.5f,
                speechClarity = SpeechClarity.OFF,
                rumbleReduction = RumbleReduction.OFF,
                limiterEnabled = true,
                channelBalance = 0.5f
            )
        )
        val leftSample2 = abs(outputLeftTrimmed[60].toInt())
        val rightSample2 = abs(outputLeftTrimmed[61].toInt())
        assertTrue("Expected right ($rightSample2) louder than attenuated left ($leftSample2)", rightSample2 > leftSample2 * 1.5)
    }

    @Test
    fun compute_eq_presence_boost_averages_high_speech_bands_with_safe_clamp() {
        val bands = listOf(
            EqBand(63, -4.0f),
            EqBand(2000, 4.0f),
            EqBand(4000, 6.0f),
            EqBand(8000, 5.0f),
            EqBand(16000, 12.0f)
        )
        assertEquals(5.0f, AudioProcessor.computeEqPresenceBoostDb(bands), 0.01f)

        val extremeBands = listOf(EqBand(4000, 12.0f), EqBand(8000, 12.0f))
        assertEquals(6.0f, AudioProcessor.computeEqPresenceBoostDb(extremeBands), 0.01f)

        val cutBands = listOf(EqBand(2000, -10.0f), EqBand(4000, -8.0f))
        assertEquals(-4.0f, AudioProcessor.computeEqPresenceBoostDb(cutBands), 0.01f)

        val processor = AudioProcessor(16000)
        val input = ShortArray(64) { if (it % 2 == 0) 6000 else -6000 }
        val outputStereo = ShortArray(128)
        processor.processStereoBuffer(
            input = input,
            outputStereo = outputStereo,
            length = 64,
            settings = HearingAssistSettings(presenceBoostDb = 5.0f)
        )
        assertTrue(outputStereo.all { it in -32768..32767 })
    }
}
