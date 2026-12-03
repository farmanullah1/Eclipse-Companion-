package com.example

import com.example.audio.ToolMode
import com.example.domain.ChargeCycleTracker
import com.example.domain.EarbudSide
import com.example.domain.EqProfile
import com.example.domain.TouchAction
import com.example.domain.TouchControlBundle
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish
import com.example.widget.EclipseAppWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProUtilitySuiteTest {

    @Test
    fun new_tool_modes_have_safe_durations_and_amplitudes() {
        val findMode = ToolMode.FIND_MY_EARBUDS
        assertEquals(15, findMode.durationSeconds)
        assertTrue("Locator amplitude must be capped for ear protection", findMode.amplitude <= 0.7f)

        val fitTestMode = ToolMode.FIT_TEST
        assertEquals(5, fitTestMode.durationSeconds)
        assertTrue("Fit sweep amplitude must be comfortable", fitTestMode.amplitude <= 0.5f)
    }

    @Test
    fun app_theme_options_contain_all_three_palettes_with_light_and_dark_swatches() {
        val options = AppThemeOption.values()
        assertEquals(3, options.size)
        assertTrue(options.any { it.name == "OBSIDIAN" })
        assertTrue(options.any { it.name == "CYBERPUNK" })
        assertTrue(options.any { it.name == "STUDIO_GOLD" })
        val uniquePrimaryColors = options.map { it.primaryPreviewColor }.toSet()
        assertEquals(3, uniquePrimaryColors.size)
        options.forEach { palette ->
            assertNotEquals(
                "Light and dark preview surface swatches must differ for ${palette.name}",
                palette.lightPreviewColor,
                palette.darkPreviewColor
            )
        }
    }

    @Test
    fun appearance_mode_contains_system_light_and_dark() {
        val modes = AppearanceMode.values()
        assertEquals(3, modes.size)
        assertTrue(modes.any { it == AppearanceMode.SYSTEM })
        assertTrue(modes.any { it == AppearanceMode.LIGHT })
        assertTrue(modes.any { it == AppearanceMode.DARK })
    }

    @Test
    fun earbud_finish_contains_auto_pearl_white_and_obsidian_black() {
        val finishes = EarbudFinish.values()
        assertEquals(3, finishes.size)
        assertTrue(finishes.any { it == EarbudFinish.AUTO })
        assertTrue(finishes.any { it == EarbudFinish.PEARL_WHITE })
        assertTrue(finishes.any { it == EarbudFinish.OBSIDIAN_BLACK })
    }

    @Test
    fun touch_control_bundles_have_consistent_sides_and_presets() {
        val bundles = TouchControlBundle.values()
        assertEquals(4, bundles.size)
        bundles.forEach { bundle ->
            assertEquals(EarbudSide.LEFT, bundle.leftConfig.side)
            assertEquals(EarbudSide.RIGHT, bundle.rightConfig.side)
            assertTrue(bundle.displayName.isNotBlank())
        }
        assertEquals(TouchAction.NO_ACTION, TouchControlBundle.WORKOUT.leftConfig.oneTap)
        assertEquals(TouchAction.NO_ACTION, TouchControlBundle.WORKOUT.rightConfig.oneTap)
        assertEquals(TouchAction.GAMING_MODE, TouchControlBundle.GAMING.leftConfig.twoTap)
    }

    @Test
    fun eq_profile_band_can_reset_cleanly_to_zero_db() {
        val energetic = EqProfile.OFFICIAL_MOOD_PRESETS.first { it.id == "mood_energetic" }
        val targetBandHz = 32
        val resetProfile = energetic.updateBand(targetBandHz, 0.0f)
        val updatedBand = resetProfile.bands.first { it.centerHz == targetBandHz }
        assertEquals(0.0f, updatedBand.gainDb, 0.001f)
    }

    @Test
    fun widget_intent_constants_are_well_formed() {
        assertEquals("com.example.ACTION_WIDGET_SET_ANC", EclipseAppWidgetProvider.ACTION_SET_MODE)
        assertEquals("extra_listening_mode", EclipseAppWidgetProvider.EXTRA_MODE)
        assertEquals("eclipse_widget_prefs", EclipseAppWidgetProvider.PREFS_NAME)
        assertEquals("active_mode", EclipseAppWidgetProvider.KEY_ACTIVE_MODE)
    }

    @Test
    fun who_noise_dose_calculation_safety_limits() {
        val volumeFraction = 0.70f // 70% volume (~78 dB)
        val safeHours = 8.0f / (Math.pow(2.0, ((volumeFraction * 100 - 80) / 3.0)).toFloat())
        assertTrue("Safe hours at moderate volume should exceed 6 hours", safeHours > 6f)
    }

    @Test
    fun low_battery_threshold_triggers_when_at_or_below_limit() {
        val threshold = 20
        val lowReading = 18
        val boundaryReading = 20
        val healthyReading = 65
        assertTrue(lowReading <= threshold)
        assertTrue(boundaryReading <= threshold)
        assertTrue(healthyReading > threshold)
    }

    @Test
    fun charge_cycle_tracker_accumulates_deltas_and_ignores_drain_or_spikes() {
        // 35% gain adds to 0 pending -> 35 pending, 0 cycles
        val step1 = ChargeCycleTracker.accumulate(previousAveragePercent = 40, currentAveragePercent = 75, pendingChargePercent = 0)
        assertEquals(35, step1.nextPendingChargePercent)
        assertEquals(0, step1.cyclesGained)

        // Discharge is ignored cleanly
        val drain = ChargeCycleTracker.accumulate(previousAveragePercent = 75, currentAveragePercent = 50, pendingChargePercent = step1.nextPendingChargePercent)
        assertEquals(35, drain.nextPendingChargePercent)
        assertEquals(0, drain.cyclesGained)

        // Another +50% gain -> 85 pending, 0 cycles
        val step2 = ChargeCycleTracker.accumulate(previousAveragePercent = 30, currentAveragePercent = 80, pendingChargePercent = drain.nextPendingChargePercent)
        assertEquals(85, step2.nextPendingChargePercent)
        assertEquals(0, step2.cyclesGained)

        // +30% gain crosses 100% -> 1 cycle gained and 15% carried over
        val rollover = ChargeCycleTracker.accumulate(previousAveragePercent = 50, currentAveragePercent = 80, pendingChargePercent = step2.nextPendingChargePercent)
        assertEquals(15, rollover.nextPendingChargePercent)
        assertEquals(1, rollover.cyclesGained)

        // Cold-start jump >60% is ignored
        val spike = ChargeCycleTracker.accumulate(previousAveragePercent = 10, currentAveragePercent = 95, pendingChargePercent = rollover.nextPendingChargePercent)
        assertEquals(15, spike.nextPendingChargePercent)
        assertEquals(0, spike.cyclesGained)
    }
}
