package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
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
import com.example.domain.OfflineJsonParser
import com.example.domain.OfflineJsonWriter
import com.example.domain.OnboardingChecklistState
import com.example.domain.OnboardingStep
import com.example.domain.ProfileAutomationRule
import com.example.domain.TouchAction
import com.example.domain.jsonBool
import com.example.domain.jsonDouble
import com.example.domain.jsonInt
import com.example.domain.jsonList
import com.example.domain.jsonLong
import com.example.domain.jsonObj
import com.example.domain.jsonStr
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import androidx.datastore.preferences.core.longPreferencesKey
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "eclipse_companion_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class LocalSettingsRepository(private val context: Context) : SettingsRepository {

    private val safeDataStoreData: Flow<Preferences> = context.dataStore.data.catch { exception ->
        if (exception is IOException) {
            emit(emptyPreferences())
        } else {
            throw exception
        }
    }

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
        val BASS_BOOST_ENABLED = booleanPreferencesKey("pref_bass_boost_enabled")
        val BASS_BOOST_LEVEL = intPreferencesKey("pref_bass_boost_level")
        val VIRTUALIZER_ENABLED = booleanPreferencesKey("pref_virtualizer_enabled")
        val VIRTUALIZER_LEVEL = intPreferencesKey("pref_virtualizer_level")
        val SPATIAL_AUDIO_ENABLED = booleanPreferencesKey("pref_spatial_audio_enabled")
        val SPATIAL_ROOM_SIZE = intPreferencesKey("pref_spatial_room_size")
        val SPATIAL_WIDTH = intPreferencesKey("pref_spatial_width")
        val SPATIAL_WARMTH = intPreferencesKey("pref_spatial_warmth")
        val AUTO_RECONNECT_ON_LAUNCH = booleanPreferencesKey("pref_auto_reconnect_launch")
        val PENDING_CHARGE_PERCENT = intPreferencesKey("pref_pending_charge_pct")
        val HEARING_ASSIST_EQ_SYNC = booleanPreferencesKey("pref_hearing_assist_eq_sync")
    }

    override val preferredListeningMode: Flow<ListeningMode?> = safeDataStoreData.map { prefs ->
        prefs[Keys.PREFERRED_MODE]?.let { modeStr ->
            try { ListeningMode.valueOf(modeStr) } catch (_: Exception) { null }
        }
    }

    override val darkThemeEnabled: Flow<Boolean?> = safeDataStoreData.map { prefs ->
        when (prefs[Keys.DARK_THEME]) {
            "true" -> true
            "false" -> false
            else -> null
        }
    }

    override val appearanceMode: Flow<AppearanceMode> = safeDataStoreData.map { prefs ->
        when (prefs[Keys.DARK_THEME]) {
            "true" -> AppearanceMode.DARK
            "false" -> AppearanceMode.LIGHT
            else -> AppearanceMode.SYSTEM
        }
    }

    override val appTheme: Flow<AppThemeOption> = safeDataStoreData.map { prefs ->
        val saved = prefs[Keys.APP_THEME]
        if (saved != null) {
            try { AppThemeOption.valueOf(saved) } catch (_: Exception) { AppThemeOption.OBSIDIAN }
        } else {
            AppThemeOption.OBSIDIAN
        }
    }

    override val amoledDarkEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.AMOLED_DARK] ?: false
    }

    override val dynamicColorEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.DYNAMIC_COLOR] ?: false
    }

    override val earbudFinish: Flow<EarbudFinish> = safeDataStoreData.map { prefs ->
        val saved = prefs[Keys.EARBUD_FINISH]
        if (saved != null) {
            try { EarbudFinish.valueOf(saved) } catch (_: Exception) { EarbudFinish.AUTO }
        } else {
            EarbudFinish.AUTO
        }
    }

    override val darkScheduleEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.DARK_SCHEDULE_ENABLED] ?: false
    }

    override val darkScheduleStartHour: Flow<Int> = safeDataStoreData.map { prefs ->
        (prefs[Keys.DARK_SCHEDULE_START] ?: 20).coerceIn(0, 23)
    }

    override val darkScheduleEndHour: Flow<Int> = safeDataStoreData.map { prefs ->
        (prefs[Keys.DARK_SCHEDULE_END] ?: 7).coerceIn(0, 23)
    }

    override val highContrastEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.HIGH_CONTRAST] ?: false
    }

    override val fontScalePreference: Flow<FontScalePreference> = safeDataStoreData.map { prefs ->
        val raw = prefs[Keys.FONT_SCALE]
        if (raw != null) {
            try { FontScalePreference.valueOf(raw) } catch (_: Exception) { FontScalePreference.STANDARD }
        } else {
            FontScalePreference.STANDARD
        }
    }

    override val quickStartDismissed: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.QUICK_START_DISMISSED] ?: false
    }

    override val onboardingState: Flow<OnboardingChecklistState> = safeDataStoreData.map { prefs ->
        val rawSteps = prefs[Keys.ONBOARDING_STEPS_JSON]
        val steps = if (!rawSteps.isNullOrBlank()) {
            deserializeStringSet(rawSteps)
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

    override val automationRules: Flow<List<ProfileAutomationRule>> = safeDataStoreData.map { prefs ->
        val raw = prefs[Keys.AUTOMATION_RULES_JSON]
        if (!raw.isNullOrBlank()) {
            deserializeAutomationRules(raw)
        } else {
            ProfileAutomationRule.DEFAULTS
        }
    }

    override val linkStabilityGuardEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.LINK_STABILITY_GUARD] ?: true
    }

    override val channelBalance: Flow<Float> = safeDataStoreData.map { prefs ->
        (prefs[Keys.CHANNEL_BALANCE] ?: 0.0f).coerceIn(-1.0f, 1.0f)
    }

    override val careTaskTimestamps: Flow<Map<String, Long>> = safeDataStoreData.map { prefs ->
        val raw = prefs[Keys.CARE_TIMESTAMPS_JSON]
        if (raw.isNullOrBlank()) emptyMap() else deserializeCareTimestamps(raw)
    }

    override val activeAudioSceneId: Flow<String?> = safeDataStoreData.map { prefs ->
        prefs[Keys.ACTIVE_SCENE_ID]
    }

    override val lowBatteryWarningThreshold: Flow<Int> = safeDataStoreData.map { prefs ->
        prefs[Keys.LOW_BATTERY_THRESHOLD] ?: 20
    }

    override val lastConnectedDeviceAddress: Flow<String?> = safeDataStoreData.map { prefs ->
        prefs[Keys.LAST_DEVICE_ADDRESS]
    }

    override val lastConnectedDeviceName: Flow<String?> = safeDataStoreData.map { prefs ->
        prefs[Keys.LAST_DEVICE_NAME]
    }

    override val activeEqProfileId: Flow<String> = safeDataStoreData.map { prefs ->
        prefs[Keys.ACTIVE_EQ_ID] ?: "mood_default"
    }

    override val savedEqProfiles: Flow<List<EqProfile>> = safeDataStoreData.map { prefs ->
        val customJson = prefs[Keys.CUSTOM_EQ_JSON]
        val customProfiles = if (!customJson.isNullOrBlank()) {
            deserializeCustomEqProfiles(customJson)
        } else {
            EqProfile.DEFAULT_CUSTOM_PRESETS
        }
        EqProfile.OFFICIAL_MOOD_PRESETS + EqProfile.OFFICIAL_ARTIST_PRESETS + customProfiles
    }

    override val savedTouchSettings: Flow<DeviceTouchSettings> = safeDataStoreData.map { prefs ->
        val json = prefs[Keys.TOUCH_SETTINGS_JSON]
        if (!json.isNullOrBlank()) {
            deserializeTouchSettings(json)
        } else {
            DeviceTouchSettings()
        }
    }

    override val gamingModeEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.GAMING_MODE] ?: false
    }

    override val ancStrengthPercent: Flow<Int> = safeDataStoreData.map { prefs ->
        (prefs[Keys.ANC_STRENGTH] ?: 85).coerceIn(25, 100)
    }

    override val windNoiseReductionEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.WIND_REDUCTION] ?: false
    }

    override val chargeCycleCount: Flow<Int> = safeDataStoreData.map { prefs ->
        (prefs[Keys.CHARGE_CYCLES] ?: 14).coerceAtLeast(0)
    }

    override val smartChargeGuardEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.SMART_CHARGE_GUARD] ?: true
    }

    override val sleepAutoFadeEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.SLEEP_AUTO_FADE] ?: true
    }

    override val callVoicePresetName: Flow<String> = safeDataStoreData.map { prefs ->
        prefs[Keys.CALL_VOICE_PRESET] ?: com.example.domain.CallVoicePreset.CRISP_VOICE.name
    }

    override val deviceProfiles: Flow<Map<String, DeviceAcousticProfile>> = safeDataStoreData.map { prefs ->
        val raw = prefs[Keys.DEVICE_PROFILES_JSON]
        if (!raw.isNullOrBlank()) deserializeDeviceProfiles(raw) else emptyMap()
    }

    override val dailyDoseLedger: Flow<DailyDoseLedger> = safeDataStoreData.map { prefs ->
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

    override val bassBoostEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.BASS_BOOST_ENABLED] ?: false
    }

    override val bassBoostLevel: Flow<Int> = safeDataStoreData.map { prefs ->
        (prefs[Keys.BASS_BOOST_LEVEL] ?: 50).coerceIn(0, 100)
    }

    override val virtualizerEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.VIRTUALIZER_ENABLED] ?: false
    }

    override val virtualizerLevel: Flow<Int> = safeDataStoreData.map { prefs ->
        (prefs[Keys.VIRTUALIZER_LEVEL] ?: 50).coerceIn(0, 100)
    }

    override val spatialAudioEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.SPATIAL_AUDIO_ENABLED] ?: false
    }

    override val spatialRoomSize: Flow<Int> = safeDataStoreData.map { prefs ->
        (prefs[Keys.SPATIAL_ROOM_SIZE] ?: 50).coerceIn(10, 100)
    }

    override val spatialWidth: Flow<Int> = safeDataStoreData.map { prefs ->
        (prefs[Keys.SPATIAL_WIDTH] ?: 65).coerceIn(10, 100)
    }

    override val spatialWarmth: Flow<Int> = safeDataStoreData.map { prefs ->
        (prefs[Keys.SPATIAL_WARMTH] ?: 40).coerceIn(0, 100)
    }

    override val autoReconnectOnLaunch: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.AUTO_RECONNECT_ON_LAUNCH] ?: false
    }

    override val pendingChargePercent: Flow<Int> = safeDataStoreData.map { prefs ->
        (prefs[Keys.PENDING_CHARGE_PERCENT] ?: 0).coerceIn(0, 99)
    }

    override val hearingAssistEqSyncEnabled: Flow<Boolean> = safeDataStoreData.map { prefs ->
        prefs[Keys.HEARING_ASSIST_EQ_SYNC] ?: false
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
            val set = if (!currentRaw.isNullOrBlank()) deserializeStringSet(currentRaw).toMutableSet() else mutableSetOf()
            set.add(step.id)
            prefs[Keys.ONBOARDING_STEPS_JSON] = OfflineJsonWriter.writeCompact(set.toList())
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
            val map = if (!currentJson.isNullOrBlank()) {
                deserializeCareTimestamps(currentJson).toMutableMap()
            } else {
                mutableMapOf()
            }
            map[taskId] = timestampMillis
            prefs[Keys.CARE_TIMESTAMPS_JSON] = OfflineJsonWriter.writeCompact(map)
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

    override suspend fun setBassBoostSettings(enabled: Boolean, level: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BASS_BOOST_ENABLED] = enabled
            prefs[Keys.BASS_BOOST_LEVEL] = level.coerceIn(0, 100)
        }
    }

    override suspend fun setVirtualizerSettings(enabled: Boolean, level: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.VIRTUALIZER_ENABLED] = enabled
            prefs[Keys.VIRTUALIZER_LEVEL] = level.coerceIn(0, 100)
        }
    }

    override suspend fun setSpatialSettings(enabled: Boolean, roomSize: Int, width: Int, warmth: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SPATIAL_AUDIO_ENABLED] = enabled
            prefs[Keys.SPATIAL_ROOM_SIZE] = roomSize.coerceIn(10, 100)
            prefs[Keys.SPATIAL_WIDTH] = width.coerceIn(10, 100)
            prefs[Keys.SPATIAL_WARMTH] = warmth.coerceIn(0, 100)
        }
    }

    override suspend fun setAutoReconnectOnLaunch(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_RECONNECT_ON_LAUNCH] = enabled
        }
    }

    override suspend fun setPendingChargePercent(percent: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PENDING_CHARGE_PERCENT] = percent.coerceIn(0, 99)
        }
    }

    override suspend fun setHearingAssistEqSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HEARING_ASSIST_EQ_SYNC] = enabled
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
        val prefs = safeDataStoreData.first()
        val raw = prefs[Keys.DEVICE_PROFILES_JSON] ?: return null
        return deserializeDeviceProfiles(raw)[normKey]
    }

    override suspend fun updateDailyDoseLedger(ledger: DailyDoseLedger) {
        context.dataStore.edit { prefs ->
            val obj = linkedMapOf<String, Any?>(
                "epochDay" to ledger.epochDay,
                "dosePercent" to ledger.accumulatedDosePercent.coerceIn(0f, DailyDoseAccumulator.MAX_DOSE_PERCENT).toDouble(),
                "listeningSeconds" to ledger.listeningSeconds.coerceAtLeast(0),
                "peakDba" to ledger.peakEstimatedDba.coerceIn(42, 95),
                "updatedAtMs" to ledger.lastUpdatedEpochMs
            )
            prefs[Keys.DAILY_DOSE_JSON] = OfflineJsonWriter.writeCompact(obj)
        }
    }

    override suspend fun exportFullBackupSnapshot(): FullBackupPayload {
        val prefs = safeDataStoreData.first()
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
        val rawSteps = prefs[Keys.ONBOARDING_STEPS_JSON]
        val stepsSet = if (!rawSteps.isNullOrBlank()) deserializeStringSet(rawSteps) else emptySet()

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
                ?: emptyList(),
            bassBoostEnabled = prefs[Keys.BASS_BOOST_ENABLED] ?: false,
            bassBoostLevel = (prefs[Keys.BASS_BOOST_LEVEL] ?: 50).coerceIn(0, 100),
            virtualizerEnabled = prefs[Keys.VIRTUALIZER_ENABLED] ?: false,
            virtualizerLevel = (prefs[Keys.VIRTUALIZER_LEVEL] ?: 50).coerceIn(0, 100),
            spatialAudioEnabled = prefs[Keys.SPATIAL_AUDIO_ENABLED] ?: false,
            spatialRoomSize = (prefs[Keys.SPATIAL_ROOM_SIZE] ?: 50).coerceIn(10, 100),
            spatialWidth = (prefs[Keys.SPATIAL_WIDTH] ?: 65).coerceIn(10, 100),
            spatialWarmth = (prefs[Keys.SPATIAL_WARMTH] ?: 40).coerceIn(0, 100),
            autoReconnectOnLaunch = prefs[Keys.AUTO_RECONNECT_ON_LAUNCH] ?: false,
            hearingAssistEqSyncEnabled = prefs[Keys.HEARING_ASSIST_EQ_SYNC] ?: false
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
            payload.bassBoostEnabled?.let { prefs[Keys.BASS_BOOST_ENABLED] = it }
            payload.bassBoostLevel?.let { prefs[Keys.BASS_BOOST_LEVEL] = it.coerceIn(0, 100) }
            payload.virtualizerEnabled?.let { prefs[Keys.VIRTUALIZER_ENABLED] = it }
            payload.virtualizerLevel?.let { prefs[Keys.VIRTUALIZER_LEVEL] = it.coerceIn(0, 100) }
            payload.spatialAudioEnabled?.let { prefs[Keys.SPATIAL_AUDIO_ENABLED] = it }
            payload.spatialRoomSize?.let { prefs[Keys.SPATIAL_ROOM_SIZE] = it.coerceIn(10, 100) }
            payload.spatialWidth?.let { prefs[Keys.SPATIAL_WIDTH] = it.coerceIn(10, 100) }
            payload.spatialWarmth?.let { prefs[Keys.SPATIAL_WARMTH] = it.coerceIn(0, 100) }
            payload.autoReconnectOnLaunch?.let { prefs[Keys.AUTO_RECONNECT_ON_LAUNCH] = it }
            payload.hearingAssistEqSyncEnabled?.let { prefs[Keys.HEARING_ASSIST_EQ_SYNC] = it }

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
                prefs[Keys.ONBOARDING_STEPS_JSON] = OfflineJsonWriter.writeCompact(ob.completedStepIds.toList())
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

    private fun deserializeStringSet(json: String): Set<String> {
        return try {
            val parsed = OfflineJsonParser(json).parseRoot() as? List<*> ?: return emptySet()
            buildSet {
                parsed.forEach { item ->
                    item?.toString()?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun deserializeCareTimestamps(json: String): Map<String, Long> {
        return try {
            val obj = OfflineJsonParser(json).parseRoot() as? Map<*, *> ?: return emptyMap()
            buildMap {
                obj.forEach { (k, v) ->
                    val key = k?.toString()?.takeIf { it.isNotBlank() } ?: return@forEach
                    val ts = (v as? Number)?.toLong() ?: 0L
                    put(key, ts)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun serializeCustomEqProfiles(profiles: List<EqProfile>): String {
        val list = profiles.map { p ->
            linkedMapOf<String, Any?>(
                "id" to p.id,
                "name" to p.name,
                "category" to p.category.name,
                "createdAt" to p.createdAtEpochMillis,
                "bands" to p.bands.map { b ->
                    linkedMapOf<String, Any?>(
                        "hz" to b.centerHz,
                        "gain" to b.gainDb.toDouble()
                    )
                }
            )
        }
        return OfflineJsonWriter.writeCompact(list)
    }

    private fun deserializeCustomEqProfiles(json: String): List<EqProfile> {
        return try {
            val array = OfflineJsonParser(json).parseRoot() as? List<*> ?: return EqProfile.DEFAULT_CUSTOM_PRESETS
            val list = mutableListOf<EqProfile>()
            for (item in array) {
                val obj = item as? Map<*, *> ?: continue
                val id = obj.jsonStr("id")?.takeIf { it.isNotBlank() } ?: continue
                val name = obj.jsonStr("name")?.takeIf { it.isNotBlank() } ?: continue
                val createdAt = obj.jsonLong("createdAt") ?: System.currentTimeMillis()
                val bandsArray = obj.jsonList("bands") ?: continue
                val bands = mutableListOf<EqBand>()
                for (bItem in bandsArray) {
                    val bObj = bItem as? Map<*, *> ?: continue
                    val hz = bObj.jsonInt("hz") ?: continue
                    val gain = bObj.jsonDouble("gain")?.toFloat() ?: continue
                    bands.add(EqBand(hz, gain))
                }
                if (bands.isNotEmpty()) {
                    list.add(EqProfile(id, name, EqPresetCategory.CUSTOM, bands, createdAt, isUserEditable = true))
                }
            }
            list
        } catch (_: Exception) {
            EqProfile.DEFAULT_CUSTOM_PRESETS
        }
    }

    private fun serializeTouchSettings(settings: DeviceTouchSettings): String {
        val obj = linkedMapOf<String, Any?>(
            "left" to linkedMapOf(
                "oneTap" to settings.leftConfig.oneTap.name,
                "twoTap" to settings.leftConfig.twoTap.name,
                "threeTap" to settings.leftConfig.threeTap.name,
                "tapAndHold" to settings.leftConfig.tapAndHold.name
            ),
            "right" to linkedMapOf(
                "oneTap" to settings.rightConfig.oneTap.name,
                "twoTap" to settings.rightConfig.twoTap.name,
                "threeTap" to settings.rightConfig.threeTap.name,
                "tapAndHold" to settings.rightConfig.tapAndHold.name
            ),
            "applied" to settings.isAppliedToEarbuds,
            "appliedAt" to (settings.lastAppliedTimestamp ?: 0L)
        )
        return OfflineJsonWriter.writeCompact(obj)
    }

    private fun deserializeTouchSettings(json: String): DeviceTouchSettings {
        return try {
            val root = OfflineJsonParser(json).parseRoot() as? Map<*, *> ?: return DeviceTouchSettings()
            val leftObj = root.jsonObj("left")
            val rightObj = root.jsonObj("right")

            fun parseAction(obj: Map<*, *>?, key: String, default: TouchAction): TouchAction {
                val name = obj?.jsonStr(key) ?: return default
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
                isAppliedToEarbuds = root.jsonBool("applied") ?: false,
                lastAppliedTimestamp = root.jsonLong("appliedAt")?.takeIf { it > 0 }
            )
        } catch (_: Exception) {
            DeviceTouchSettings()
        }
    }

    private fun serializeAutomationRules(rules: List<ProfileAutomationRule>): String {
        val list = rules.map { r ->
            linkedMapOf<String, Any?>(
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
        return OfflineJsonWriter.writeCompact(list)
    }

    private fun deserializeAutomationRules(json: String): List<ProfileAutomationRule> {
        return try {
            val array = OfflineJsonParser(json).parseRoot() as? List<*> ?: return ProfileAutomationRule.DEFAULTS
            val list = mutableListOf<ProfileAutomationRule>()
            for (item in array) {
                val obj = item as? Map<*, *> ?: continue
                val id = obj.jsonStr("id")?.trim().orEmpty()
                val name = obj.jsonStr("name")?.trim().orEmpty()
                if (id.isEmpty() || name.isEmpty()) continue
                val trigger = try {
                    AutomationTriggerType.valueOf(obj.jsonStr("triggerType").orEmpty())
                } catch (_: Exception) {
                    AutomationTriggerType.SCHEDULE
                }
                val scene = try {
                    AudioScene.valueOf(obj.jsonStr("targetScene").orEmpty())
                } catch (_: Exception) {
                    AudioScene.FOCUS
                }
                val mode = try {
                    ListeningMode.valueOf(obj.jsonStr("targetMode").orEmpty())
                } catch (_: Exception) {
                    ListeningMode.ANC
                }
                list.add(
                    ProfileAutomationRule(
                        id = id,
                        name = name,
                        description = obj.jsonStr("description").orEmpty(),
                        triggerType = trigger,
                        startHour = (obj.jsonInt("startHour") ?: 8).coerceIn(0, 23),
                        endHour = (obj.jsonInt("endHour") ?: 18).coerceIn(0, 23),
                        targetScene = scene,
                        targetMode = mode,
                        targetEqId = obj.jsonStr("targetEqId") ?: "mood_default",
                        ancStrengthPercent = (obj.jsonInt("ancStrengthPercent") ?: 85).coerceIn(25, 100),
                        enabled = obj.jsonBool("enabled") ?: false
                    )
                )
            }
            if (list.isEmpty()) ProfileAutomationRule.DEFAULTS else list
        } catch (_: Exception) {
            ProfileAutomationRule.DEFAULTS
        }
    }

    private fun serializeDeviceProfiles(map: Map<String, DeviceAcousticProfile>): String {
        val list = map.values.map { dp ->
            linkedMapOf<String, Any?>(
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
        return OfflineJsonWriter.writeCompact(list)
    }

    private fun deserializeDeviceProfiles(json: String): Map<String, DeviceAcousticProfile> {
        return try {
            val array = OfflineJsonParser(json).parseRoot() as? List<*> ?: return emptyMap()
            val result = mutableMapOf<String, DeviceAcousticProfile>()
            for (item in array) {
                val obj = item as? Map<*, *> ?: continue
                val addr = DeviceAcousticProfile.normalizeAddress(obj.jsonStr("address")) ?: continue
                val mode = try {
                    ListeningMode.valueOf(obj.jsonStr("listeningMode").orEmpty())
                } catch (_: Exception) {
                    ListeningMode.ANC
                }
                val finish = try {
                    EarbudFinish.valueOf(obj.jsonStr("earbudFinish").orEmpty())
                } catch (_: Exception) {
                    EarbudFinish.AUTO
                }
                result[addr] = DeviceAcousticProfile(
                    normalizedAddress = addr,
                    deviceName = obj.jsonStr("deviceName")?.ifBlank { null } ?: "Ronin Eclipse",
                    listeningMode = mode,
                    ancStrengthPercent = (obj.jsonInt("ancStrengthPercent") ?: 85).coerceIn(25, 100),
                    windNoiseReduction = obj.jsonBool("windNoiseReduction") ?: false,
                    eqProfileId = obj.jsonStr("eqProfileId")?.ifBlank { null } ?: "mood_default",
                    earbudFinish = finish,
                    bassBoostEnabled = obj.jsonBool("bassBoostEnabled") ?: false,
                    bassBoostLevel = (obj.jsonInt("bassBoostLevel") ?: 50).coerceIn(0, 100),
                    virtualizerEnabled = obj.jsonBool("virtualizerEnabled") ?: false,
                    virtualizerLevel = (obj.jsonInt("virtualizerLevel") ?: 50).coerceIn(0, 100),
                    spatialAudioEnabled = obj.jsonBool("spatialAudioEnabled") ?: false,
                    spatialRoomSize = (obj.jsonInt("spatialRoomSize") ?: 50).coerceIn(10, 100),
                    spatialWidth = (obj.jsonInt("spatialWidth") ?: 65).coerceIn(10, 100),
                    spatialWarmth = (obj.jsonInt("spatialWarmth") ?: 40).coerceIn(0, 100),
                    updatedAtEpochMs = obj.jsonLong("updatedAtEpochMs") ?: System.currentTimeMillis()
                )
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun deserializeDailyDoseLedger(json: String): DailyDoseLedger? {
        return try {
            val obj = OfflineJsonParser(json).parseRoot() as? Map<*, *> ?: return null
            DailyDoseLedger(
                epochDay = obj.jsonLong("epochDay") ?: 0L,
                accumulatedDosePercent = (obj.jsonDouble("dosePercent")?.toFloat() ?: 0f)
                    .coerceIn(0f, DailyDoseAccumulator.MAX_DOSE_PERCENT),
                listeningSeconds = (obj.jsonInt("listeningSeconds") ?: 0).coerceAtLeast(0),
                peakEstimatedDba = (obj.jsonInt("peakDba") ?: 42).coerceIn(42, 95),
                lastUpdatedEpochMs = obj.jsonLong("updatedAtMs") ?: 0L
            )
        } catch (_: Exception) {
            null
        }
    }
}
