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
import com.example.domain.DeviceTouchSettings
import com.example.domain.EarbudSide
import com.example.domain.EarbudTouchConfig
import com.example.domain.EqBand
import com.example.domain.EqPresetCategory
import com.example.domain.EqProfile
import com.example.domain.ListeningMode
import com.example.domain.TouchAction
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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
        val QUICK_START_DISMISSED = booleanPreferencesKey("pref_quick_start_dismissed")
        val CHANNEL_BALANCE = floatPreferencesKey("pref_channel_balance")
        val CARE_TIMESTAMPS_JSON = stringPreferencesKey("pref_care_timestamps_json")
        val ACTIVE_SCENE_ID = stringPreferencesKey("pref_active_scene_id")
        val ANC_STRENGTH = intPreferencesKey("pref_anc_strength")
        val WIND_REDUCTION = booleanPreferencesKey("pref_wind_reduction")
        val CHARGE_CYCLES = intPreferencesKey("pref_charge_cycles")
        val SMART_CHARGE_GUARD = booleanPreferencesKey("pref_smart_charge_guard")
        val SLEEP_AUTO_FADE = booleanPreferencesKey("pref_sleep_auto_fade")
        val CALL_VOICE_PRESET = stringPreferencesKey("pref_call_voice_preset")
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

    override val quickStartDismissed: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.QUICK_START_DISMISSED] ?: false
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

    override suspend fun setQuickStartDismissed(dismissed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUICK_START_DISMISSED] = dismissed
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
}
