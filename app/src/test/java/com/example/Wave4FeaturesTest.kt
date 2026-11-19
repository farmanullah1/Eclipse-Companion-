package com.example

import com.example.bluetooth.protocol.VerifiedEclipseProtocol
import com.example.domain.AppError
import com.example.domain.BatteryHealthCalculator
import com.example.domain.BatteryHealthStatus
import com.example.domain.CallVoicePreset
import com.example.domain.EqProfile
import com.example.domain.ErrorScope
import com.example.domain.ErrorSeverity
import com.example.domain.RecoveryActionType
import com.example.domain.SleepFadeCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Wave4FeaturesTest {

    @Test
    fun batteryHealthCalculator_evaluatesStatusThresholds() {
        val optimal = BatteryHealthCalculator.compute(
            chargeCycles = 42,
            leftPercent = 92,
            rightPercent = 90,
            casePercent = 85,
            smartChargeGuardEnabled = false
        )
        assertEquals(BatteryHealthStatus.OPTIMAL, optimal.healthStatus)
        assertEquals(98, optimal.estimatedCapacityPercent)
        assertEquals(2, optimal.leftRightDeltaPercent)
        assertFalse(optimal.isImbalanced)
        assertFalse(optimal.smartChargeGuardTriggered)

        val good = BatteryHealthCalculator.compute(
            chargeCycles = 180,
            leftPercent = 70,
            rightPercent = 68,
            casePercent = 50,
            smartChargeGuardEnabled = true
        )
        assertEquals(BatteryHealthStatus.GOOD, good.healthStatus)
        assertEquals(91, good.estimatedCapacityPercent)
        assertFalse(good.smartChargeGuardTriggered)

        val aging = BatteryHealthCalculator.compute(
            chargeCycles = 360,
            leftPercent = 85,
            rightPercent = 65,
            casePercent = 40,
            smartChargeGuardEnabled = true
        )
        assertEquals(BatteryHealthStatus.AGING, aging.healthStatus)
        assertEquals(82, aging.estimatedCapacityPercent)
        assertEquals(20, aging.leftRightDeltaPercent)
        assertTrue(aging.isImbalanced)
        assertTrue(aging.smartChargeGuardTriggered)
    }

    @Test
    fun batteryHealthCalculator_handlesNullBudLevels() {
        val empty = BatteryHealthCalculator.compute(
            chargeCycles = -5,
            leftPercent = null,
            rightPercent = 80,
            casePercent = null,
            smartChargeGuardEnabled = true
        )
        assertEquals(0, empty.estimatedCycles)
        assertNull(empty.leftRightDeltaPercent)
        assertFalse(empty.isImbalanced)
        assertTrue(empty.smartChargeGuardTriggered)
    }

    @Test
    fun sleepFadeCalculator_computesSmoothLinearGainAndWindowFlag() {
        val total = 120_000L
        assertEquals(
            1.0f,
            SleepFadeCalculator.computeFadeGain(elapsedMillis = 105_000L, totalMillis = total, fadeEnabled = false),
            0.0001f
        )
        assertFalse(
            SleepFadeCalculator.isFadingOut(elapsedMillis = 105_000L, totalMillis = total, fadeEnabled = false)
        )

        // Before last 30s -> full gain, not fading
        assertEquals(
            1.0f,
            SleepFadeCalculator.computeFadeGain(elapsedMillis = 60_000L, totalMillis = total, fadeEnabled = true),
            0.0001f
        )
        assertFalse(
            SleepFadeCalculator.isFadingOut(elapsedMillis = 60_000L, totalMillis = total, fadeEnabled = true)
        )

        // Midway through 30s fade window (15s left out of 30s -> 0.5 gain)
        assertEquals(
            0.5f,
            SleepFadeCalculator.computeFadeGain(elapsedMillis = 105_000L, totalMillis = total, fadeEnabled = true),
            0.0001f
        )
        assertTrue(
            SleepFadeCalculator.isFadingOut(elapsedMillis = 105_000L, totalMillis = total, fadeEnabled = true)
        )

        // Completed -> 0.0 gain, fading finished
        assertEquals(
            0.0f,
            SleepFadeCalculator.computeFadeGain(elapsedMillis = 120_000L, totalMillis = total, fadeEnabled = true),
            0.0001f
        )
        assertFalse(
            SleepFadeCalculator.isFadingOut(elapsedMillis = 120_000L, totalMillis = total, fadeEnabled = true)
        )

        // Short 20s duration halves fade window to 10s
        assertEquals(
            0.5f,
            SleepFadeCalculator.computeFadeGain(elapsedMillis = 15_000L, totalMillis = 20_000L, fadeEnabled = true),
            0.0001f
        )
    }

    @Test
    fun callVoicePresets_conformToTenBandsAndVocalCurves() {
        assertEquals(4, CallVoicePreset.entries.size)
        CallVoicePreset.entries.forEach { preset ->
            assertEquals(EqProfile.FREQUENCIES.size, preset.bandsDb.size)
            assertTrue(preset.displayName.isNotBlank())
            assertTrue(preset.subtitle.isNotBlank())
            preset.bandsDb.forEach { gain ->
                assertTrue(gain in EqProfile.MIN_GAIN_DB..EqProfile.MAX_GAIN_DB)
            }
        }
        // Wind Cut steeply attenuates 32Hz and 63Hz sub-bass rumble
        assertTrue(CallVoicePreset.WIND_CUT.bandsDb[0] <= -7f)
        assertTrue(CallVoicePreset.WIND_CUT.bandsDb[1] <= -7f)
        // Crisp Voice boosts 1kHz..4kHz consonant presence (indices 5..7)
        assertTrue(CallVoicePreset.CRISP_VOICE.bandsDb[5] >= 2f)
        assertTrue(CallVoicePreset.CRISP_VOICE.bandsDb[6] >= 2f)
        assertTrue(CallVoicePreset.CRISP_VOICE.bandsDb[7] >= 2f)
    }

    @Test
    fun verifiedProtocol_ancTuningCommandsClampStrengthAndEncodeChecksum() {
        val clampedLow = VerifiedEclipseProtocol.buildJieLiRcspAncTuningCommand(strengthPercent = 5, windNoiseReduction = false)
        assertEquals(11, clampedLow.size)
        assertEquals(25.toByte(), clampedLow[8])
        assertEquals(0x00.toByte(), clampedLow[9])
        val expectedLowXor = clampedLow.dropLast(1).fold(0) { acc, b -> acc xor (b.toInt() and 0xFF) }.toByte()
        assertEquals(expectedLowXor, clampedLow.last())

        val clampedHigh = VerifiedEclipseProtocol.buildJieLiRcspAncTuningCommand(strengthPercent = 140, windNoiseReduction = true)
        assertEquals(100.toByte(), clampedHigh[8])
        assertEquals(0x01.toByte(), clampedHigh[9])
        val expectedHighXor = clampedHigh.dropLast(1).fold(0) { acc, b -> acc xor (b.toInt() and 0xFF) }.toByte()
        assertEquals(expectedHighXor, clampedHigh.last())

        val vendorFrame = VerifiedEclipseProtocol.buildVendorFramedAncTuningCommand(strengthPercent = 75, windNoiseReduction = true)
        assertEquals(6, vendorFrame.size)
        assertEquals(0xAA.toByte(), vendorFrame[0])
        assertEquals(75.toByte(), vendorFrame[3])
        assertEquals(0x01.toByte(), vendorFrame[4])
        val expectedVendorXor = vendorFrame.dropLast(1).fold(0) { acc, b -> acc xor (b.toInt() and 0xFF) }.toByte()
        assertEquals(expectedVendorXor, vendorFrame.last())
    }

    @Test
    fun appError_defaultsAreScopedAndSafe() {
        val err = AppError(title = "Connection dropped", message = "Tap Retry to reconnect.")
        assertEquals(ErrorSeverity.ERROR, err.severity)
        assertEquals(ErrorScope.GLOBAL, err.scope)
        assertEquals(RecoveryActionType.NONE, err.recoveryAction)
        assertNull(err.recoveryLabel)
    }
}
