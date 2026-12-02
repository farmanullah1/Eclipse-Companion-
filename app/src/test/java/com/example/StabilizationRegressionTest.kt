package com.example

import com.example.audio.HearingAssistPhase
import com.example.audio.HearingAssistSettings
import com.example.audio.ToolMode
import com.example.domain.FrequencySweepCalculator
import com.example.domain.SignalQualityBand
import com.example.domain.SignalQualityCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StabilizationRegressionTest {

    @Test
    fun hearingCalibrationMode_usesContinuousSafeAmplitude() {
        val mode = ToolMode.HEARING_CALIBRATION
        assertEquals(0, mode.durationSeconds)
        assertTrue("Calibration amplitude should start safely low", mode.amplitude in 0.05f..0.25f)
        assertTrue(ToolMode.entries.contains(ToolMode.RELAXATION))
        assertTrue(ToolMode.entries.contains(ToolMode.FIT_TEST))
    }

    @Test
    fun signalQualityCalculator_mapsDisconnectedDemoAndRssiBandsAccurately() {
        val disconnected = SignalQualityCalculator.evaluate(
            rssiDbm = -55,
            isConnected = false,
            isVirtualDemo = false
        )
        assertEquals(SignalQualityBand.UNAVAILABLE, disconnected.band)
        assertNull(disconnected.rssiDbm)

        val demo = SignalQualityCalculator.evaluate(
            rssiDbm = null,
            isConnected = true,
            isVirtualDemo = true
        )
        assertEquals(SignalQualityBand.DEMO, demo.band)

        val noRssi = SignalQualityCalculator.evaluate(
            rssiDbm = null,
            isConnected = true,
            isVirtualDemo = false
        )
        assertEquals(SignalQualityBand.UNAVAILABLE, noRssi.band)

        assertEquals(
            SignalQualityBand.EXCELLENT,
            SignalQualityCalculator.evaluate(-54, isConnected = true, isVirtualDemo = false).band
        )
        assertEquals(
            SignalQualityBand.GOOD,
            SignalQualityCalculator.evaluate(-64, isConnected = true, isVirtualDemo = false).band
        )
        assertEquals(
            SignalQualityBand.FAIR,
            SignalQualityCalculator.evaluate(-75, isConnected = true, isVirtualDemo = false).band
        )
        assertEquals(
            SignalQualityBand.WEAK,
            SignalQualityCalculator.evaluate(-89, isConnected = true, isVirtualDemo = false).band
        )
    }

    @Test
    fun hearingAssistSettings_retainsSafeGainBoundsAndErrorPhase() {
        val defaults = HearingAssistSettings()
        assertTrue(defaults.outputGain in HearingAssistSettings.MIN_OUTPUT_GAIN..HearingAssistSettings.MAX_OUTPUT_GAIN)
        assertEquals(0.65f, HearingAssistSettings.MAX_OUTPUT_GAIN, 0.0001f)
        assertTrue(HearingAssistPhase.entries.contains(HearingAssistPhase.ERROR))
    }

    @Test
    fun frequencySweepCalculator_clampsEndpointsCleanly() {
        assertEquals(FrequencySweepCalculator.MIN_HZ, FrequencySweepCalculator.frequencyAtProgress(-0.5f))
        assertEquals(FrequencySweepCalculator.MAX_HZ, FrequencySweepCalculator.frequencyAtProgress(1.5f))
        val mid = FrequencySweepCalculator.frequencyAtProgress(0.5f)
        assertTrue(mid > FrequencySweepCalculator.MIN_HZ && mid < FrequencySweepCalculator.MAX_HZ)
    }
}
