package com.example

import com.example.domain.FrequencySweepCalculator
import com.example.domain.SignalQualityBand
import com.example.domain.SignalQualityCalculator
import com.example.domain.SweepChannel
import com.example.domain.VolumeExposureZone
import com.example.domain.VolumeHealthCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Wave5FeaturesTest {

    @Test
    fun signalQualityCalculator_evaluatesAllConnectionAndRssiStates() {
        val disconnected = SignalQualityCalculator.evaluate(
            rssiDbm = -50,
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
        assertNull(demo.rssiDbm)

        val noRssi = SignalQualityCalculator.evaluate(
            rssiDbm = null,
            isConnected = true,
            isVirtualDemo = false
        )
        assertEquals(SignalQualityBand.UNAVAILABLE, noRssi.band)
        assertNull(noRssi.rssiDbm)

        assertEquals(
            SignalQualityBand.EXCELLENT,
            SignalQualityCalculator.evaluate(-52, isConnected = true, isVirtualDemo = false).band
        )
        assertEquals(
            SignalQualityBand.GOOD,
            SignalQualityCalculator.evaluate(-64, isConnected = true, isVirtualDemo = false).band
        )
        assertEquals(
            SignalQualityBand.FAIR,
            SignalQualityCalculator.evaluate(-76, isConnected = true, isVirtualDemo = false).band
        )
        assertEquals(
            SignalQualityBand.WEAK,
            SignalQualityCalculator.evaluate(-90, isConnected = true, isVirtualDemo = false).band
        )
    }

    @Test
    fun frequencySweepCalculator_interpolatesLogarithmicallyWithinRange() {
        assertEquals(FrequencySweepCalculator.MIN_HZ, FrequencySweepCalculator.frequencyAtProgress(-0.5f))
        assertEquals(FrequencySweepCalculator.MIN_HZ, FrequencySweepCalculator.frequencyAtProgress(0.0f))
        assertEquals(FrequencySweepCalculator.MAX_HZ, FrequencySweepCalculator.frequencyAtProgress(1.0f))
        assertEquals(FrequencySweepCalculator.MAX_HZ, FrequencySweepCalculator.frequencyAtProgress(1.5f))

        val midHz = FrequencySweepCalculator.frequencyAtProgress(0.5f)
        // Geometric mean of 20 and 16000 is sqrt(320000) ~= 566 Hz
        assertTrue("Expected ~566 Hz at midpoint, got $midHz", midHz in 560..572)

        assertTrue(
            FrequencySweepCalculator.frequencyAtProgress(0.25f) <
                FrequencySweepCalculator.frequencyAtProgress(0.75f)
        )
        assertEquals(3, SweepChannel.entries.size)
    }

    @Test
    fun volumeHealthCalculator_classifiesExposureZonesAndClampsInputs() {
        val quiet = VolumeHealthCalculator.compute(
            volumePercent = -10,
            dailyDosePercent = -5,
            safeLimitEnabled = true
        )
        assertEquals(0, quiet.volumePercent)
        assertEquals(0, quiet.dailyDosePercent)
        assertEquals(VolumeExposureZone.QUIET, quiet.zone)

        val safe = VolumeHealthCalculator.compute(
            volumePercent = 65,
            dailyDosePercent = 40,
            safeLimitEnabled = true
        )
        assertEquals(VolumeExposureZone.SAFE, safe.zone)
        assertTrue(safe.estimatedDba in 70..84)

        val loud = VolumeHealthCalculator.compute(
            volumePercent = 120,
            dailyDosePercent = 250,
            safeLimitEnabled = true
        )
        assertEquals(100, loud.volumePercent)
        assertEquals(200, loud.dailyDosePercent)
        assertEquals(VolumeExposureZone.LOUD, loud.zone)
        assertTrue(loud.estimatedDba >= 85)
    }
}
