package com.example

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import com.example.domain.FontScalePreference
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LaunchAndUiSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun mainActivity_launchesAndNavigatesAllScreensSafely_compact() {
        composeRule.waitForIdle()
        val activity = composeRule.activity
        val viewModel = ViewModelProvider(activity)[MainViewModel::class.java]

        composeRule.onNodeWithTag("home_screen").assertExists()

        // Connect Virtual Demo device to exercise connected states across screens
        composeRule.runOnUiThread {
            viewModel.connectVirtualDemoDevice()
        }
        composeRule.waitForIdle()

        // Exercise every AppScreen in navigation graph
        for (screen in AppScreen.entries) {
            composeRule.runOnUiThread {
                viewModel.navigateTo(screen)
            }
            composeRule.waitForIdle()
            when (screen) {
                AppScreen.HEARING_ASSIST -> composeRule.onNodeWithTag("hearing_assist_hero_banner").assertExists()
                AppScreen.TIPS -> composeRule.onNodeWithTag("tips_editorial_banner").assertExists()
                AppScreen.PRODUCTS -> composeRule.onNodeWithTag("products_showcase_banner").assertExists()
                else -> Unit
            }
        }

        // Verify returning HOME from every top-level tab works cleanly without stack corruption
        for (tab in listOf(AppScreen.TIPS, AppScreen.PRODUCTS, AppScreen.SETTINGS)) {
            composeRule.runOnUiThread {
                viewModel.navigateTopLevelTab(tab)
            }
            composeRule.waitForIdle()
            composeRule.runOnUiThread {
                viewModel.navigateTopLevelTab(AppScreen.HOME)
            }
            composeRule.waitForIdle()
            assertTrue(
                "Expected home_screen after returning from $tab",
                composeRule.onAllNodesWithTag("home_screen").fetchSemanticsNodes().isNotEmpty()
            )
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "w840dp-h420dp-land")
    fun mainActivity_rendersAllScreensSafely_landscapeWide() {
        composeRule.waitForIdle()
        val activity = composeRule.activity
        val viewModel = ViewModelProvider(activity)[MainViewModel::class.java]

        composeRule.runOnUiThread {
            viewModel.connectVirtualDemoDevice()
        }
        composeRule.waitForIdle()

        for (screen in AppScreen.entries) {
            composeRule.runOnUiThread {
                viewModel.navigateTo(screen)
            }
            composeRule.waitForIdle()
        }

        // Open touch gesture bottom sheet in compact-height landscape to verify scrollability & selection
        composeRule.runOnUiThread {
            viewModel.navigateTo(AppScreen.TOUCH_SETTINGS)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("One Tap").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Volume +").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.runOnUiThread {
            viewModel.navigateTopLevelTab(AppScreen.HOME)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("app_navigation_rail").assertExists()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h640dp")
    fun mainActivity_highContrastComfortableScale_rendersDialogsAndStudioCleanly() {
        composeRule.waitForIdle()
        val activity = composeRule.activity
        val viewModel = ViewModelProvider(activity)[MainViewModel::class.java]

        composeRule.runOnUiThread {
            viewModel.setHighContrastEnabled(true)
            viewModel.setFontScalePreference(FontScalePreference.COMFORTABLE)
            viewModel.connectVirtualDemoDevice()
        }
        composeRule.waitForIdle()

        // Verify Equalizer studio + Calibration Wizard dialog
        composeRule.runOnUiThread {
            viewModel.navigateTo(AppScreen.EQUALIZER)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ten_band_slider_card").assertExists()
        composeRule.onNodeWithTag("hearing_calibration_card").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("hearing_calibration_dialog").assertExists()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitForIdle()

        // Verify Sound Settings + Touch Settings + Diagnostics + Error Log
        for (screen in listOf(
            AppScreen.SOUND_SETTINGS,
            AppScreen.CHANNEL_LATENCY,
            AppScreen.DIAGNOSTICS,
            AppScreen.ERROR_LOG,
            AppScreen.SETTINGS
        )) {
            composeRule.runOnUiThread {
                viewModel.navigateTo(screen)
            }
            composeRule.waitForIdle()
        }

        composeRule.onNodeWithTag("settings_screen").assertExists()
    }
}
