package com.example

import com.example.domain.AudioCodecInfo
import com.example.domain.AudioScene
import com.example.domain.AutomationRuleEvaluator
import com.example.domain.DeviceAcousticProfile
import com.example.domain.DeviceTouchSettings
import com.example.domain.EarbudSide
import com.example.domain.EarbudTouchConfig
import com.example.domain.EqBand
import com.example.domain.EqPresetCategory
import com.example.domain.EqProfile
import com.example.domain.FontScalePreference
import com.example.domain.FullBackupCodec
import com.example.domain.FullBackupPayload
import com.example.domain.LinkStabilityEvaluator
import com.example.domain.LinkStabilityStatus
import com.example.domain.ListeningMode
import com.example.domain.OnboardingChecklistState
import com.example.domain.OnboardingStep
import com.example.domain.ProfileAutomationRule
import com.example.domain.TouchAction
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish
import com.example.ui.theme.buildTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EcosystemEnhancementsTest {

    @Test
    fun automationRuleEvaluator_handlesScheduleWindowsOvernightWrapAndVoiceCallPriority() {
        assertTrue(AutomationRuleEvaluator.isHourInWindow(currentHour = 7, startHour = 7, endHour = 10))
        assertTrue(AutomationRuleEvaluator.isHourInWindow(currentHour = 9, startHour = 7, endHour = 10))
        assertFalse(AutomationRuleEvaluator.isHourInWindow(currentHour = 10, startHour = 7, endHour = 10))

        // Overnight wrap window 21..6
        assertTrue(AutomationRuleEvaluator.isHourInWindow(currentHour = 21, startHour = 21, endHour = 6))
        assertTrue(AutomationRuleEvaluator.isHourInWindow(currentHour = 2, startHour = 21, endHour = 6))
        assertFalse(AutomationRuleEvaluator.isHourInWindow(currentHour = 6, startHour = 21, endHour = 6))
        assertFalse(AutomationRuleEvaluator.isHourInWindow(currentHour = 14, startHour = 21, endHour = 6))

        val rules = ProfileAutomationRule.DEFAULTS.map { r ->
            if (r.id == "rule_commute" || r.id == "rule_evening") r.copy(enabled = true) else r
        }

        // Morning commute matched when not in call
        val morningMatch = AutomationRuleEvaluator.evaluateActiveRule(
            rules = rules,
            currentHour = 8,
            isVoiceCallActive = false,
            isMediaPlaybackActive = false
        )
        assertEquals("rule_commute", morningMatch?.id)

        // Voice call takes priority over schedule window
        val callPriority = AutomationRuleEvaluator.evaluateActiveRule(
            rules = rules,
            currentHour = 8,
            isVoiceCallActive = true,
            isMediaPlaybackActive = true
        )
        assertEquals("rule_voice_call", callPriority?.id)

        // Disabled rules never match
        val allDisabled = rules.map { it.copy(enabled = false) }
        assertNull(
            AutomationRuleEvaluator.evaluateActiveRule(
                rules = allDisabled,
                currentHour = 8,
                isVoiceCallActive = true,
                isMediaPlaybackActive = true
            )
        )
    }

    @Test
    fun onboardingChecklistState_tracksCompletionAndFitReminderDueWindow() {
        val empty = OnboardingChecklistState()
        assertEquals(0, empty.completedCount)
        assertEquals(5, empty.totalCount)
        assertEquals(0f, empty.completionFraction, 0.001f)
        assertFalse(empty.isAllComplete)

        val partial = empty.copy(
            completedStepIds = setOf(OnboardingStep.PAIR_OR_DEMO.id, OnboardingStep.FIT_TEST.id)
        )
        assertEquals(2, partial.completedCount)
        assertEquals(0.4f, partial.completionFraction, 0.001f)
        assertFalse(partial.isAllComplete)

        val full = empty.copy(
            completedStepIds = OnboardingStep.entries.map { it.id }.toSet()
        )
        assertTrue(full.isAllComplete)
        assertEquals(1.0f, full.completionFraction, 0.001f)

        val dayMs = 24L * 60L * 60L * 1000L
        val testedAt = 1_000_000_000L
        val withRecentTest = partial.copy(fitReminderIntervalDays = 14, lastFitTestEpochMs = testedAt)
        assertFalse(withRecentTest.isFitReminderDue(testedAt + 5 * dayMs))
        assertEquals(5, withRecentTest.daysSinceLastFitTest(testedAt + 5 * dayMs))
        assertTrue(withRecentTest.isFitReminderDue(testedAt + 14 * dayMs))

        val reminderOff = withRecentTest.copy(fitReminderIntervalDays = 0)
        assertFalse(reminderOff.isFitReminderDue(testedAt + 60 * dayMs))
    }

    @Test
    fun linkStabilityEvaluator_evaluatesStandbyRecoveringVirtualAndRssiThresholds() {
        val standby = LinkStabilityEvaluator.evaluate(
            guardEnabled = true,
            isConnected = false,
            isVirtualDemo = false,
            rssiDbm = -50,
            dropoutCount = 0,
            recoveryCount = 0,
            isRecovering = false
        )
        assertEquals(LinkStabilityStatus.STANDBY, standby.status)

        val recovering = LinkStabilityEvaluator.evaluate(
            guardEnabled = true,
            isConnected = true,
            isVirtualDemo = false,
            rssiDbm = -88,
            dropoutCount = 1,
            recoveryCount = 1,
            isRecovering = true
        )
        assertEquals(LinkStabilityStatus.RECOVERING, recovering.status)

        val virtual = LinkStabilityEvaluator.evaluate(
            guardEnabled = true,
            isConnected = true,
            isVirtualDemo = true,
            rssiDbm = null,
            dropoutCount = 0,
            recoveryCount = 0,
            isRecovering = false
        )
        assertEquals(LinkStabilityStatus.STABLE, virtual.status)

        assertEquals(
            LinkStabilityStatus.STABLE,
            LinkStabilityEvaluator.evaluate(true, true, false, -58, 0, 0, false).status
        )
        assertEquals(
            LinkStabilityStatus.FAIR,
            LinkStabilityEvaluator.evaluate(true, true, false, -76, 0, 0, false).status
        )
        assertEquals(
            LinkStabilityStatus.UNSTABLE,
            LinkStabilityEvaluator.evaluate(true, true, false, -88, 1, 0, false).status
        )

        val codec = AudioCodecInfo(
            codecName = "AAC",
            sampleRateHz = 44100,
            bitsPerSample = 16,
            channelMode = "Stereo",
            isHardwareReported = true
        )
        assertTrue(codec.formatSummary().contains("AAC"))
        assertTrue(codec.formatSummary().contains("44.1 kHz"))
        assertTrue(codec.formatSummary().contains("16-bit"))
    }

    @Test
    fun fullBackupPayload_summarizesSectionsAndRejectsBlankJson() {
        val customEq = EqProfile(
            id = "custom_studio_1",
            name = "Acoustic Warmth",
            category = EqPresetCategory.CUSTOM,
            bands = EqProfile.FREQUENCIES.mapIndexed { idx, hz ->
                EqBand(hz, if (idx < 3) 2.5f else -0.5f)
            },
            createdAtEpochMillis = 123456789L,
            isUserEditable = true
        )
        val touch = DeviceTouchSettings(
            leftConfig = EarbudTouchConfig(
                side = EarbudSide.LEFT,
                oneTap = TouchAction.VOLUME_DOWN,
                twoTap = TouchAction.ANC_SWITCHING,
                threeTap = TouchAction.PREVIOUS_TRACK,
                tapAndHold = TouchAction.VOICE_ASSISTANT
            ),
            rightConfig = EarbudTouchConfig(
                side = EarbudSide.RIGHT,
                oneTap = TouchAction.VOLUME_UP,
                twoTap = TouchAction.PLAY_PAUSE,
                threeTap = TouchAction.NEXT_TRACK,
                tapAndHold = TouchAction.GAMING_MODE
            )
        )
        val payload = FullBackupPayload(
            version = 2,
            exportedAtEpochMs = 999888777L,
            appTheme = AppThemeOption.STUDIO_GOLD,
            appearanceMode = AppearanceMode.DARK,
            amoledDarkEnabled = true,
            dynamicColorEnabled = false,
            highContrastEnabled = true,
            fontScale = FontScalePreference.COMFORTABLE,
            darkScheduleEnabled = true,
            darkScheduleStartHour = 21,
            darkScheduleEndHour = 7,
            earbudFinish = EarbudFinish.PEARL_WHITE,
            lowBatteryThreshold = 20,
            channelBalance = -0.15f,
            ancStrengthPercent = 90,
            windNoiseReductionEnabled = true,
            smartChargeGuardEnabled = true,
            sleepAutoFadeEnabled = false,
            gamingModeEnabled = true,
            callVoicePresetName = "CRISP_VOICE",
            activeEqProfileId = customEq.id,
            customEqProfiles = listOf(customEq),
            touchSettings = touch,
            automationRules = ProfileAutomationRule.DEFAULTS,
            onboardingState = OnboardingChecklistState(
                completedStepIds = setOf(OnboardingStep.PAIR_OR_DEMO.id),
                isCollapsed = false,
                isDismissed = false,
                fitReminderIntervalDays = 30,
                lastFitTestEpochMs = 555666777L
            ),
            linkStabilityGuardEnabled = true,
            deviceProfiles = listOf(
                DeviceAcousticProfile(
                    normalizedAddress = "AA:BB:CC:11:22:33",
                    deviceName = "Ronin Eclipse Pro",
                    listeningMode = ListeningMode.TRANSPARENCY,
                    ancStrengthPercent = 65,
                    windNoiseReduction = true,
                    eqProfileId = customEq.id,
                    earbudFinish = EarbudFinish.OBSIDIAN_BLACK,
                    bassBoostEnabled = true,
                    bassBoostLevel = 65,
                    virtualizerEnabled = false,
                    virtualizerLevel = 30,
                    spatialAudioEnabled = true,
                    spatialRoomSize = 85,
                    spatialWidth = 70,
                    spatialWarmth = 50
                )
            ),
            bassBoostEnabled = true,
            bassBoostLevel = 70,
            virtualizerEnabled = true,
            virtualizerLevel = 55,
            spatialAudioEnabled = true,
            spatialRoomSize = 80,
            spatialWidth = 75,
            spatialWarmth = 45,
            autoReconnectOnLaunch = true,
            hearingAssistEqSyncEnabled = true
        )

        val sections = payload.sectionSummary()
        assertTrue(sections.contains("Theme & Typography"))
        assertTrue(sections.contains("1 Custom EQ"))
        assertTrue(sections.contains("Touch Controls"))
        assertTrue(sections.contains("Audio & ANC"))
        assertTrue(sections.contains("${ProfileAutomationRule.DEFAULTS.size} Automation Rules"))
        assertTrue(sections.contains("1 Device Profiles"))
        assertTrue(sections.contains("Care & Link Guard"))

        val encoded = FullBackupCodec.encode(payload)
        val decoded = FullBackupCodec.decode(encoded).getOrThrow()
        assertEquals(2, decoded.version)
        assertEquals(AppThemeOption.STUDIO_GOLD, decoded.appTheme)
        assertEquals(true, decoded.bassBoostEnabled)
        assertEquals(70, decoded.bassBoostLevel)
        assertEquals(true, decoded.virtualizerEnabled)
        assertEquals(55, decoded.virtualizerLevel)
        assertEquals(true, decoded.spatialAudioEnabled)
        assertEquals(80, decoded.spatialRoomSize)
        assertEquals(75, decoded.spatialWidth)
        assertEquals(45, decoded.spatialWarmth)
        assertEquals(true, decoded.autoReconnectOnLaunch)
        assertEquals(true, decoded.hearingAssistEqSyncEnabled)
        assertEquals(1, decoded.customEqProfiles.size)
        assertEquals(1, decoded.deviceProfiles.size)
        val dp = decoded.deviceProfiles.first()
        assertEquals(ListeningMode.TRANSPARENCY, dp.listeningMode)
        assertEquals(true, dp.bassBoostEnabled)
        assertEquals(65, dp.bassBoostLevel)
        assertEquals(30, dp.virtualizerLevel)
        assertEquals(true, dp.spatialAudioEnabled)
        assertEquals(85, dp.spatialRoomSize)
        assertEquals(50, dp.spatialWarmth)

        val v1Decoded = FullBackupCodec.decode(
            """[{"name":"Legacy V1","bands":[{"hz":63,"gain":3.0}]}]"""
        ).getOrThrow()
        assertEquals(1, v1Decoded.version)
        assertEquals(1, v1Decoded.customEqProfiles.size)

        assertTrue(FullBackupCodec.decode("   ").isFailure)
    }

    @Test
    fun typographyBuilder_scalesFontSizesWithFontScalePreference() {
        val standard = buildTypography(FontScalePreference.STANDARD)
        val comfortable = buildTypography(FontScalePreference.COMFORTABLE)

        assertTrue(comfortable.bodyMedium.fontSize.value > standard.bodyMedium.fontSize.value)
        assertTrue(comfortable.headlineMedium.fontSize.value > standard.headlineMedium.fontSize.value)
        assertNotNull(standard.displayLarge.fontFamily)
    }
}
