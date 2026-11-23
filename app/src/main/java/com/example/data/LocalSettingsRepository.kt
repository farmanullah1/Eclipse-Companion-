package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AudioScene
import com.example.domain.AutomationTriggerType
import com.example.domain.DailyDoseAccumulator
import com.example.domain.DailyDoseLedger
import com.example.domain.DeviceAcousticProfile
import com.example.domain.DeviceTouchSettings
import com.example.domain.EarbudSide
import com.example.domain.EarbudTouchConfig
import com.example.domain.EqBand
import com.example.domain.EqPresetCategory
import com.example.domain.EqProfile
import com.example.domain.FontScalePreference
import com.example.domain.FullBackupPayload
import com.example.domain.ListeningMode
import com.example.domain.OnboardingChecklistState
import com.example.domain.OnboardingStep
import com.example.domain.ProfileAutomationRule
import com.example.domain.TouchAction
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import androidx.datastore.preferences.core.longPreferencesKey
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "eclipse_companion_prefs")

class LocalSettingsRepository(private val context: Context) : SettingsRepository {

    private object Keys {
        val PREFERRED_MODE = stringPreferencesKey("pref_listening_mode")
        val DARK_THEME = stringPreferencesKey("pref_dark_theme")
        val LOW_BATTERY_THRESHOLD = intPreferencesKey("pref_low_batt_threshold")
        val LAST_DEVICE_ADDRESS = stringPreferencesKey("pref_last_device_addr")
        val LAST_DEVICE_NAME = stringPreferencesKey("pref_last_device_name")
        val ACTIVE_EQ_ID = stringPreferencesKey("pref_active_eq_id")
        val CUSTOM_EQ_JSON = stringPreferencesKey("pref_custom_eq_json")
        val TOUCH_SETTINGS_JSON = stringPreferencesKey("pref_touch_settings_json")
        val GAMING_MODE = booleanPreferencesKey("pref_gaming_mode")
        val APP_THEME = stringPreferencesKey("pref_app_theme")
        val AMOLED_DARK = booleanPreferencesKey("pref_amoled_dark")
        val DYNAMIC_COLOR = booleanPreferencesKey("pref_dynamic_color")
        val EARBUD_FINISH = stringPreferencesKey("pref_earbud_finish")
        val DARK_SCHEDULE_ENABLED = booleanPreferencesKey("pref_dark_schedule_enabled")
        val DARK_SCHEDULE_START = intPreferencesKey("pref_dark_schedule_start")
        val DARK_SCHEDULE_END = intPreferencesKey("pref_dark_schedule_end")
        val HIGH_CONTRAST = booleanPreferencesKey("pref_high_contrast")
        val FONT_SCALE = stringPreferencesKey("pref_font_scale")
        val QUICK_START_DISMISSED = booleanPreferencesKey("pref_quick_start_dismissed")
        val ONBOARDING_STEPS_JSON = stringPreferencesKey("pref_onboarding_steps_json")
        val ONBOARDING_COLLAPSED = booleanPreferencesKey("pref_onboarding_collapsed")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("pref_onboarding_dismissed")
        val FIT_REMINDER_DAYS = intPreferencesKey("pref_fit_reminder_days")
        val LAST_FIT_TEST_MS = longPreferencesKey("pref_last_fit_test_ms")
        val AUTOMATION_RULES_JSON = stringPreferencesKey("pref_automation_rules_json")
        val LINK_STABILITY_GUARD = booleanPreferencesKey("pref_link_stability_guard")
        val CHANNEL_BALANCE = floatPreferencesKey("pref_channel_balance")
        val CARE_TIMESTAMPS_JSON = stringPreferencesKey("pref_care_timestamps_json")
        val ACTIVE_SCENE_ID = stringPreferencesKey("pref_active_scene_id")
        val ANC_STRENGTH = intPreferencesKey("pref_anc_strength")
        val WIND_REDUCTION = booleanPreferencesKey("pref_wind_reduction")
        val CHARGE_CYCLES = intPreferencesKey("pref_charge_cycles")
        val SMART_CHARGE_GUARD = booleanPreferencesKey("pref_smart_charge_guard")
        val SLEEP_AUTO_FADE = booleanPreferencesKey("pref_sleep_auto_fade")
        val CALL_VOICE_PRESET = stringPreferencesKey("pref_call_voice_preset")
        val DEVICE_PROFILES_JSON = stringPreferencesKey("pref_device_profiles_json")
        val DAILY_DOSE_JSON = stringPreferencesKey("pref_daily_dose_json")
    }

    override val preferredListeningMode: Flow<ListeningMode?> = context.dataStore.data.map { prefs ->
        prefs[Keys.PREFERRED_MODE]?.let { modeStr ->
            try { ListeningMode.valueOf(modeStr) } catch (_: Exception) { null }
        }
    }

    override val darkThemeEnabled: Flow<Boolean?> = context.dataStore.data.map { prefs ->
        when (prefs[Keys.DARK_THEME]) {
            "true" -> true
            "false" -> false
            else -> null
        }
    }

    override val appearanceMode: Flow<AppearanceMode> = context.dataStore.data.map { prefs ->
        when (prefs[Keys.DARK_THEME]) {
            "true" -> AppearanceMode.DARK
            "false" -> AppearanceMode.LIGHT
            else -> AppearanceMode.SYSTEM
        }
    }

    override val appTheme: Flow<AppThemeOption> = context.dataStore.data.map { prefs ->
        val saved = prefs[Keys.APP_THEME]
        if (saved != null) {
            try { AppThemeOption.valueOf(saved) } catch (_: Exception) { AppThemeOption.OBSIDIAN }
        } else {
            AppThemeOption.OBSIDIAN
        }
    }

    override val amoledDarkEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.AMOLED_DARK] ?: false
    }

    override val dynamicColorEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DYNAMIC_COLOR] ?: false
    }

    override val earbudFinish: Flow<EarbudFinish> = context.dataStore.data.map { prefs ->
        val saved = prefs[Keys.EARBUD_FINISH]
        if (saved != null) {
            try { EarbudFinish.valueOf(saved) } catch (_: Exception) { EarbudFinish.AUTO }
        } else {
            EarbudFinish.AUTO
        }
    }

    override val darkScheduleEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_SCHEDULE_ENABLED] ?: false
    }

    override val darkScheduleStartHour: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[Keys.DARK_SCHEDULE_START] ?: 20).coerceIn(0, 23)
    }

    override val darkScheduleEndHour: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[Keys.DARK_SCHEDULE_END] ?: 7).coerceIn(0, 23)
    }

    override val highContrastEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HIGH_CONTRAST] ?: false
    }

    override val fontScalePreference: Flow<FontScalePreference> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.FONT_SCALE]
        if (raw != null) {
            try { FontScalePreference.valueOf(raw) } catch (_: Exception) { FontScalePreference.STANDARD }
        } else {
            FontScalePreference.STANDARD
        }
    }

    override val quickStartDismissed: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.QUICK_START_DISMISSED] ?: false
    }

    override val onboardingState: Flow<OnboardingChecklistState> = context.dataStore.data.map { prefs ->
        val rawSteps = prefs[Keys.ONBOARDING_STEPS_JSON]
        val steps = if (!rawSteps.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawSteps)
                buildSet {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            } catch (_: Exception) {
                emptySet()
            }
        } else {
            emptySet()
        }
        OnboardingChecklistState(
            completedStepIds = steps,
            isCollapsed = prefs[Keys.ONBOARDING_COLLAPSED] ?: false,
            isDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: (prefs[Keys.QUICK_START_DISMISSED] ?: false),
            fitReminderIntervalDays = (prefs[Keys.FIT_REMINDER_DAYS] ?: 14).coerceIn(0, 90),
            lastFitTestEpochMs = prefs[Keys.LAST_FIT_TEST_MS]
        )
    }

    override val automationRules: Flow<List<ProfileAutomationRule>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.AUTOMATION_RULES_JSON]
        if (!raw.isNullOrBlank()) {
            deserializeAutomationRules(raw)
        } else {
            ProfileAutomationRule.DEFAULTS
        }
    }

    override val linkStabilityGuardEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.LINK_STABILITY_GUARD] ?: true
    }

    override val channelBalance: Flow<Float> = context.dataStore.data.map { prefs ->
        (prefs[Keys.CHANNEL_BALANCE] ?: 0.0f).coerceIn(-1.0f, 1.0f)
    }

    override val careTaskTimestamps: Flow<Map<String, Long>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.CARE_TIMESTAMPS_JSON]
        if (raw.isNullOrBlank()) {
            emptyMap()
        } else {
            try {
                val obj = JSONObject(raw)
                val map = mutableMapOf<String, Long>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = obj.optLong(k, 0L)
                }
                map
            } catch (_: Exception) {
                emptyMap()
            }
        }
    }

    override val activeAudioSceneId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_SCENE_ID]
    }

    override val lowBatteryWarningThreshold: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[Keys.LOW_BATTERY_THRESHOLD] ?: 20
    }

    override val lastConnectedDeviceAddress: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_DEVICE_ADDRESS]
    }

    override val lastConnectedDeviceName: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.LAST_DEVICE_NAME]
    }

    override val activeEqProfileId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_EQ_ID] ?: "mood_default"
    }

    override val savedEqProfiles: Flow<List<EqProfile>> = context.dataStore.data.map { prefs ->
        val customJson = prefs[Keys.CUSTOM_EQ_JSON]
        val customProfiles = if (!customJson.isNullOrBlank()) {
            deserializeCustomEqProfiles(customJson)
        } else {
            EqProfile.DEFAULT_CUSTOM_PRESETS
        }
        EqProfile.OFFICIAL_MOOD_PRESETS + EqProfile.OFFICIAL_ARTIST_PRESETS + customProfiles
    }

    override val savedTouchSettings: Flow<DeviceTouchSettings> = context.dataStore.data.map { prefs ->
        val json = prefs[Keys.TOUCH_SETTINGS_JSON]
        if (!json.isNullOrBlank()) {
            deserializeTouchSettings(json)
        } else {
            DeviceTouchSettings()
        }
    }

    override val gamingModeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.GAMING_MODE] ?: false
    }

    override val ancStrengthPercent: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[Keys.ANC_STRENGTH] ?: 85).coerceIn(25, 100)
    }

    override val windNoiseReductionEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.WIND_REDUCTION] ?: false
    }

    override val chargeCycleCount: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[Keys.CHARGE_CYCLES] ?: 14).coerceAtLeast(0)
    }

    override val smartChargeGuardEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SMART_CHARGE_GUARD] ?: true
    }

    override val sleepAutoFadeEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SLEEP_AUTO_FADE] ?: true
    }

    override val callVoicePresetName: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.CALL_VOICE_PRESET] ?: com.example.domain.CallVoicePreset.CRISP_VOICE.name
    }

    override val deviceProfiles: Flow<Map<String, DeviceAcousticProfile>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.DEVICE_PROFILES_JSON]
        if (!raw.isNullOrBlank()) deserializeDeviceProfiles(raw) else emptyMap()
    }

    override val dailyDoseLedger: Flow<DailyDoseLedger> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.DAILY_DOSE_JSON]
        val today = DailyDoseAccumulator.currentEpochDay()
        val parsed = if (!raw.isNullOrBlank()) deserializeDailyDoseLedger(raw) else null
        if (parsed != null && parsed.epochDay == today) {
            parsed
        } else {
            DailyDoseLedger(
                epochDay = today,
                accumulatedDosePercent = 0f,
                listeningSeconds = 0,
                peakEstimatedDba = 42,
                lastUpdatedEpochMs = System.currentTimeMillis()
            )
        }
    }

    override suspend fun setPreferredListeningMode(mode: ListeningMode?) {
        context.dataStore.edit { prefs ->
            if (mode != null) prefs[Keys.PREFERRED_MODE] = mode.name
            else prefs.remove(Keys.PREFERRED_MODE)
        }
    }

    override suspend fun setDarkThemeEnabled(enabled: Boolean?) {
        context.dataStore.edit { prefs ->
            if (enabled != null) prefs[Keys.DARK_THEME] = enabled.toString()
            else prefs.remove(Keys.DARK_THEME)
        }
    }

    override suspend fun setAppearanceMode(mode: AppearanceMode) {
        val mapped = when (mode) {
            AppearanceMode.SYSTEM -> null
            AppearanceMode.LIGHT -> false
            AppearanceMode.DARK -> true
        }
        setDarkThemeEnabled(mapped)
    }

    override suspend fun setAppTheme(theme: AppThemeOption) {
        context.dataStore.edit { prefs ->
            prefs[Keys.APP_THEME] = theme.name
        }
    }

    override suspend fun setAmoledDarkEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AMOLED_DARK] = enabled
        }
    }

    override suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR] = enabled
        }
    }

    override suspend fun setEarbudFinish(finish: EarbudFinish) {
        context.dataStore.edit { prefs ->
            prefs[Keys.EARBUD_FINISH] = finish.name
        }
    }

    override suspend fun setDarkScheduleEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_SCHEDULE_ENABLED] = enabled
        }
    }

    override suspend fun setDarkScheduleHours(startHour: Int, endHour: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_SCHEDULE_START] = startHour.coerceIn(0, 23)
            prefs[Keys.DARK_SCHEDULE_END] = endHour.coerceIn(0, 23)
        }
    }

    override suspend fun setHighContrastEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIGH_CONTRAST] = enabled
        }
    }

    override suspend fun setFontScalePreference(scale: FontScalePreference) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FONT_SCALE] = scale.name
        }
    }

    override suspend fun setQuickStartDismissed(dismissed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUICK_START_DISMISSED] = dismissed
            prefs[Keys.ONBOARDING_DISMISSED] = dismissed
        }
    }

    override suspend fun markOnboardingStepCompleted(step: OnboardingStep) {
        context.dataStore.edit { prefs ->
            val currentRaw = prefs[Keys.ONBOARDING_STEPS_JSON]
            val set = mutableSetOf<String>()
            if (!currentRaw.isNullOrBlank()) {
                try {
                    val arr = JSONArray(currentRaw)
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let { set.add(it) }
                    }
                } catch (_: Exception) {}
            }
            set.add(step.id)
            val outArr = JSONArray()
            set.forEach { outArr.put(it) }
            prefs[Keys.ONBOARDING_STEPS_JSON] = outArr.toString()
        }
    }

    override suspend fun setOnboardingCollapsed(collapsed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COLLAPSED] = collapsed
        }
    }

    override suspend fun setOnboardingDismissed(dismissed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DISMISSED] = dismissed
            prefs[Keys.QUICK_START_DISMISSED] = dismissed
        }
    }

    override suspend fun resetOnboardingChecklist() {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DISMISSED] = false
            prefs[Keys.QUICK_START_DISMISSED] = false
            prefs[Keys.ONBOARDING_COLLAPSED] = false
        }
    }

    override suspend fun setFitReminderIntervalDays(days: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FIT_REMINDER_DAYS] = days.coerceIn(0, 90)
        }
    }

    override suspend fun recordFitTestTimestamp(epochMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_FIT_TEST_MS] = epochMs
        }
    }

    override suspend fun saveAutomationRules(rules: List<ProfileAutomationRule>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTOMATION_RULES_JSON] = serializeAutomationRules(rules)
        }
    }

    override suspend fun setLinkStabilityGuardEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LINK_STABILITY_GUARD] = enabled
        }
    }

    override suspend fun setChannelBalance(balance: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHANNEL_BALANCE] = balance.coerceIn(-1.0f, 1.0f)
        }
    }

    override suspend fun markCareTaskCompleted(taskId: String, timestampMillis: Long) {
        context.dataStore.edit { prefs ->
            val currentJson = prefs[Keys.CARE_TIMESTAMPS_JSON]
            val obj = if (!currentJson.isNullOrBlank()) {
                try { JSONObject(currentJson) } catch (_: Exception) { JSONObject() }
            } else {
                JSONObject()
            }
            obj.put(taskId, timestampMillis)
            prefs[Keys.CARE_TIMESTAMPS_JSON] = obj.toString()
        }
    }

    override suspend fun setActiveAudioSceneId(sceneId: String?) {
        context.dataStore.edit { prefs ->
            if (sceneId != null) prefs[Keys.ACTIVE_SCENE_ID] = sceneId
            else prefs.remove(Keys.ACTIVE_SCENE_ID)
        }
    }

    override suspend fun setLowBatteryWarningThreshold(threshold: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LOW_BATTERY_THRESHOLD] = threshold.coerceIn(5, 50)
        }
    }

    override suspend fun setLastConnectedDevice(address: String?, name: String?) {
        context.dataStore.edit { prefs ->
            if (address != null) prefs[Keys.LAST_DEVICE_ADDRESS] = address else prefs.remove(Keys.LAST_DEVICE_ADDRESS)
            if (name != null) prefs[Keys.LAST_DEVICE_NAME] = name else prefs.remove(Keys.LAST_DEVICE_NAME)
        }
    }

    override suspend fun saveEqProfile(profile: EqProfile) {
        context.dataStore.edit { prefs ->
            val currentJson = prefs[Keys.CUSTOM_EQ_JSON]
            val currentList = if (!currentJson.isNullOrBlank()) deserializeCustomEqProfiles(currentJson) else EqProfile.DEFAULT_CUSTOM_PRESETS
            val updated = currentList.filter { it.id != profile.id } + profile
            prefs[Keys.CUSTOM_EQ_JSON] = serializeCustomEqProfiles(updated)
            prefs[Keys.ACTIVE_EQ_ID] = profile.id
        }
    }

    override suspend fun renameEqProfile(id: String, newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) return
        context.dataStore.edit { prefs ->
            val currentJson = prefs[Keys.CUSTOM_EQ_JSON]
            val currentList = if (!currentJson.isNullOrBlank()) deserializeCustomEqProfiles(currentJson) else EqProfile.DEFAULT_CUSTOM_PRESETS
            val updated = currentList.map { profile ->
                if (profile.id == id && profile.isUserEditable) profile.copy(name = cleaned) else profile
            }
            prefs[Keys.CUSTOM_EQ_JSON] = serializeCustomEqProfiles(updated)
        }
    }

    override suspend fun setActiveEqProfileId(id: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_EQ_ID] = id
        }
    }

    override suspend fun deleteEqProfile(id: String) {
        context.dataStore.edit { prefs ->
            val currentJson = prefs[Keys.CUSTOM_EQ_JSON]
            val currentList = if (!currentJson.isNullOrBlank()) deserializeCustomEqProfiles(currentJson) else EqProfile.DEFAULT_CUSTOM_PRESETS
            val updated = currentList.filter { it.id != id }
            prefs[Keys.CUSTOM_EQ_JSON] = serializeCustomEqProfiles(updated)
            if (prefs[Keys.ACTIVE_EQ_ID] == id) {
                prefs[Keys.ACTIVE_EQ_ID] = "mood_default"
            }
        }
    }

    override suspend fun saveTouchSettings(settings: DeviceTouchSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.TOUCH_SETTINGS_JSON] = serializeTouchSettings(settings)
        }
    }

    override suspend fun setGamingMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GAMING_MODE] = enabled
        }
    }

    override suspend fun setAncStrengthPercent(strength: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ANC_STRENGTH] = strength.coerceIn(25, 100)
        }
    }

    override suspend fun setWindNoiseReductionEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WIND_REDUCTION] = enabled
        }
    }

    override suspend fun incrementChargeCycleCount(delta: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.CHARGE_CYCLES] ?: 14
            prefs[Keys.CHARGE_CYCLES] = (current + delta).coerceAtLeast(0)
        }
    }

    override suspend fun setSmartChargeGuardEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SMART_CHARGE_GUARD] = enabled
        }
    }

    override suspend fun setSleepAutoFadeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SLEEP_AUTO_FADE] = enabled
        }
    }

    override suspend fun setCallVoicePresetName(presetName: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CALL_VOICE_PRESET] = presetName
        }
    }

    override suspend fun saveDeviceProfile(profile: DeviceAcousticProfile) {
        val normKey = DeviceAcousticProfile.normalizeAddress(profile.normalizedAddress) ?: return
        context.dataStore.edit { prefs ->
            val currentMap = prefs[Keys.DEVICE_PROFILES_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let { deserializeDeviceProfiles(it) }
                ?.toMutableMap()
                ?: mutableMapOf()
            currentMap[normKey] = profile.copy(
                normalizedAddress = normKey,
                ancStrengthPercent = profile.ancStrengthPercent.coerceIn(25, 100)
            )
            prefs[Keys.DEVICE_PROFILES_JSON] = serializeDeviceProfiles(currentMap)
        }
    }

    override suspend fun getDeviceProfile(address: String): DeviceAcousticProfile? {
        val normKey = DeviceAcousticProfile.normalizeAddress(address) ?: return null
        val prefs = context.dataStore.data.first()
        val raw = prefs[Keys.DEVICE_PROFILES_JSON] ?: return null
        return deserializeDeviceProfiles(raw)[normKey]
    }

    override suspend fun updateDailyDoseLedger(ledger: DailyDoseLedger) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DAILY_DOSE_JSON] = JSONObject().apply {
                put("epochDay", ledger.epochDay)
                put("dosePercent", ledger.accumulatedDosePercent.coerceIn(0f, DailyDoseAccumulator.MAX_DOSE_PERCENT).toDouble())
                put("listeningSeconds", ledger.listeningSeconds.coerceAtLeast(0))
                put("peakDba", ledger.peakEstimatedDba.coerceIn(42, 95))
                put("updatedAtMs", ledger.lastUpdatedEpochMs)
            }.toString()
        }
    }

    override suspend fun exportFullBackupSnapshot(): FullBackupPayload {
        val prefs = context.dataStore.data.first()
        val customJson = prefs[Keys.CUSTOM_EQ_JSON]
        val customEq = if (!customJson.isNullOrBlank()) {
            deserializeCustomEqProfiles(customJson)
        } else {
            EqProfile.DEFAULT_CUSTOM_PRESETS
        }
        val touchJson = prefs[Keys.TOUCH_SETTINGS_JSON]
        val touch = if (!touchJson.isNullOrBlank()) {
            deserializeTouchSettings(touchJson)
        } else {
            DeviceTouchSettings()
        }
        val rulesJson = prefs[Keys.AUTOMATION_RULES_JSON]
        val rules = if (!rulesJson.isNullOrBlank()) {
            deserializeAutomationRules(rulesJson)
        } else {
            ProfileAutomationRule.DEFAULTS
        }
        val stepsSet = mutableSetOf<String>()
        val rawSteps = prefs[Keys.ONBOARDING_STEPS_JSON]
        if (!rawSteps.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawSteps)
                for (i in 0 until arr.length()) {
                    arr.optString(i).takeIf { it.isNotBlank() }?.let { stepsSet.add(it) }
                }
            } catch (_: Exception) {}
        }

        return FullBackupPayload(
            version = 2,
            exportedAtEpochMs = System.currentTimeMillis(),
            appTheme = prefs[Keys.APP_THEME]?.let { try { AppThemeOption.valueOf(it) } catch (_: Exception) { null } } ?: AppThemeOption.OBSIDIAN,
            appearanceMode = when (prefs[Keys.DARK_THEME]) {
                "true" -> AppearanceMode.DARK
                "false" -> AppearanceMode.LIGHT
                else -> AppearanceMode.SYSTEM
            },
            amoledDarkEnabled = prefs[Keys.AMOLED_DARK] ?: false,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: false,
            highContrastEnabled = prefs[Keys.HIGH_CONTRAST] ?: false,
            fontScale = prefs[Keys.FONT_SCALE]?.let { try { FontScalePreference.valueOf(it) } catch (_: Exception) { null } } ?: FontScalePreference.STANDARD,
            darkScheduleEnabled = prefs[Keys.DARK_SCHEDULE_ENABLED] ?: false,
            darkScheduleStartHour = (prefs[Keys.DARK_SCHEDULE_START] ?: 20).coerceIn(0, 23),
            darkScheduleEndHour = (prefs[Keys.DARK_SCHEDULE_END] ?: 7).coerceIn(0, 23),
            earbudFinish = prefs[Keys.EARBUD_FINISH]?.let { try { EarbudFinish.valueOf(it) } catch (_: Exception) { null } } ?: EarbudFinish.AUTO,
            lowBatteryThreshold = prefs[Keys.LOW_BATTERY_THRESHOLD] ?: 20,
            channelBalance = (prefs[Keys.CHANNEL_BALANCE] ?: 0f).coerceIn(-1f, 1f),
            ancStrengthPercent = (prefs[Keys.ANC_STRENGTH] ?: 85).coerceIn(25, 100),
            windNoiseReductionEnabled = prefs[Keys.WIND_REDUCTION] ?: false,
            smartChargeGuardEnabled = prefs[Keys.SMART_CHARGE_GUARD] ?: true,
            sleepAutoFadeEnabled = prefs[Keys.SLEEP_AUTO_FADE] ?: true,
            gamingModeEnabled = prefs[Keys.GAMING_MODE] ?: false,
            callVoicePresetName = prefs[Keys.CALL_VOICE_PRESET] ?: com.example.domain.CallVoicePreset.CRISP_VOICE.name,
            activeEqProfileId = prefs[Keys.ACTIVE_EQ_ID] ?: "mood_default",
            customEqProfiles = customEq,
            touchSettings = touch,
            automationRules = rules,
            onboardingState = OnboardingChecklistState(
                completedStepIds = stepsSet,
                isCollapsed = prefs[Keys.ONBOARDING_COLLAPSED] ?: false,
                isDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false,
                fitReminderIntervalDays = (prefs[Keys.FIT_REMINDER_DAYS] ?: 14).coerceIn(0, 90),
                lastFitTestEpochMs = prefs[Keys.LAST_FIT_TEST_MS]
            ),
            linkStabilityGuardEnabled = prefs[Keys.LINK_STABILITY_GUARD] ?: true,
            deviceProfiles = prefs[Keys.DEVICE_PROFILES_JSON]
                ?.takeIf { it.isNotBlank() }
                ?.let { deserializeDeviceProfiles(it).values.toList() }
                ?: emptyList()
        )
    }

    override suspend fun applyFullBackup(payload: FullBackupPayload) {
        context.dataStore.edit { prefs ->
            payload.appTheme?.let { prefs[Keys.APP_THEME] = it.name }
            payload.appearanceMode?.let { mode ->
                when (mode) {
                    AppearanceMode.SYSTEM -> prefs.remove(Keys.DARK_THEME)
                    AppearanceMode.LIGHT -> prefs[Keys.DARK_THEME] = "false"
                    AppearanceMode.DARK -> prefs[Keys.DARK_THEME] = "true"
                }
            }
            payload.amoledDarkEnabled?.let { prefs[Keys.AMOLED_DARK] = it }
            payload.dynamicColorEnabled?.let { prefs[Keys.DYNAMIC_COLOR] = it }
            payload.highContrastEnabled?.let { prefs[Keys.HIGH_CONTRAST] = it }
            payload.fontScale?.let { prefs[Keys.FONT_SCALE] = it.name }
            payload.darkScheduleEnabled?.let { prefs[Keys.DARK_SCHEDULE_ENABLED] = it }
            payload.darkScheduleStartHour?.let { prefs[Keys.DARK_SCHEDULE_START] = it.coerceIn(0, 23) }
            payload.darkScheduleEndHour?.let { prefs[Keys.DARK_SCHEDULE_END] = it.coerceIn(0, 23) }
            payload.earbudFinish?.let { prefs[Keys.EARBUD_FINISH] = it.name }
            payload.lowBatteryThreshold?.let { prefs[Keys.LOW_BATTERY_THRESHOLD] = it.coerceIn(5, 50) }
            payload.channelBalance?.let { prefs[Keys.CHANNEL_BALANCE] = it.coerceIn(-1f, 1f) }
            payload.ancStrengthPercent?.let { prefs[Keys.ANC_STRENGTH] = it.coerceIn(25, 100) }
            payload.windNoiseReductionEnabled?.let { prefs[Keys.WIND_REDUCTION] = it }
            payload.smartChargeGuardEnabled?.let { prefs[Keys.SMART_CHARGE_GUARD] = it }
            payload.sleepAutoFadeEnabled?.let { prefs[Keys.SLEEP_AUTO_FADE] = it }
            payload.gamingModeEnabled?.let { prefs[Keys.GAMING_MODE] = it }
            payload.callVoicePresetName?.let { prefs[Keys.CALL_VOICE_PRESET] = it }
            payload.activeEqProfileId?.let { prefs[Keys.ACTIVE_EQ_ID] = it }
            payload.linkStabilityGuardEnabled?.let { prefs[Keys.LINK_STABILITY_GUARD] = it }

            if (payload.customEqProfiles.isNotEmpty()) {
                val existingJson = prefs[Keys.CUSTOM_EQ_JSON]
                val existing = if (!existingJson.isNullOrBlank()) deserializeCustomEqProfiles(existingJson) else EqProfile.DEFAULT_CUSTOM_PRESETS
                val merged = (existing.filter { old -> payload.customEqProfiles.none { it.id == old.id } } + payload.customEqProfiles)
                prefs[Keys.CUSTOM_EQ_JSON] = serializeCustomEqProfiles(merged)
            }
            payload.touchSettings?.let { prefs[Keys.TOUCH_SETTINGS_JSON] = serializeTouchSettings(it) }
            if (payload.automationRules.isNotEmpty()) {
                prefs[Keys.AUTOMATION_RULES_JSON] = serializeAutomationRules(payload.automationRules)
            }
            payload.onboardingState?.let { ob ->
                val arr = JSONArray()
                ob.completedStepIds.forEach { arr.put(it) }
                prefs[Keys.ONBOARDING_STEPS_JSON] = arr.toString()
                prefs[Keys.ONBOARDING_COLLAPSED] = ob.isCollapsed
                prefs[Keys.ONBOARDING_DISMISSED] = ob.isDismissed
                prefs[Keys.QUICK_START_DISMISSED] = ob.isDismissed
                prefs[Keys.FIT_REMINDER_DAYS] = ob.fitReminderIntervalDays.coerceIn(0, 90)
                ob.lastFitTestEpochMs?.let { prefs[Keys.LAST_FIT_TEST_MS] = it }
            }
            if (payload.deviceProfiles.isNotEmpty()) {
                val existingMap = prefs[Keys.DEVICE_PROFILES_JSON]
                    ?.takeIf { it.isNotBlank() }
                    ?.let { deserializeDeviceProfiles(it) }
                    ?.toMutableMap()
                    ?: mutableMapOf()
                payload.deviceProfiles.forEach { dp ->
                    val norm = DeviceAcousticProfile.normalizeAddress(dp.normalizedAddress)
                    if (norm != null) {
                        existingMap[norm] = dp.copy(normalizedAddress = norm)
                    }
                }
                prefs[Keys.DEVICE_PROFILES_JSON] = serializeDeviceProfiles(existingMap)
            }
        }
    }

    override suspend fun clearLocalData() {
        context.dataStore.edit { it.clear() }
    }

    private fun serializeCustomEqProfiles(profiles: List<EqProfile>): String {
        val array = JSONArray()
        for (p in profiles) {
            val obj = JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("category", p.category.name)
                put("createdAt", p.createdAtEpochMillis)
                val bandsArray = JSONArray()
                for (b in p.bands) {
                    bandsArray.put(JSONObject().apply {
                        put("hz", b.centerHz)
                        put("gain", b.gainDb.toDouble())
                    })
                }
                put("bands", bandsArray)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun deserializeCustomEqProfiles(json: String): List<EqProfile> {
        return try {
            val array = JSONArray(json)
            val list = mutableListOf<EqProfile>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.getString("id")
                val name = obj.getString("name")
                val cat = EqPresetCategory.CUSTOM
                val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                val bandsArray = obj.getJSONArray("bands")
                val bands = mutableListOf<EqBand>()
                for (j in 0 until bandsArray.length()) {
                    val bObj = bandsArray.getJSONObject(j)
                    val hz = bObj.getInt("hz")
                    val gain = bObj.getDouble("gain").toFloat()
                    bands.add(EqBand(hz, gain))
                }
                list.add(EqProfile(id, name, cat, bands, createdAt, isUserEditable = true))
            }
            list
        } catch (_: Exception) {
            EqProfile.DEFAULT_CUSTOM_PRESETS
        }
    }

    private fun serializeTouchSettings(settings: DeviceTouchSettings): String {
        return JSONObject().apply {
            put("left", JSONObject().apply {
                put("oneTap", settings.leftConfig.oneTap.name)
                put("twoTap", settings.leftConfig.twoTap.name)
                put("threeTap", settings.leftConfig.threeTap.name)
                put("tapAndHold", settings.leftConfig.tapAndHold.name)
            })
            put("right", JSONObject().apply {
                put("oneTap", settings.rightConfig.oneTap.name)
                put("twoTap", settings.rightConfig.twoTap.name)
                put("threeTap", settings.rightConfig.threeTap.name)
                put("tapAndHold", settings.rightConfig.tapAndHold.name)
            })
            put("applied", settings.isAppliedToEarbuds)
            put("appliedAt", settings.lastAppliedTimestamp ?: 0L)
        }.toString()
    }

    private fun deserializeTouchSettings(json: String): DeviceTouchSettings {
        return try {
            val root = JSONObject(json)
            val leftObj = root.optJSONObject("left")
            val rightObj = root.optJSONObject("right")

            fun parseAction(obj: JSONObject?, key: String, default: TouchAction): TouchAction {
                val name = obj?.optString(key) ?: return default
                return try { TouchAction.valueOf(name) } catch (_: Exception) { default }
            }

            val left = EarbudTouchConfig(
                side = EarbudSide.LEFT,
                oneTap = parseAction(leftObj, "oneTap", TouchAction.NO_ACTION),
                twoTap = parseAction(leftObj, "twoTap", TouchAction.ANC_SWITCHING),
                threeTap = parseAction(leftObj, "threeTap", TouchAction.PREVIOUS_TRACK),
                tapAndHold = parseAction(leftObj, "tapAndHold", TouchAction.VOICE_ASSISTANT)
            )

            val right = EarbudTouchConfig(
                side = EarbudSide.RIGHT,
                oneTap = parseAction(rightObj, "oneTap", TouchAction.NO_ACTION),
                twoTap = parseAction(rightObj, "twoTap", TouchAction.PLAY_PAUSE),
                threeTap = parseAction(rightObj, "threeTap", TouchAction.NEXT_TRACK),
                tapAndHold = parseAction(rightObj, "tapAndHold", TouchAction.GAMING_MODE)
            )

            DeviceTouchSettings(
                leftConfig = left,
                rightConfig = right,
                isAppliedToEarbuds = root.optBoolean("applied", false),
                lastAppliedTimestamp = root.optLong("appliedAt").takeIf { it > 0 }
            )
        } catch (_: Exception) {
            DeviceTouchSettings()
        }
    }

    private fun serializeAutomationRules(rules: List<ProfileAutomationRule>): String {
        val array = JSONArray()
        for (r in rules) {
            array.put(JSONObject().apply {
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
        return array.toString()
    }

    private fun deserializeAutomationRules(json: String): List<ProfileAutomationRule> {
        return try {
            val array = JSONArray(json)
            val list = mutableListOf<ProfileAutomationRule>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val id = obj.optString("id").trim()
                val name = obj.optString("name").trim()
                if (id.isEmpty() || name.isEmpty()) continue
                val trigger = try {
                    AutomationTriggerType.valueOf(obj.optString("triggerType"))
                } catch (_: Exception) {
                    AutomationTriggerType.SCHEDULE
                }
                val scene = try {
                    AudioScene.valueOf(obj.optString("targetScene"))
                } catch (_: Exception) {
                    AudioScene.FOCUS
                }
                val mode = try {
                    ListeningMode.valueOf(obj.optString("targetMode"))
                } catch (_: Exception) {
                    ListeningMode.ANC
                }
                list.add(
                    ProfileAutomationRule(
                        id = id,
                        name = name,
                        description = obj.optString("description", ""),
                        triggerType = trigger,
                        startHour = obj.optInt("startHour", 8).coerceIn(0, 23),
                        endHour = obj.optInt("endHour", 18).coerceIn(0, 23),
                        targetScene = scene,
                        targetMode = mode,
                        targetEqId = obj.optString("targetEqId", "mood_default"),
                        ancStrengthPercent = obj.optInt("ancStrengthPercent", 85).coerceIn(25, 100),
                        enabled = obj.optBoolean("enabled", false)
                    )
                )
            }
            if (list.isEmpty()) ProfileAutomationRule.DEFAULTS else list
        } catch (_: Exception) {
            ProfileAutomationRule.DEFAULTS
        }
    }

    private fun serializeDeviceProfiles(map: Map<String, DeviceAcousticProfile>): String {
        val array = JSONArray()
        map.values.forEach { dp ->
            array.put(JSONObject().apply {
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
        return array.toString()
    }

    private fun deserializeDeviceProfiles(json: String): Map<String, DeviceAcousticProfile> {
        return try {
            val array = JSONArray(json)
            val result = mutableMapOf<String, DeviceAcousticProfile>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val addr = DeviceAcousticProfile.normalizeAddress(obj.optString("address")) ?: continue
                val mode = try {
                    ListeningMode.valueOf(obj.optString("listeningMode"))
                } catch (_: Exception) {
                    ListeningMode.ANC
                }
                val finish = try {
                    EarbudFinish.valueOf(obj.optString("earbudFinish"))
                } catch (_: Exception) {
                    EarbudFinish.AUTO
                }
                result[addr] = DeviceAcousticProfile(
                    normalizedAddress = addr,
                    deviceName = obj.optString("deviceName", "Ronin Eclipse").ifBlank { "Ronin Eclipse" },
                    listeningMode = mode,
                    ancStrengthPercent = obj.optInt("ancStrengthPercent", 85).coerceIn(25, 100),
                    windNoiseReduction = obj.optBoolean("windNoiseReduction", false),
                    eqProfileId = obj.optString("eqProfileId", "mood_default").ifBlank { "mood_default" },
                    earbudFinish = finish,
                    updatedAtEpochMs = obj.optLong("updatedAtEpochMs", System.currentTimeMillis())
                )
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun deserializeDailyDoseLedger(json: String): DailyDoseLedger? {
        return try {
            val obj = JSONObject(json)
            DailyDoseLedger(
                epochDay = obj.optLong("epochDay", 0L),
                accumulatedDosePercent = obj.optDouble("dosePercent", 0.0).toFloat()
                    .coerceIn(0f, DailyDoseAccumulator.MAX_DOSE_PERCENT),
                listeningSeconds = obj.optInt("listeningSeconds", 0).coerceAtLeast(0),
                peakEstimatedDba = obj.optInt("peakDba", 42).coerceIn(42, 95),
                lastUpdatedEpochMs = obj.optLong("updatedAtMs", 0L)
            )
        } catch (_: Exception) {
            null
        }
    }
}
