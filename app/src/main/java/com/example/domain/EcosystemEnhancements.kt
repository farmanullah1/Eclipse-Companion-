package com.example.domain

import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish
import org.json.JSONArray
import org.json.JSONObject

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
    val deviceProfiles: List<DeviceAcousticProfile> = emptyList()
) {
    fun sectionSummary(): List<String> {
        val sections = mutableListOf<String>()
        if (appTheme != null || appearanceMode != null || fontScale != null) sections.add("Theme & Typography")
        if (customEqProfiles.isNotEmpty() || activeEqProfileId != null) sections.add("${customEqProfiles.size} Custom EQ")
        if (touchSettings != null) sections.add("Touch Controls")
        if (ancStrengthPercent != null || channelBalance != null || callVoicePresetName != null) sections.add("Audio & ANC")
        if (automationRules.isNotEmpty()) sections.add("${automationRules.size} Automation Rules")
        if (deviceProfiles.isNotEmpty()) sections.add("${deviceProfiles.size} Device Profiles")
        if (onboardingState != null || linkStabilityGuardEnabled != null) sections.add("Care & Link Guard")
        return sections
    }
}

object FullBackupCodec {
    fun encode(payload: FullBackupPayload): String {
        val root = JSONObject().apply {
            put("schema", "eclipse_companion_backup")
            put("version", 2)
            put("exportedAt", payload.exportedAtEpochMs)

            put("appearance", JSONObject().apply {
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
            })

            put("audio", JSONObject().apply {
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
            })

            val eqArray = JSONArray()
            payload.customEqProfiles.forEach { p ->
                eqArray.put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("createdAt", p.createdAtEpochMillis)
                    val bandsArray = JSONArray()
                    p.bands.forEach { b ->
                        bandsArray.put(JSONObject().apply {
                            put("hz", b.centerHz)
                            put("gain", b.gainDb.toDouble())
                        })
                    }
                    put("bands", bandsArray)
                })
            }
            put("customEqProfiles", eqArray)

            payload.touchSettings?.let { ts ->
                put("touchSettings", JSONObject().apply {
                    put("left", JSONObject().apply {
                        put("oneTap", ts.leftConfig.oneTap.name)
                        put("twoTap", ts.leftConfig.twoTap.name)
                        put("threeTap", ts.leftConfig.threeTap.name)
                        put("tapAndHold", ts.leftConfig.tapAndHold.name)
                    })
                    put("right", JSONObject().apply {
                        put("oneTap", ts.rightConfig.oneTap.name)
                        put("twoTap", ts.rightConfig.twoTap.name)
                        put("threeTap", ts.rightConfig.threeTap.name)
                        put("tapAndHold", ts.rightConfig.tapAndHold.name)
                    })
                })
            }

            val rulesArray = JSONArray()
            payload.automationRules.forEach { r ->
                rulesArray.put(JSONObject().apply {
                    put("id", r.id)
                    put("name", r.name)
                    put("description", r.description)
                    put("triggerType", r.triggerType.name)
                    put("startHour", r.startHour)
                    put("endHour", r.endHour)
                    put("targetScene", r.targetScene.name)
                    put("targetMode", r.targetMode.name)
                    put("targetEqId", r.targetEqId)
                    put("ancStrengthPercent", r.ancStrengthPercent)
                    put("enabled", r.enabled)
                })
            }
            put("automationRules", rulesArray)

            payload.onboardingState?.let { ob ->
                put("onboarding", JSONObject().apply {
                    val stepsArr = JSONArray()
                    ob.completedStepIds.forEach { stepsArr.put(it) }
                    put("completedSteps", stepsArr)
                    put("collapsed", ob.isCollapsed)
                    put("dismissed", ob.isDismissed)
                    put("fitReminderIntervalDays", ob.fitReminderIntervalDays)
                    ob.lastFitTestEpochMs?.let { put("lastFitTestEpochMs", it) }
                })
            }

            if (payload.deviceProfiles.isNotEmpty()) {
                val devArray = JSONArray()
                payload.deviceProfiles.forEach { dp ->
                    devArray.put(JSONObject().apply {
                        put("address", dp.normalizedAddress)
                        put("deviceName", dp.deviceName)
                        put("listeningMode", dp.listeningMode.name)
                        put("ancStrengthPercent", dp.ancStrengthPercent)
                        put("windNoiseReduction", dp.windNoiseReduction)
                        put("eqProfileId", dp.eqProfileId)
                        put("earbudFinish", dp.earbudFinish.name)
                        put("updatedAtEpochMs", dp.updatedAtEpochMs)
                    })
                }
                put("deviceProfiles", devArray)
            }
        }
        return root.toString(2)
    }

    fun decode(rawJson: String): Result<FullBackupPayload> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("Backup JSON is empty."))
        }
        return try {
            // Backward compatibility with v1 EQ-only JSON array exports
            if (trimmed.startsWith("[")) {
                val eqList = parseEqArray(JSONArray(trimmed))
                return Result.success(FullBackupPayload(version = 1, customEqProfiles = eqList))
            }

            val root = JSONObject(trimmed)
            val version = root.optInt("version", 2)
            val appearanceObj = root.optJSONObject("appearance")
            val audioObj = root.optJSONObject("audio")

            val eqProfiles = root.optJSONArray("customEqProfiles")?.let { parseEqArray(it) }.orEmpty()

            val touchObj = root.optJSONObject("touchSettings")
            val touchSettings = if (touchObj != null) {
                val leftObj = touchObj.optJSONObject("left")
                val rightObj = touchObj.optJSONObject("right")
                DeviceTouchSettings(
                    leftConfig = EarbudTouchConfig(
                        side = EarbudSide.LEFT,
                        oneTap = parseEnum(leftObj?.optString("oneTap"), TouchAction.NO_ACTION),
                        twoTap = parseEnum(leftObj?.optString("twoTap"), TouchAction.ANC_SWITCHING),
                        threeTap = parseEnum(leftObj?.optString("threeTap"), TouchAction.PREVIOUS_TRACK),
                        tapAndHold = parseEnum(leftObj?.optString("tapAndHold"), TouchAction.VOICE_ASSISTANT)
                    ),
                    rightConfig = EarbudTouchConfig(
                        side = EarbudSide.RIGHT,
                        oneTap = parseEnum(rightObj?.optString("oneTap"), TouchAction.NO_ACTION),
                        twoTap = parseEnum(rightObj?.optString("twoTap"), TouchAction.PLAY_PAUSE),
                        threeTap = parseEnum(rightObj?.optString("threeTap"), TouchAction.NEXT_TRACK),
                        tapAndHold = parseEnum(rightObj?.optString("tapAndHold"), TouchAction.GAMING_MODE)
                    )
                )
            } else {
                null
            }

            val rules = mutableListOf<ProfileAutomationRule>()
            val rulesArray = root.optJSONArray("automationRules")
            if (rulesArray != null) {
                for (i in 0 until rulesArray.length()) {
                    val rObj = rulesArray.getJSONObject(i)
                    val id = rObj.optString("id").trim()
                    val name = rObj.optString("name").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    rules.add(
                        ProfileAutomationRule(
                            id = id,
                            name = name,
                            description = rObj.optString("description", ""),
                            triggerType = parseEnum(rObj.optString("triggerType"), AutomationTriggerType.SCHEDULE),
                            startHour = rObj.optInt("startHour", 8).coerceIn(0, 23),
                            endHour = rObj.optInt("endHour", 18).coerceIn(0, 23),
                            targetScene = parseEnum(rObj.optString("targetScene"), AudioScene.FOCUS),
                            targetMode = parseEnum(rObj.optString("targetMode"), ListeningMode.ANC),
                            targetEqId = rObj.optString("targetEqId", "mood_default"),
                            ancStrengthPercent = rObj.optInt("ancStrengthPercent", 85).coerceIn(25, 100),
                            enabled = rObj.optBoolean("enabled", false)
                        )
                    )
                }
            }

            val obObj = root.optJSONObject("onboarding")
            val onboarding = if (obObj != null) {
                val stepsSet = mutableSetOf<String>()
                val arr = obObj.optJSONArray("completedSteps")
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let { stepsSet.add(it) }
                    }
                }
                OnboardingChecklistState(
                    completedStepIds = stepsSet,
                    isCollapsed = obObj.optBoolean("collapsed", false),
                    isDismissed = obObj.optBoolean("dismissed", false),
                    fitReminderIntervalDays = obObj.optInt("fitReminderIntervalDays", 14).coerceIn(0, 90),
                    lastFitTestEpochMs = if (obObj.has("lastFitTestEpochMs")) obObj.optLong("lastFitTestEpochMs") else null
                )
            } else {
                null
            }

            val deviceProfilesList = mutableListOf<DeviceAcousticProfile>()
            val devArr = root.optJSONArray("deviceProfiles")
            if (devArr != null) {
                for (i in 0 until devArr.length()) {
                    val dpObj = devArr.optJSONObject(i) ?: continue
                    val addr = DeviceAcousticProfile.normalizeAddress(dpObj.optString("address")) ?: continue
                    deviceProfilesList.add(
                        DeviceAcousticProfile(
                            normalizedAddress = addr,
                            deviceName = dpObj.optString("deviceName", "Ronin Eclipse").ifBlank { "Ronin Eclipse" },
                            listeningMode = parseEnum(dpObj.optString("listeningMode"), ListeningMode.ANC),
                            ancStrengthPercent = dpObj.optInt("ancStrengthPercent", 85).coerceIn(25, 100),
                            windNoiseReduction = dpObj.optBoolean("windNoiseReduction", false),
                            eqProfileId = dpObj.optString("eqProfileId", "mood_default").ifBlank { "mood_default" },
                            earbudFinish = parseEnum(dpObj.optString("earbudFinish"), EarbudFinish.AUTO),
                            updatedAtEpochMs = dpObj.optLong("updatedAtEpochMs", System.currentTimeMillis())
                        )
                    )
                }
            }

            Result.success(
                FullBackupPayload(
                    version = version,
                    exportedAtEpochMs = root.optLong("exportedAt", System.currentTimeMillis()),
                    appTheme = appearanceObj?.optString("appTheme")?.takeIf { it.isNotBlank() }?.let { parseEnumNullable<AppThemeOption>(it) },
                    appearanceMode = appearanceObj?.optString("appearanceMode")?.takeIf { it.isNotBlank() }?.let { parseEnumNullable<AppearanceMode>(it) },
                    amoledDarkEnabled = if (appearanceObj?.has("amoledDark") == true) appearanceObj.optBoolean("amoledDark") else null,
                    dynamicColorEnabled = if (appearanceObj?.has("dynamicColor") == true) appearanceObj.optBoolean("dynamicColor") else null,
                    highContrastEnabled = if (appearanceObj?.has("highContrast") == true) appearanceObj.optBoolean("highContrast") else null,
                    fontScale = appearanceObj?.optString("fontScale")?.takeIf { it.isNotBlank() }?.let { parseEnumNullable<FontScalePreference>(it) },
                    darkScheduleEnabled = if (appearanceObj?.has("darkScheduleEnabled") == true) appearanceObj.optBoolean("darkScheduleEnabled") else null,
                    darkScheduleStartHour = if (appearanceObj?.has("darkScheduleStartHour") == true) appearanceObj.optInt("darkScheduleStartHour").coerceIn(0, 23) else null,
                    darkScheduleEndHour = if (appearanceObj?.has("darkScheduleEndHour") == true) appearanceObj.optInt("darkScheduleEndHour").coerceIn(0, 23) else null,
                    earbudFinish = appearanceObj?.optString("earbudFinish")?.takeIf { it.isNotBlank() }?.let { parseEnumNullable<EarbudFinish>(it) },
                    lowBatteryThreshold = if (audioObj?.has("lowBatteryThreshold") == true) audioObj.optInt("lowBatteryThreshold").coerceIn(5, 50) else null,
                    channelBalance = if (audioObj?.has("channelBalance") == true) audioObj.optDouble("channelBalance").toFloat().coerceIn(-1f, 1f) else null,
                    ancStrengthPercent = if (audioObj?.has("ancStrengthPercent") == true) audioObj.optInt("ancStrengthPercent").coerceIn(25, 100) else null,
                    windNoiseReductionEnabled = if (audioObj?.has("windNoiseReduction") == true) audioObj.optBoolean("windNoiseReduction") else null,
                    smartChargeGuardEnabled = if (audioObj?.has("smartChargeGuard") == true) audioObj.optBoolean("smartChargeGuard") else null,
                    sleepAutoFadeEnabled = if (audioObj?.has("sleepAutoFade") == true) audioObj.optBoolean("sleepAutoFade") else null,
                    gamingModeEnabled = if (audioObj?.has("gamingMode") == true) audioObj.optBoolean("gamingMode") else null,
                    callVoicePresetName = audioObj?.optString("callVoicePreset")?.takeIf { it.isNotBlank() },
                    activeEqProfileId = audioObj?.optString("activeEqProfileId")?.takeIf { it.isNotBlank() },
                    customEqProfiles = eqProfiles,
                    touchSettings = touchSettings,
                    automationRules = rules,
                    onboardingState = onboarding,
                    linkStabilityGuardEnabled = if (audioObj?.has("linkStabilityGuard") == true) audioObj.optBoolean("linkStabilityGuard") else null,
                    deviceProfiles = deviceProfilesList
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid backup file: ${e.message ?: "check JSON formatting"}"))
        }
    }

    private fun parseEqArray(array: JSONArray): List<EqProfile> {
        val list = mutableListOf<EqProfile>()
        val baseTs = System.currentTimeMillis()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val name = obj.optString("name", "").trim().take(32)
            if (name.isEmpty()) continue
            val bandsArr = obj.optJSONArray("bands") ?: continue
            if (bandsArr.length() == 0) continue
            val bands = mutableListOf<EqBand>()
            for (j in 0 until bandsArr.length()) {
                val bObj = bandsArr.getJSONObject(j)
                if (!bObj.has("hz") || !bObj.has("gain")) continue
                val hz = bObj.getInt("hz")
                val gain = bObj.getDouble("gain").toFloat().let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(-12f, 12f) }
                bands.add(EqBand(hz, gain))
            }
            if (bands.isNotEmpty()) {
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: "backup_eq_${baseTs}_$i"
                list.add(
                    EqProfile(
                        id = id,
                        name = name,
                        category = EqPresetCategory.CUSTOM,
                        bands = bands,
                        createdAtEpochMillis = obj.optLong("createdAt", baseTs),
                        isUserEditable = true
                    )
                )
            }
        }
        return list
    }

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
