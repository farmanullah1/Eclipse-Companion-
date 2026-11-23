package com.example

import com.example.audio.SystemVolumeObserver
import com.example.domain.DailyDoseAccumulator
import com.example.domain.DailyDoseLedger
import com.example.domain.DeviceAcousticProfile
import com.example.domain.NavigationDeepLinkContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationTelemetryWave7Test {

    @Test
    fun dailyDoseAccumulator_3dbExchangeRuleAndRollover() {
        val day100 = 100L
        val base = DailyDoseLedger(epochDay = day100, accumulatedDosePercent = 10f, listeningSeconds = 600, peakEstimatedDba = 78)

        // At 85 dBA (reference), 60 seconds = 12.5% / 60 = ~0.20833%
        val afterMin = DailyDoseAccumulator.accumulate(
            current = base,
            currentEpochDay = day100,
            estimatedDba = 85,
            elapsedMillis = 60_000L,
            isActivelyStreaming = true,
            nowEpochMs = 1_000L
        )
        assertEquals(10.20833f, afterMin.accumulatedDosePercent, 0.01f)
        assertEquals(660, afterMin.listeningSeconds)
        assertEquals(85, afterMin.peakEstimatedDba)

        // Inactive streaming does not add dose or seconds
        val paused = DailyDoseAccumulator.accumulate(
            current = afterMin,
            currentEpochDay = day100,
            estimatedDba = 92,
            elapsedMillis = 30_000L,
            isActivelyStreaming = false,
            nowEpochMs = 2_000L
        )
        assertEquals(afterMin.accumulatedDosePercent, paused.accumulatedDosePercent, 0.0001f)
        assertEquals(afterMin.listeningSeconds, paused.listeningSeconds)

        // Calendar day rollover resets counters cleanly
        val rolledOver = DailyDoseAccumulator.accumulate(
            current = paused,
            currentEpochDay = day100 + 1L,
            estimatedDba = 72,
            elapsedMillis = 10_000L,
            isActivelyStreaming = true,
            nowEpochMs = 3_000L
        )
        assertEquals(day100 + 1L, rolledOver.epochDay)
        assertEquals(10, rolledOver.listeningSeconds)
        assertTrue(rolledOver.accumulatedDosePercent < 0.05f)
        assertEquals(72, rolledOver.peakEstimatedDba)
    }

    @Test
    fun dailyDoseAccumulator_remainingSafeHoursScalesProperly() {
        // At 85 dBA with 50% dose remaining, 50 / 12.5 = 4.0 hours
        assertEquals(4.0f, DailyDoseAccumulator.estimateRemainingSafeHours(85, 50f), 0.05f)
        // Below quiet threshold returns 24h cap
        assertEquals(24.0f, DailyDoseAccumulator.estimateRemainingSafeHours(60, 20f), 0.01f)
        // At >= 100% dose returns 0h
        assertEquals(0.0f, DailyDoseAccumulator.estimateRemainingSafeHours(85, 100f), 0.01f)
    }

    @Test
    fun deviceAcousticProfile_normalizesAddresses() {
        assertEquals("AA:BB:CC:11:22:33", DeviceAcousticProfile.normalizeAddress("  aa:bb:cc:11:22:33 "))
        assertEquals("VIRTUAL_RONIN_ECLIPSE", DeviceAcousticProfile.normalizeAddress("virtual_ronin_eclipse"))
        assertNull(DeviceAcousticProfile.normalizeAddress(null))
        assertNull(DeviceAcousticProfile.normalizeAddress("   "))
    }

    @Test
    fun systemVolumeObserver_computesSafeTargetIndex() {
        assertEquals(10, SystemVolumeObserver.computeTargetVolumeIndex(currentIndex = 14, maxIndex = 15, targetPercent = 70))
        assertEquals(6, SystemVolumeObserver.computeTargetVolumeIndex(currentIndex = 6, maxIndex = 15, targetPercent = 70))
        assertEquals(7, SystemVolumeObserver.computeTargetVolumeIndex(currentIndex = 9, maxIndex = 10, targetPercent = 70))
        assertEquals(0, SystemVolumeObserver.computeTargetVolumeIndex(currentIndex = 5, maxIndex = 0, targetPercent = 70))
        assertEquals(15, SystemVolumeObserver.computeTargetVolumeIndex(currentIndex = 15, maxIndex = 15, targetPercent = 120))
    }

    @Test
    fun navigationDeepLinkContract_resolvesValidWidgetAndTileTargets() {
        assertEquals(
            NavigationDeepLinkContract.DEST_SOUND_SETTINGS,
            NavigationDeepLinkContract.resolveDestinationName(
                destinationExtra = null,
                action = NavigationDeepLinkContract.ACTION_QS_TILE_PREFERENCES
            )
        )
        assertEquals(
            NavigationDeepLinkContract.DEST_FIT_TEST,
            NavigationDeepLinkContract.resolveDestinationName(
                destinationExtra = " fit_test ",
                action = "com.example.action.WIDGET_DEEP_LINK_FIT_TEST"
            )
        )
        assertEquals(
            NavigationDeepLinkContract.DEST_EQUALIZER,
            NavigationDeepLinkContract.resolveDestinationName(
                destinationExtra = "EQUALIZER",
                action = null
            )
        )
        assertNull(
            NavigationDeepLinkContract.resolveDestinationName(
                destinationExtra = "UNKNOWN_SCREEN",
                action = "android.intent.action.MAIN"
            )
        )
    }
}
