package com.example.domain

import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish

enum class FontScalePreference(val label: String, val multiplier: Float, val summary: String) {
    STANDARD("Standard", 1.0f, "Balanced studio density"),
    COMFORTABLE("Comfortable", 1.1f, "Larger, high-legibility labels and copy")
}

enum class AutomationTriggerType(val label: String) {
    SCHEDULE("Schedule"),
    VOICE_CALL("Voice Call"),
    MEDIA_PLAYBACK("Media Context")
}

data class ProfileAutomationRule(
    val id: String,
    val name: String,
    val description: String,
    val triggerType: AutomationTriggerType,
    val startHour: Int = 8,
    val endHour: Int = 18,
    val targetScene: AudioScene,
    val targetMode: ListeningMode,
    val targetEqId: String,
    val ancStrengthPercent: Int = 85,
    val enabled: Boolean = false
) {
    companion object {
        val DEFAULTS: List<ProfileAutomationRule> = listOf(
            ProfileAutomationRule(
                id = "rule_commute",
                name = "Morning Commute",
                description = "Max ANC & balanced bass during morning transit",
                triggerType = AutomationTriggerType.SCHEDULE,
                startHour = 7,
                endHour = 10,
                targetScene = AudioScene.COMMUTE,
                targetMode = ListeningMode.ANC,
                targetEqId = "mood_chill",
                ancStrengthPercent = 95,
                enabled = false
            ),
            ProfileAutomationRule(
                id = "rule_focus",
                name = "Focus Workday",
                description = "Vocal clarity EQ & steady ANC during deep work",
                triggerType = AutomationTriggerType.SCHEDULE,
                startHour = 10,
                endHour = 17,
                targetScene = AudioScene.FOCUS,
                targetMode = ListeningMode.ANC,
                targetEqId = "mood_focus",
                ancStrengthPercent = 85,
                enabled = false
            ),
            ProfileAutomationRule(
                id = "rule_evening",
                name = "Evening Wind-Down",
                description = "Gentle warm treble roll-off for late listening",
                triggerType = AutomationTriggerType.SCHEDULE,
                startHour = 21,
                endHour = 6,
                targetScene = AudioScene.SLEEP,
                targetMode = ListeningMode.ANC,
                targetEqId = "mood_calm",
                ancStrengthPercent = 70,
                enabled = false
            ),
            ProfileAutomationRule(
                id = "rule_voice_call",
                name = "Voice Call Auto-Clarity",
                description = "Switches to Transparency & vocal EQ during calls",
                triggerType = AutomationTriggerType.VOICE_CALL,
                startHour = 0,
                endHour = 23,
                targetScene = AudioScene.FOCUS,
                targetMode = ListeningMode.TRANSPARENCY,
                targetEqId = "mood_focus",
                ancStrengthPercent = 75,
                enabled = true
            )
        )
    }
}

object AutomationRuleEvaluator {
    fun isHourInWindow(currentHour: Int, startHour: Int, endHour: Int): Boolean {
        val h = currentHour.coerceIn(0, 23)
        val start = startHour.coerceIn(0, 23)
        val end = endHour.coerceIn(0, 23)
        return when {
            start == end -> true
            start < end -> h in start until end
            else -> h >= start || h < end
        }
    }

    fun evaluateActiveRule(
        rules: List<ProfileAutomationRule>,
        currentHour: Int,
        isVoiceCallActive: Boolean,
        isMediaPlaybackActive: Boolean
    ): ProfileAutomationRule? {
        val enabledRules = rules.filter { it.enabled }
        if (enabledRules.isEmpty()) return null

        if (isVoiceCallActive) {
            enabledRules.firstOrNull { it.triggerType == AutomationTriggerType.VOICE_CALL }
                ?.let { return it }
        }

        if (isMediaPlaybackActive) {
            enabledRules.firstOrNull { it.triggerType == AutomationTriggerType.MEDIA_PLAYBACK }
                ?.let { return it }
        }

        return enabledRules.firstOrNull {
            it.triggerType == AutomationTriggerType.SCHEDULE &&
                isHourInWindow(currentHour, it.startHour, it.endHour)
        }
    }
}

enum class OnboardingStep(
    val id: String,
    val title: String,
    val subtitle: String,
    val ctaLabel: String
) {
    PAIR_OR_DEMO(
        id = "step_pair",
        title = "Connect earbuds or Demo",
        subtitle = "Pair Ronin Eclipse via Bluetooth or try Virtual Mode",
        ctaLabel = "Connect"
    ),
    FIT_TEST(
        id = "step_fit",
        title = "Run Ear-Tip Seal Test",
        subtitle = "Verify passive seal for deep bass & -30 dB ANC",
        ctaLabel = "Test Fit"
    ),
    CHANNEL_SWEEP(
        id = "step_sweep",
        title = "Check L/R Balance & Sweep",
        subtitle = "Confirm matched left/right driver loudness",
        ctaLabel = "Check"
    ),
    EQ_CONFIGURED(
        id = "step_eq",
        title = "Pick a 10-Band EQ Curve",
        subtitle = "Tune or select a signature audio preset",
        ctaLabel = "Open EQ"
    ),
    TOUCH_OR_GUARD(
        id = "step_touch",
        title = "Set Touch & Charge Guard",
        subtitle = "Customize stem taps and 80% battery protection",
        ctaLabel = "Customize"
    )
}

data class OnboardingChecklistState(
    val completedStepIds: Set<String> = emptySet(),
    val isCollapsed: Boolean = false,
    val isDismissed: Boolean = false,
    val fitReminderIntervalDays: Int = 14,
    val lastFitTestEpochMs: Long? = null
) {
    val completedCount: Int
        get() = OnboardingStep.entries.count { it.id in completedStepIds }

    val totalCount: Int
        get() = OnboardingStep.entries.size

    val completionFraction: Float
        get() = completedCount.toFloat() / totalCount.toFloat()

    val isAllComplete: Boolean
        get() = completedCount >= totalCount

    fun isStepCompleted(step: OnboardingStep): Boolean = step.id in completedStepIds

    fun isFitReminderDue(nowEpochMs: Long): Boolean {
        if (fitReminderIntervalDays <= 0) return false
        val last = lastFitTestEpochMs ?: return false
        val intervalMs = fitReminderIntervalDays.toLong() * 24L * 60L * 60L * 1000L
        return (nowEpochMs - last) >= intervalMs
    }

    fun daysSinceLastFitTest(nowEpochMs: Long): Int? {
        val last = lastFitTestEpochMs ?: return null
        val diff = (nowEpochMs - last).coerceAtLeast(0L)
        return (diff / (24L * 60L * 60L * 1000L)).toInt()
    }
}

data class AudioCodecInfo(
    val codecName: String = "Standby",
    val sampleRateHz: Int? = null,
    val bitsPerSample: Int? = null,
    val channelMode: String? = null,
    val isHardwareReported: Boolean = false,
    val isDemo: Boolean = false
) {
    fun formatSummary(): String {
        val parts = mutableListOf(codecName)
        if (sampleRateHz != null && sampleRateHz > 0) {
            val khz = if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000} kHz" else "${sampleRateHz / 1000f} kHz"
            parts.add(khz)
        }
        if (bitsPerSample != null && bitsPerSample > 0) {
            parts.add("${bitsPerSample}-bit")
        }
        if (!channelMode.isNullOrBlank()) {
            parts.add(channelMode)
        }
        return parts.joinToString(" • ")
    }
}

enum class LinkStabilityStatus(val label: String) {
    STANDBY("Standby"),
    STABLE("Stable Link"),
    FAIR("Moderate Jitter"),
    UNSTABLE("Weak / At Risk"),
    RECOVERING("Refreshing Link")
}

data class LinkStabilityState(
    val guardEnabled: Boolean = true,
    val status: LinkStabilityStatus = LinkStabilityStatus.STANDBY,
    val dropoutCount: Int = 0,
    val recoveryCount: Int = 0,
    val summary: String = "Link Guard monitors RSSI dips & sudden dropouts"
)

object LinkStabilityEvaluator {
    fun evaluate(
        guardEnabled: Boolean,
        isConnected: Boolean,
        isVirtualDemo: Boolean,
        rssiDbm: Int?,
        dropoutCount: Int,
        recoveryCount: Int,
        isRecovering: Boolean
    ): LinkStabilityState {
        if (!isConnected) {
            return LinkStabilityState(
                guardEnabled = guardEnabled,
                status = LinkStabilityStatus.STANDBY,
                dropoutCount = dropoutCount,
                recoveryCount = recoveryCount,
                summary = if (guardEnabled) {
                    "Armed: auto-recovers weak link or sudden disconnects"
                } else {
                    "Link Stability Guard is paused"
                }
            )
        }
        if (isRecovering) {
            return LinkStabilityState(
                guardEnabled = guardEnabled,
                status = LinkStabilityStatus.RECOVERING,
                dropoutCount = dropoutCount,
                recoveryCount = recoveryCount,
                summary = "Refreshing GATT & A2DP link telemetry…"
            )
        }
        if (isVirtualDemo) {
            return LinkStabilityState(
                guardEnabled = guardEnabled,
                status = LinkStabilityStatus.STABLE,
                dropoutCount = dropoutCount,
                recoveryCount = recoveryCount,
                summary = "Virtual studio link active (guard ${if (guardEnabled) "armed" else "paused"})"
            )
        }
        val status = when {
            rssiDbm != null && rssiDbm < -82 -> LinkStabilityStatus.UNSTABLE
            rssiDbm != null && rssiDbm < -70 -> LinkStabilityStatus.FAIR
            dropoutCount >= 2 -> LinkStabilityStatus.FAIR
            else -> LinkStabilityStatus.STABLE
        }
        val summary = when (status) {
            LinkStabilityStatus.UNSTABLE -> "Weak signal ($rssiDbm dBm) — keep phone closer to avoid cutouts"
            LinkStabilityStatus.FAIR -> "Signal steady with mild interference ($dropoutCount recent drops)"
            LinkStabilityStatus.STABLE -> "Strong RF link • $dropoutCount dropouts recorded"
            LinkStabilityStatus.STANDBY, LinkStabilityStatus.RECOVERING -> ""
        }
        return LinkStabilityState(
            guardEnabled = guardEnabled,
            status = status,
            dropoutCount = dropoutCount,
            recoveryCount = recoveryCount,
            summary = summary
        )
    }
}

data class FullBackupPayload(
    val version: Int = 2,
    val exportedAtEpochMs: Long = System.currentTimeMillis(),
    val appTheme: AppThemeOption? = null,
    val appearanceMode: AppearanceMode? = null,
    val amoledDarkEnabled: Boolean? = null,
    val dynamicColorEnabled: Boolean? = null,
    val highContrastEnabled: Boolean? = null,
    val fontScale: FontScalePreference? = null,
    val darkScheduleEnabled: Boolean? = null,
    val darkScheduleStartHour: Int? = null,
    val darkScheduleEndHour: Int? = null,
    val earbudFinish: EarbudFinish? = null,
    val lowBatteryThreshold: Int? = null,
    val channelBalance: Float? = null,
    val ancStrengthPercent: Int? = null,
    val windNoiseReductionEnabled: Boolean? = null,
    val smartChargeGuardEnabled: Boolean? = null,
    val sleepAutoFadeEnabled: Boolean? = null,
    val gamingModeEnabled: Boolean? = null,
    val callVoicePresetName: String? = null,
    val activeEqProfileId: String? = null,
    val customEqProfiles: List<EqProfile> = emptyList(),
    val touchSettings: DeviceTouchSettings? = null,
    val automationRules: List<ProfileAutomationRule> = emptyList(),
    val onboardingState: OnboardingChecklistState? = null,
    val linkStabilityGuardEnabled: Boolean? = null,
    val deviceProfiles: List<DeviceAcousticProfile> = emptyList(),
    val bassBoostEnabled: Boolean? = null,
    val bassBoostLevel: Int? = null,
    val virtualizerEnabled: Boolean? = null,
    val virtualizerLevel: Int? = null,
    val spatialAudioEnabled: Boolean? = null,
    val spatialRoomSize: Int? = null,
    val spatialWidth: Int? = null,
    val spatialWarmth: Int? = null,
    val autoReconnectOnLaunch: Boolean? = null,
    val hearingAssistEqSyncEnabled: Boolean? = null
) {
    fun sectionSummary(): List<String> {
        val sections = mutableListOf<String>()
        if (appTheme != null || appearanceMode != null || fontScale != null) sections.add("Theme & Typography")
        if (customEqProfiles.isNotEmpty() || activeEqProfileId != null) sections.add("${customEqProfiles.size} Custom EQ")
        if (touchSettings != null) sections.add("Touch Controls")
        if (ancStrengthPercent != null || channelBalance != null || callVoicePresetName != null ||
            bassBoostEnabled != null || virtualizerEnabled != null || spatialAudioEnabled != null
        ) {
            sections.add("Audio & ANC")
        }
        if (automationRules.isNotEmpty()) sections.add("${automationRules.size} Automation Rules")
        if (deviceProfiles.isNotEmpty()) sections.add("${deviceProfiles.size} Device Profiles")
        if (onboardingState != null || linkStabilityGuardEnabled != null || autoReconnectOnLaunch != null) sections.add("Care & Link Guard")
        return sections
    }
}

object FullBackupCodec {
    fun encode(payload: FullBackupPayload): String {
        val root = linkedMapOf<String, Any?>(
            "schema" to "eclipse_companion_backup",
            "version" to 2,
            "exportedAt" to payload.exportedAtEpochMs,
            "appearance" to buildMap<String, Any?> {
                payload.appTheme?.let { put("appTheme", it.name) }
                payload.appearanceMode?.let { put("appearanceMode", it.name) }
                payload.amoledDarkEnabled?.let { put("amoledDark", it) }
                payload.dynamicColorEnabled?.let { put("dynamicColor", it) }
                payload.highContrastEnabled?.let { put("highContrast", it) }
                payload.fontScale?.let { put("fontScale", it.name) }
                payload.darkScheduleEnabled?.let { put("darkScheduleEnabled", it) }
                payload.darkScheduleStartHour?.let { put("darkScheduleStartHour", it) }
                payload.darkScheduleEndHour?.let { put("darkScheduleEndHour", it) }
                payload.earbudFinish?.let { put("earbudFinish", it.name) }
            },
            "audio" to buildMap<String, Any?> {
                payload.lowBatteryThreshold?.let { put("lowBatteryThreshold", it) }
                payload.channelBalance?.let { put("channelBalance", it.toDouble()) }
                payload.ancStrengthPercent?.let { put("ancStrengthPercent", it) }
                payload.windNoiseReductionEnabled?.let { put("windNoiseReduction", it) }
                payload.smartChargeGuardEnabled?.let { put("smartChargeGuard", it) }
                payload.sleepAutoFadeEnabled?.let { put("sleepAutoFade", it) }
                payload.gamingModeEnabled?.let { put("gamingMode", it) }
                payload.callVoicePresetName?.let { put("callVoicePreset", it) }
                payload.activeEqProfileId?.let { put("activeEqProfileId", it) }
                payload.linkStabilityGuardEnabled?.let { put("linkStabilityGuard", it) }
                payload.bassBoostEnabled?.let { put("bassBoostEnabled", it) }
                payload.bassBoostLevel?.let { put("bassBoostLevel", it) }
                payload.virtualizerEnabled?.let { put("virtualizerEnabled", it) }
                payload.virtualizerLevel?.let { put("virtualizerLevel", it) }
                payload.spatialAudioEnabled?.let { put("spatialAudioEnabled", it) }
                payload.spatialRoomSize?.let { put("spatialRoomSize", it) }
                payload.spatialWidth?.let { put("spatialWidth", it) }
                payload.spatialWarmth?.let { put("spatialWarmth", it) }
                payload.autoReconnectOnLaunch?.let { put("autoReconnectOnLaunch", it) }
                payload.hearingAssistEqSyncEnabled?.let { put("hearingAssistEqSync", it) }
            },
            "customEqProfiles" to payload.customEqProfiles.map { p ->
                linkedMapOf(
                    "id" to p.id,
                    "name" to p.name,
                    "createdAt" to p.createdAtEpochMillis,
                    "bands" to p.bands.map { b ->
                        linkedMapOf(
                            "hz" to b.centerHz,
                            "gain" to b.gainDb.toDouble()
                        )
                    }
                )
            }
        )

        payload.touchSettings?.let { ts ->
            root["touchSettings"] = linkedMapOf(
                "left" to linkedMapOf(
                    "oneTap" to ts.leftConfig.oneTap.name,
                    "twoTap" to ts.leftConfig.twoTap.name,
                    "threeTap" to ts.leftConfig.threeTap.name,
                    "tapAndHold" to ts.leftConfig.tapAndHold.name
                ),
                "right" to linkedMapOf(
                    "oneTap" to ts.rightConfig.oneTap.name,
                    "twoTap" to ts.rightConfig.twoTap.name,
                    "threeTap" to ts.rightConfig.threeTap.name,
                    "tapAndHold" to ts.rightConfig.tapAndHold.name
                )
            )
        }

        root["automationRules"] = payload.automationRules.map { r ->
            linkedMapOf(
                "id" to r.id,
                "name" to r.name,
                "description" to r.description,
                "triggerType" to r.triggerType.name,
                "startHour" to r.startHour,
                "endHour" to r.endHour,
                "targetScene" to r.targetScene.name,
                "targetMode" to r.targetMode.name,
                "targetEqId" to r.targetEqId,
                "ancStrengthPercent" to r.ancStrengthPercent,
                "enabled" to r.enabled
            )
        }

        payload.onboardingState?.let { ob ->
            root["onboarding"] = linkedMapOf<String, Any?>(
                "completedSteps" to ob.completedStepIds.toList(),
                "collapsed" to ob.isCollapsed,
                "dismissed" to ob.isDismissed,
                "fitReminderIntervalDays" to ob.fitReminderIntervalDays
            ).apply {
                ob.lastFitTestEpochMs?.let { put("lastFitTestEpochMs", it) }
            }
        }

        if (payload.deviceProfiles.isNotEmpty()) {
            root["deviceProfiles"] = payload.deviceProfiles.map { dp ->
                linkedMapOf(
                    "address" to dp.normalizedAddress,
                    "deviceName" to dp.deviceName,
                    "listeningMode" to dp.listeningMode.name,
                    "ancStrengthPercent" to dp.ancStrengthPercent,
                    "windNoiseReduction" to dp.windNoiseReduction,
                    "eqProfileId" to dp.eqProfileId,
                    "earbudFinish" to dp.earbudFinish.name,
                    "bassBoostEnabled" to dp.bassBoostEnabled,
                    "bassBoostLevel" to dp.bassBoostLevel,
                    "virtualizerEnabled" to dp.virtualizerEnabled,
                    "virtualizerLevel" to dp.virtualizerLevel,
                    "spatialAudioEnabled" to dp.spatialAudioEnabled,
                    "spatialRoomSize" to dp.spatialRoomSize,
                    "spatialWidth" to dp.spatialWidth,
                    "spatialWarmth" to dp.spatialWarmth,
                    "updatedAtEpochMs" to dp.updatedAtEpochMs
                )
            }
        }

        return OfflineJsonWriter.writePretty(root)
    }

    fun decode(rawJson: String): Result<FullBackupPayload> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Backup JSON is empty."))
        }
        return try {
            val parsedRoot = OfflineJsonParser(trimmed).parseRoot()
            // Backward compatibility with v1 EQ-only JSON array exports
            if (parsedRoot is List<*>) {
                val eqList = parseEqArray(parsedRoot)
                return Result.success(FullBackupPayload(version = 1, customEqProfiles = eqList))
            }

            val root = parsedRoot as? Map<*, *>
                ?: return Result.failure(IllegalArgumentException("Backup root must be a JSON object."))
            val version = root.intOrNull("version") ?: 2
            val appearanceObj = root.objOrNull("appearance")
            val audioObj = root.objOrNull("audio")

            val eqProfiles = root.listOrNull("customEqProfiles")?.let { parseEqArray(it) }.orEmpty()

            val touchObj = root.objOrNull("touchSettings")
            val touchSettings = if (touchObj != null) {
                val leftObj = touchObj.objOrNull("left")
                val rightObj = touchObj.objOrNull("right")
                DeviceTouchSettings(
                    leftConfig = EarbudTouchConfig(
                        side = EarbudSide.LEFT,
                        oneTap = parseEnum(leftObj?.strOrNull("oneTap"), TouchAction.NO_ACTION),
                        twoTap = parseEnum(leftObj?.strOrNull("twoTap"), TouchAction.ANC_SWITCHING),
                        threeTap = parseEnum(leftObj?.strOrNull("threeTap"), TouchAction.PREVIOUS_TRACK),
                        tapAndHold = parseEnum(leftObj?.strOrNull("tapAndHold"), TouchAction.VOICE_ASSISTANT)
                    ),
                    rightConfig = EarbudTouchConfig(
                        side = EarbudSide.RIGHT,
                        oneTap = parseEnum(rightObj?.strOrNull("oneTap"), TouchAction.NO_ACTION),
                        twoTap = parseEnum(rightObj?.strOrNull("twoTap"), TouchAction.PLAY_PAUSE),
                        threeTap = parseEnum(rightObj?.strOrNull("threeTap"), TouchAction.NEXT_TRACK),
                        tapAndHold = parseEnum(rightObj?.strOrNull("tapAndHold"), TouchAction.GAMING_MODE)
                    )
                )
            } else {
                null
            }

            val rules = mutableListOf<ProfileAutomationRule>()
            val rulesArray = root.listOrNull("automationRules")
            if (rulesArray != null) {
                for (item in rulesArray) {
                    val rObj = item as? Map<*, *> ?: continue
                    val id = rObj.strOrNull("id")?.trim().orEmpty()
                    val name = rObj.strOrNull("name")?.trim().orEmpty()
                    if (id.isEmpty() || name.isEmpty()) continue
                    rules.add(
                        ProfileAutomationRule(
                            id = id,
                            name = name,
                            description = rObj.strOrNull("description").orEmpty(),
                            triggerType = parseEnum(rObj.strOrNull("triggerType"), AutomationTriggerType.SCHEDULE),
                            startHour = (rObj.intOrNull("startHour") ?: 8).coerceIn(0, 23),
                            endHour = (rObj.intOrNull("endHour") ?: 18).coerceIn(0, 23),
                            targetScene = parseEnum(rObj.strOrNull("targetScene"), AudioScene.FOCUS),
                            targetMode = parseEnum(rObj.strOrNull("targetMode"), ListeningMode.ANC),
                            targetEqId = rObj.strOrNull("targetEqId") ?: "mood_default",
                            ancStrengthPercent = (rObj.intOrNull("ancStrengthPercent") ?: 85).coerceIn(25, 100),
                            enabled = rObj.boolOrNull("enabled") ?: false
                        )
                    )
                }
            }

            val obObj = root.objOrNull("onboarding")
            val onboarding = if (obObj != null) {
                val stepsSet = mutableSetOf<String>()
                obObj.listOrNull("completedSteps")?.forEach { item ->
                    item?.toString()?.takeIf { it.isNotBlank() }?.let { stepsSet.add(it) }
                }
                OnboardingChecklistState(
                    completedStepIds = stepsSet,
                    isCollapsed = obObj.boolOrNull("collapsed") ?: false,
                    isDismissed = obObj.boolOrNull("dismissed") ?: false,
                    fitReminderIntervalDays = (obObj.intOrNull("fitReminderIntervalDays") ?: 14).coerceIn(0, 90),
                    lastFitTestEpochMs = obObj.longOrNull("lastFitTestEpochMs")
                )
            } else {
                null
            }

            val deviceProfilesList = mutableListOf<DeviceAcousticProfile>()
            root.listOrNull("deviceProfiles")?.forEach { item ->
                val dpObj = item as? Map<*, *> ?: return@forEach
                val addr = DeviceAcousticProfile.normalizeAddress(dpObj.strOrNull("address")) ?: return@forEach
                deviceProfilesList.add(
                    DeviceAcousticProfile(
                        normalizedAddress = addr,
                        deviceName = dpObj.strOrNull("deviceName")?.ifBlank { null } ?: "Ronin Eclipse",
                        listeningMode = parseEnum(dpObj.strOrNull("listeningMode"), ListeningMode.ANC),
                        ancStrengthPercent = (dpObj.intOrNull("ancStrengthPercent") ?: 85).coerceIn(25, 100),
                        windNoiseReduction = dpObj.boolOrNull("windNoiseReduction") ?: false,
                        eqProfileId = dpObj.strOrNull("eqProfileId")?.ifBlank { null } ?: "mood_default",
                        earbudFinish = parseEnum(dpObj.strOrNull("earbudFinish"), EarbudFinish.AUTO),
                        bassBoostEnabled = dpObj.boolOrNull("bassBoostEnabled") ?: false,
                        bassBoostLevel = (dpObj.intOrNull("bassBoostLevel") ?: 50).coerceIn(0, 100),
                        virtualizerEnabled = dpObj.boolOrNull("virtualizerEnabled") ?: false,
                        virtualizerLevel = (dpObj.intOrNull("virtualizerLevel") ?: 50).coerceIn(0, 100),
                        spatialAudioEnabled = dpObj.boolOrNull("spatialAudioEnabled") ?: false,
                        spatialRoomSize = (dpObj.intOrNull("spatialRoomSize") ?: 50).coerceIn(10, 100),
                        spatialWidth = (dpObj.intOrNull("spatialWidth") ?: 65).coerceIn(10, 100),
                        spatialWarmth = (dpObj.intOrNull("spatialWarmth") ?: 40).coerceIn(0, 100),
                        updatedAtEpochMs = dpObj.longOrNull("updatedAtEpochMs") ?: System.currentTimeMillis()
                    )
                )
            }

            Result.success(
                FullBackupPayload(
                    version = version,
                    exportedAtEpochMs = root.longOrNull("exportedAt") ?: System.currentTimeMillis(),
                    appTheme = appearanceObj?.strOrNull("appTheme")?.takeIf { it.isNotBlank() }?.let { parseEnumNullable<AppThemeOption>(it) },
                    appearanceMode = appearanceObj?.strOrNull("appearanceMode")?.takeIf { it.isNotBlank() }?.let { parseEnumNullable<AppearanceMode>(it) },
                    amoledDarkEnabled = appearanceObj?.boolOrNull("amoledDark"),
                    dynamicColorEnabled = appearanceObj?.boolOrNull("dynamicColor"),
                    highContrastEnabled = appearanceObj?.boolOrNull("highContrast"),
                    fontScale = appearanceObj?.strOrNull("fontScale")?.takeIf { it.isNotBlank() }?.let { parseEnumNullable<FontScalePreference>(it) },
                    darkScheduleEnabled = appearanceObj?.boolOrNull("darkScheduleEnabled"),
                    darkScheduleStartHour = appearanceObj?.intOrNull("darkScheduleStartHour")?.coerceIn(0, 23),
                    darkScheduleEndHour = appearanceObj?.intOrNull("darkScheduleEndHour")?.coerceIn(0, 23),
                    earbudFinish = appearanceObj?.strOrNull("earbudFinish")?.takeIf { it.isNotBlank() }?.let { parseEnumNullable<EarbudFinish>(it) },
                    lowBatteryThreshold = audioObj?.intOrNull("lowBatteryThreshold")?.coerceIn(5, 50),
                    channelBalance = audioObj?.doubleOrNull("channelBalance")?.toFloat()?.coerceIn(-1f, 1f),
                    ancStrengthPercent = audioObj?.intOrNull("ancStrengthPercent")?.coerceIn(25, 100),
                    windNoiseReductionEnabled = audioObj?.boolOrNull("windNoiseReduction"),
                    smartChargeGuardEnabled = audioObj?.boolOrNull("smartChargeGuard"),
                    sleepAutoFadeEnabled = audioObj?.boolOrNull("sleepAutoFade"),
                    gamingModeEnabled = audioObj?.boolOrNull("gamingMode"),
                    callVoicePresetName = audioObj?.strOrNull("callVoicePreset")?.takeIf { it.isNotBlank() },
                    activeEqProfileId = audioObj?.strOrNull("activeEqProfileId")?.takeIf { it.isNotBlank() },
                    customEqProfiles = eqProfiles,
                    touchSettings = touchSettings,
                    automationRules = rules,
                    onboardingState = onboarding,
                    linkStabilityGuardEnabled = audioObj?.boolOrNull("linkStabilityGuard"),
                    deviceProfiles = deviceProfilesList,
                    bassBoostEnabled = audioObj?.boolOrNull("bassBoostEnabled"),
                    bassBoostLevel = audioObj?.intOrNull("bassBoostLevel")?.coerceIn(0, 100),
                    virtualizerEnabled = audioObj?.boolOrNull("virtualizerEnabled"),
                    virtualizerLevel = audioObj?.intOrNull("virtualizerLevel")?.coerceIn(0, 100),
                    spatialAudioEnabled = audioObj?.boolOrNull("spatialAudioEnabled"),
                    spatialRoomSize = audioObj?.intOrNull("spatialRoomSize")?.coerceIn(10, 100),
                    spatialWidth = audioObj?.intOrNull("spatialWidth")?.coerceIn(10, 100),
                    spatialWarmth = audioObj?.intOrNull("spatialWarmth")?.coerceIn(0, 100),
                    autoReconnectOnLaunch = audioObj?.boolOrNull("autoReconnectOnLaunch"),
                    hearingAssistEqSyncEnabled = audioObj?.boolOrNull("hearingAssistEqSync")
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid backup file: ${e.message ?: "check JSON formatting"}"))
        }
    }

    private fun parseEqArray(array: List<*>): List<EqProfile> {
        val list = mutableListOf<EqProfile>()
        val baseTs = System.currentTimeMillis()
        array.forEachIndexed { i, item ->
            val obj = item as? Map<*, *> ?: return@forEachIndexed
            val name = obj.strOrNull("name")?.trim()?.take(32).orEmpty()
            if (name.isEmpty()) return@forEachIndexed
            val bandsArr = obj.listOrNull("bands") ?: return@forEachIndexed
            if (bandsArr.isEmpty()) return@forEachIndexed
            val bands = mutableListOf<EqBand>()
            for (bandItem in bandsArr) {
                val bObj = bandItem as? Map<*, *> ?: continue
                val hz = bObj.intOrNull("hz") ?: continue
                val rawGain = bObj.doubleOrNull("gain")?.toFloat() ?: continue
                val gain = if (rawGain.isNaN() || rawGain.isInfinite()) 0f else rawGain.coerceIn(-12f, 12f)
                bands.add(EqBand(hz, gain))
            }
            if (bands.isNotEmpty()) {
                val id = obj.strOrNull("id")?.takeIf { it.isNotBlank() } ?: "backup_eq_${baseTs}_$i"
                list.add(
                    EqProfile(
                        id = id,
                        name = name,
                        category = EqPresetCategory.CUSTOM,
                        bands = bands,
                        createdAtEpochMillis = obj.longOrNull("createdAt") ?: baseTs,
                        isUserEditable = true
                    )
                )
            }
        }
        return list
    }

    private fun Map<*, *>.objOrNull(key: String): Map<*, *>? = this[key] as? Map<*, *>
    private fun Map<*, *>.listOrNull(key: String): List<*>? = this[key] as? List<*>
    private fun Map<*, *>.strOrNull(key: String): String? = this[key]?.toString()
    private fun Map<*, *>.boolOrNull(key: String): Boolean? = this[key] as? Boolean
    private fun Map<*, *>.intOrNull(key: String): Int? = (this[key] as? Number)?.toInt()
    private fun Map<*, *>.longOrNull(key: String): Long? = (this[key] as? Number)?.toLong()
    private fun Map<*, *>.doubleOrNull(key: String): Double? = (this[key] as? Number)?.toDouble()

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, default: T): T {
        if (raw.isNullOrBlank()) return default
        return try {
            enumValueOf<T>(raw)
        } catch (_: Exception) {
            default
        }
    }

    private inline fun <reified T : Enum<T>> parseEnumNullable(raw: String): T? {
        return try {
            enumValueOf<T>(raw)
        } catch (_: Exception) {
            null
        }
    }
}
