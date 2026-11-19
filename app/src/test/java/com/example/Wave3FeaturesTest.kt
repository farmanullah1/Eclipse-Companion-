package com.example

import com.example.domain.AudioScene
import com.example.domain.BatteryRuntimeEstimator
import com.example.domain.CareTask
import com.example.domain.ChannelCheckMode
import com.example.domain.EqProfile
import com.example.domain.SpatialRoomPreset
import com.example.ui.theme.isWithinDarkSchedule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Wave3FeaturesTest {

    @Test
    fun dark_schedule_evaluates_overnight_hours_accurately() {
        // Default 20:00 -> 07:00
        assertTrue(isWithinDarkSchedule(currentHour = 20, startHour = 20, endHour = 7))
        assertTrue(isWithinDarkSchedule(currentHour = 23, startHour = 20, endHour = 7))
        assertTrue(isWithinDarkSchedule(currentHour = 0, startHour = 20, endHour = 7))
        assertTrue(isWithinDarkSchedule(currentHour = 6, startHour = 20, endHour = 7))
        assertFalse(isWithinDarkSchedule(currentHour = 7, startHour = 20, endHour = 7))
        assertFalse(isWithinDarkSchedule(currentHour = 13, startHour = 20, endHour = 7))
        assertFalse(isWithinDarkSchedule(currentHour = 19, startHour = 20, endHour = 7))
    }

    @Test
    fun dark_schedule_handles_same_day_and_equal_bounds() {
        assertTrue(isWithinDarkSchedule(currentHour = 10, startHour = 8, endHour = 18))
        assertFalse(isWithinDarkSchedule(currentHour = 18, startHour = 8, endHour = 18))
        assertFalse(isWithinDarkSchedule(currentHour = 12, startHour = 12, endHour = 12))
    }

    @Test
    fun battery_runtime_estimator_reflects_anc_and_spatial_overhead() {
        val offHours = BatteryRuntimeEstimator.estimateBudHoursRemaining(
            percent = 100,
            ancActive = false,
            spatialActive = false
        )
        val ancHours = BatteryRuntimeEstimator.estimateBudHoursRemaining(
            percent = 100,
            ancActive = true,
            spatialActive = false
        )
        val ancSpatialHours = BatteryRuntimeEstimator.estimateBudHoursRemaining(
            percent = 100,
            ancActive = true,
            spatialActive = true
        )

        assertTrue("Off mode should yield longer runtime than ANC", offHours > ancHours)
        assertTrue("ANC without Spatial should yield longer runtime than ANC + Spatial", ancHours > ancSpatialHours)
        assertEquals("5h", BatteryRuntimeEstimator.formatDuration(5.0f))
        assertEquals("4h 30m", BatteryRuntimeEstimator.formatDuration(4.5f))
    }

    @Test
    fun battery_runtime_total_with_case_returns_null_without_bud_levels() {
        assertNull(
            BatteryRuntimeEstimator.estimateTotalWithCaseHours(
                leftPercent = null,
                rightPercent = null,
                casePercent = 80,
                ancActive = true,
                spatialActive = false
            )
        )
        val total = BatteryRuntimeEstimator.estimateTotalWithCaseHours(
            leftPercent = 80,
            rightPercent = 60,
            casePercent = 100,
            ancActive = false,
            spatialActive = false
        )
        assertNotNull(total)
        assertTrue(total!! > 20f)
    }

    @Test
    fun audio_scenes_reference_valid_eq_presets_and_bundles() {
        val officialIds = EqProfile.OFFICIAL_MOOD_PRESETS.map { it.id }.toSet()
        assertEquals(5, AudioScene.entries.size)
        AudioScene.entries.forEach { scene ->
            assertTrue(scene.displayName.isNotBlank())
            assertTrue(scene.subtitle.isNotBlank())
            assertTrue(
                "Scene ${scene.name} references unknown eqProfileId ${scene.eqProfileId}",
                officialIds.contains(scene.eqProfileId)
            )
        }
    }

    @Test
    fun spatial_presets_care_tasks_and_channel_modes_are_valid() {
        assertEquals(3, SpatialRoomPreset.entries.size)
        SpatialRoomPreset.entries.forEach { preset ->
            assertTrue(preset.roomSize in 10..100)
            assertTrue(preset.stageWidth in 10..100)
            assertTrue(preset.warmth in 0..100)
        }

        assertEquals(4, CareTask.entries.size)
        assertEquals(4, CareTask.entries.map { it.id }.toSet().size)
        assertEquals(4, ChannelCheckMode.entries.size)
    }
}
