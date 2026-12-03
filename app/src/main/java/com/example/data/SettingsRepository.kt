package com.example.data

import com.example.domain.DailyDoseLedger
import com.example.domain.DeviceAcousticProfile
import com.example.domain.DeviceTouchSettings
import com.example.domain.EqProfile
import com.example.domain.FontScalePreference
import com.example.domain.FullBackupPayload
import com.example.domain.ListeningMode
import com.example.domain.OnboardingChecklistState
import com.example.domain.OnboardingStep
import com.example.domain.ProfileAutomationRule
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
    val fontScalePreference: Flow<FontScalePreference>
    val quickStartDismissed: Flow<Boolean>
    val onboardingState: Flow<OnboardingChecklistState>
    val automationRules: Flow<List<ProfileAutomationRule>>
    val linkStabilityGuardEnabled: Flow<Boolean>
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
    val deviceProfiles: Flow<Map<String, DeviceAcousticProfile>>
    val dailyDoseLedger: Flow<DailyDoseLedger>
    val bassBoostEnabled: Flow<Boolean>
    val bassBoostLevel: Flow<Int>
    val virtualizerEnabled: Flow<Boolean>
    val virtualizerLevel: Flow<Int>
    val spatialAudioEnabled: Flow<Boolean>
    val spatialRoomSize: Flow<Int>
    val spatialWidth: Flow<Int>
    val spatialWarmth: Flow<Int>
    val autoReconnectOnLaunch: Flow<Boolean>
    val pendingChargePercent: Flow<Int>
    val hearingAssistEqSyncEnabled: Flow<Boolean>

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
    suspend fun setFontScalePreference(scale: FontScalePreference)
    suspend fun setQuickStartDismissed(dismissed: Boolean)
    suspend fun markOnboardingStepCompleted(step: OnboardingStep)
    suspend fun setOnboardingCollapsed(collapsed: Boolean)
    suspend fun setOnboardingDismissed(dismissed: Boolean)
    suspend fun resetOnboardingChecklist()
    suspend fun setFitReminderIntervalDays(days: Int)
    suspend fun recordFitTestTimestamp(epochMs: Long)
    suspend fun saveAutomationRules(rules: List<ProfileAutomationRule>)
    suspend fun setLinkStabilityGuardEnabled(enabled: Boolean)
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
    suspend fun saveDeviceProfile(profile: DeviceAcousticProfile)
    suspend fun getDeviceProfile(address: String): DeviceAcousticProfile?
    suspend fun updateDailyDoseLedger(ledger: DailyDoseLedger)
    suspend fun exportFullBackupSnapshot(): FullBackupPayload
    suspend fun applyFullBackup(payload: FullBackupPayload)
    suspend fun setBassBoostSettings(enabled: Boolean, level: Int)
    suspend fun setVirtualizerSettings(enabled: Boolean, level: Int)
    suspend fun setSpatialSettings(enabled: Boolean, roomSize: Int, width: Int, warmth: Int)
    suspend fun setAutoReconnectOnLaunch(enabled: Boolean)
    suspend fun setPendingChargePercent(percent: Int)
    suspend fun setHearingAssistEqSyncEnabled(enabled: Boolean)
    suspend fun clearLocalData()
}
