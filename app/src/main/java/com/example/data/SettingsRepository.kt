package com.example.data

import com.example.domain.DeviceTouchSettings
import com.example.domain.EqProfile
import com.example.domain.ListeningMode
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val preferredListeningMode: Flow<ListeningMode?>
    val darkThemeEnabled: Flow<Boolean?> // null means follow system
    val appearanceMode: Flow<AppearanceMode>
    val appTheme: Flow<AppThemeOption>
    val amoledDarkEnabled: Flow<Boolean>
    val dynamicColorEnabled: Flow<Boolean>
    val earbudFinish: Flow<EarbudFinish>
    val darkScheduleEnabled: Flow<Boolean>
    val darkScheduleStartHour: Flow<Int>
    val darkScheduleEndHour: Flow<Int>
    val highContrastEnabled: Flow<Boolean>
    val quickStartDismissed: Flow<Boolean>
    val channelBalance: Flow<Float>
    val careTaskTimestamps: Flow<Map<String, Long>>
    val activeAudioSceneId: Flow<String?>
    val lowBatteryWarningThreshold: Flow<Int>
    val lastConnectedDeviceAddress: Flow<String?>
    val lastConnectedDeviceName: Flow<String?>
    val savedEqProfiles: Flow<List<EqProfile>>
    val activeEqProfileId: Flow<String>
    val savedTouchSettings: Flow<DeviceTouchSettings>
    val gamingModeEnabled: Flow<Boolean>
    val ancStrengthPercent: Flow<Int>
    val windNoiseReductionEnabled: Flow<Boolean>
    val chargeCycleCount: Flow<Int>
    val smartChargeGuardEnabled: Flow<Boolean>
    val sleepAutoFadeEnabled: Flow<Boolean>
    val callVoicePresetName: Flow<String>

    suspend fun setPreferredListeningMode(mode: ListeningMode?)
    suspend fun setDarkThemeEnabled(enabled: Boolean?)
    suspend fun setAppearanceMode(mode: AppearanceMode)
    suspend fun setAppTheme(theme: AppThemeOption)
    suspend fun setAmoledDarkEnabled(enabled: Boolean)
    suspend fun setDynamicColorEnabled(enabled: Boolean)
    suspend fun setEarbudFinish(finish: EarbudFinish)
    suspend fun setDarkScheduleEnabled(enabled: Boolean)
    suspend fun setDarkScheduleHours(startHour: Int, endHour: Int)
    suspend fun setHighContrastEnabled(enabled: Boolean)
    suspend fun setQuickStartDismissed(dismissed: Boolean)
    suspend fun setChannelBalance(balance: Float)
    suspend fun markCareTaskCompleted(taskId: String, timestampMillis: Long)
    suspend fun setActiveAudioSceneId(sceneId: String?)
    suspend fun setLowBatteryWarningThreshold(threshold: Int)
    suspend fun setLastConnectedDevice(address: String?, name: String?)
    suspend fun saveEqProfile(profile: EqProfile)
    suspend fun renameEqProfile(id: String, newName: String)
    suspend fun setActiveEqProfileId(id: String)
    suspend fun deleteEqProfile(id: String)
    suspend fun saveTouchSettings(settings: DeviceTouchSettings)
    suspend fun setGamingMode(enabled: Boolean)
    suspend fun setAncStrengthPercent(strength: Int)
    suspend fun setWindNoiseReductionEnabled(enabled: Boolean)
    suspend fun incrementChargeCycleCount(delta: Int = 1)
    suspend fun setSmartChargeGuardEnabled(enabled: Boolean)
    suspend fun setSleepAutoFadeEnabled(enabled: Boolean)
    suspend fun setCallVoicePresetName(presetName: String)
    suspend fun clearLocalData()
}
