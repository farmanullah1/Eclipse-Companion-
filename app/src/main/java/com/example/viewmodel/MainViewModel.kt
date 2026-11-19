package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.media.AudioManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioRouteMonitor
import com.example.audio.CallMicTestEngine
import com.example.audio.HearingAssistEngine
import com.example.audio.HearingAssistService
import com.example.audio.HearingAssistSettings
import com.example.audio.RelaxationSound
import com.example.audio.SoundToolsEngine
import com.example.audio.ToolMode
import com.example.bluetooth.AndroidBluetoothRepository
import com.example.bluetooth.BluetoothRepository
import com.example.bluetooth.DeviceCommandResult
import com.example.data.LocalSettingsRepository
import com.example.data.SettingsRepository
import com.example.domain.AppError
import com.example.domain.AudioScene
import com.example.domain.BatteryHealthCalculator
import com.example.domain.BatteryHealthInsights
import com.example.domain.CallVoicePreset
import com.example.domain.CareTask
import com.example.domain.ChannelCheckMode
import com.example.domain.ConnectionPhase
import com.example.domain.DeviceTouchSettings
import com.example.domain.EarbudSide
import com.example.domain.EqBand
import com.example.domain.EqPresetCategory
import com.example.domain.EqProfile
import com.example.domain.ErrorScope
import com.example.domain.ErrorSeverity
import com.example.domain.ListeningMode
import com.example.domain.RecoveryActionType
import com.example.domain.SignalQualityCalculator
import com.example.domain.SignalQualityState
import com.example.domain.SpatialRoomPreset
import com.example.domain.SweepChannel
import com.example.domain.TouchAction
import com.example.domain.TouchControlBundle
import com.example.domain.TouchGesture
import com.example.domain.VolumeHealthCalculator
import com.example.domain.VolumeHealthSnapshot
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class AppScreen {
    HOME,
    SCAN,
    SOUND_SETTINGS,
    TOUCH_SETTINGS,
    HEARING_ASSIST,
    RELAXATION,
    SOUND_TOOLS,
    DIAGNOSTICS,
    HELP,
    SETTINGS,
    PRODUCTS,
    TIPS,
    EQUALIZER,
    FIND_MY_EARBUDS,
    FIT_TEST,
    HEARING_HEALTH,
    SPATIAL_AUDIO,
    CHANNEL_LATENCY,
    CALL_VOICE_STUDIO
}

data class UserNotification(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val isError: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val bluetoothRepository: BluetoothRepository = AndroidBluetoothRepository(application, viewModelScope)
    val settingsRepository: SettingsRepository = LocalSettingsRepository(application)
    val audioRouteMonitor = AudioRouteMonitor(application)
    val hearingAssistEngine = HearingAssistEngine(application)
    val soundToolsEngine = SoundToolsEngine(viewModelScope)
    val callMicTestEngine = CallMicTestEngine(application)

    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _notification = MutableStateFlow<UserNotification?>(null)
    val notification: StateFlow<UserNotification?> = _notification.asStateFlow()

    private val _activeError = MutableStateFlow<AppError?>(null)
    val activeError: StateFlow<AppError?> = _activeError.asStateFlow()

    private val _eqImportError = MutableStateFlow<String?>(null)
    val eqImportError: StateFlow<String?> = _eqImportError.asStateFlow()

    private val _isModePending = MutableStateFlow(false)
    val isModePending: StateFlow<Boolean> = _isModePending.asStateFlow()

    private var lastAttemptedDeviceId: String? = null
    private var lastRetryCommand: (() -> Unit)? = null
    private var smartGuardAlertedThisSession = false

    // Editing draft for touch settings
    private val _draftTouchSettings = MutableStateFlow(DeviceTouchSettings())
    val draftTouchSettings: StateFlow<DeviceTouchSettings> = _draftTouchSettings.asStateFlow()

    // Active selected EQ profile being edited/viewed
    private val _activeEqProfile = MutableStateFlow<EqProfile>(EqProfile.OFFICIAL_MOOD_PRESETS.first())
    val activeEqProfile: StateFlow<EqProfile> = _activeEqProfile.asStateFlow()

    // Preselected Sound Tool tab (Clean Dust vs Drain Moisture)
    val selectedSoundTool = MutableStateFlow(com.example.audio.ToolMode.CLEAN_DUST)

    // A/B Comparison state (Curve vs Flat 0 dB)
    private val _isAbBypassActive = MutableStateFlow(false)
    val isAbBypassActive: StateFlow<Boolean> = _isAbBypassActive.asStateFlow()
    private var preBypassProfile: EqProfile? = null

    // Audio Enhancements (Bass Boost & Spatial Virtualizer)
    private val _bassBoostEnabled = MutableStateFlow(false)
    val bassBoostEnabled: StateFlow<Boolean> = _bassBoostEnabled.asStateFlow()
    private val _bassBoostLevel = MutableStateFlow(50) // 0..100%
    val bassBoostLevel: StateFlow<Int> = _bassBoostLevel.asStateFlow()

    private val _virtualizerEnabled = MutableStateFlow(false)
    val virtualizerEnabled: StateFlow<Boolean> = _virtualizerEnabled.asStateFlow()
    private val _virtualizerLevel = MutableStateFlow(50) // 0..100%
    val virtualizerLevel: StateFlow<Int> = _virtualizerLevel.asStateFlow()

    // ANC Fine-Tuning (Strength + Wind-Noise Reduction)
    private val _ancStrengthPercent = MutableStateFlow(85)
    val ancStrengthPercent: StateFlow<Int> = _ancStrengthPercent.asStateFlow()
    private val _windNoiseReductionEnabled = MutableStateFlow(false)
    val windNoiseReductionEnabled: StateFlow<Boolean> = _windNoiseReductionEnabled.asStateFlow()

    // Battery Health Cycle Insights & Smart Charging Guard
    private val _chargeCycleCount = MutableStateFlow(42)
    val chargeCycleCount: StateFlow<Int> = _chargeCycleCount.asStateFlow()
    private val _smartChargeGuardEnabled = MutableStateFlow(true)
    val smartChargeGuardEnabled: StateFlow<Boolean> = _smartChargeGuardEnabled.asStateFlow()

    val batteryHealthInsights: StateFlow<BatteryHealthInsights> = combine(
        _chargeCycleCount,
        bluetoothRepository.batteryState,
        _smartChargeGuardEnabled
    ) { cycles, batt, guardEnabled ->
        BatteryHealthCalculator.compute(
            chargeCycles = cycles,
            leftPercent = batt.left.valueOrNull(),
            rightPercent = batt.right.valueOrNull(),
            casePercent = batt.case.valueOrNull(),
            smartChargeGuardEnabled = guardEnabled
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        BatteryHealthCalculator.compute(42, null, null, null, true)
    )

    // Sleep Soundscape Auto Fade-Out
    private val _sleepAutoFadeEnabled = MutableStateFlow(true)
    val sleepAutoFadeEnabled: StateFlow<Boolean> = _sleepAutoFadeEnabled.asStateFlow()

    // Dedicated Call Voice Clarity EQ
    private val _activeCallVoicePreset = MutableStateFlow(CallVoicePreset.CRISP_VOICE)
    val activeCallVoicePreset: StateFlow<CallVoicePreset> = _activeCallVoicePreset.asStateFlow()

    // Visual Theme Customization
    private val _activeTheme = MutableStateFlow(AppThemeOption.OBSIDIAN)
    val activeTheme: StateFlow<AppThemeOption> = _activeTheme.asStateFlow()

    private val _appearanceMode = MutableStateFlow(AppearanceMode.SYSTEM)
    val appearanceMode: StateFlow<AppearanceMode> = _appearanceMode.asStateFlow()

    private val _amoledDarkEnabled = MutableStateFlow(false)
    val amoledDarkEnabled: StateFlow<Boolean> = _amoledDarkEnabled.asStateFlow()

    private val _dynamicColorEnabled = MutableStateFlow(false)
    val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

    private val _earbudFinish = MutableStateFlow(EarbudFinish.AUTO)
    val earbudFinish: StateFlow<EarbudFinish> = _earbudFinish.asStateFlow()

    private val _darkScheduleEnabled = MutableStateFlow(false)
    val darkScheduleEnabled: StateFlow<Boolean> = _darkScheduleEnabled.asStateFlow()

    private val _darkScheduleStartHour = MutableStateFlow(20)
    val darkScheduleStartHour: StateFlow<Int> = _darkScheduleStartHour.asStateFlow()

    private val _darkScheduleEndHour = MutableStateFlow(7)
    val darkScheduleEndHour: StateFlow<Int> = _darkScheduleEndHour.asStateFlow()

    private val _highContrastEnabled = MutableStateFlow(false)
    val highContrastEnabled: StateFlow<Boolean> = _highContrastEnabled.asStateFlow()

    private val _quickStartDismissed = MutableStateFlow(false)
    val quickStartDismissed: StateFlow<Boolean> = _quickStartDismissed.asStateFlow()

    private val _activeAudioScene = MutableStateFlow<AudioScene?>(null)
    val activeAudioScene: StateFlow<AudioScene?> = _activeAudioScene.asStateFlow()

    private val _channelBalance = MutableStateFlow(0.0f)
    val channelBalance: StateFlow<Float> = _channelBalance.asStateFlow()

    private val _lastTestedChannel = MutableStateFlow<ChannelCheckMode?>(null)
    val lastTestedChannel: StateFlow<ChannelCheckMode?> = _lastTestedChannel.asStateFlow()

    private val _latencySamplesMs = MutableStateFlow<List<Int>>(emptyList())
    val latencySamplesMs: StateFlow<List<Int>> = _latencySamplesMs.asStateFlow()
    private val _lastLatencyPulseAtMs = MutableStateFlow(0L)
    val lastLatencyPulseAtMs: StateFlow<Long> = _lastLatencyPulseAtMs.asStateFlow()

    private val _careTaskTimestamps = MutableStateFlow<Map<String, Long>>(emptyMap())
    val careTaskTimestamps: StateFlow<Map<String, Long>> = _careTaskTimestamps.asStateFlow()

    private val _selectedRelaxationMinutes = MutableStateFlow(10)
    val selectedRelaxationMinutes: StateFlow<Int> = _selectedRelaxationMinutes.asStateFlow()

    // Hearing Health & Daily Noise Dose
    private val _dailyNoiseDosePercent = MutableStateFlow(34)
    val dailyNoiseDosePercent: StateFlow<Int> = _dailyNoiseDosePercent.asStateFlow()
    private val _safeVolumeLimitEnabled = MutableStateFlow(true)
    val safeVolumeLimitEnabled: StateFlow<Boolean> = _safeVolumeLimitEnabled.asStateFlow()

    private val _systemVolumePercent = MutableStateFlow(readCurrentMediaVolumePercent())
    val systemVolumePercent: StateFlow<Int> = _systemVolumePercent.asStateFlow()

    val volumeHealthSnapshot: StateFlow<VolumeHealthSnapshot> = combine(
        _systemVolumePercent,
        _dailyNoiseDosePercent,
        _safeVolumeLimitEnabled
    ) { volumePct, dosePct, limitOn ->
        VolumeHealthCalculator.compute(
            volumePercent = volumePct,
            dailyDosePercent = dosePct,
            safeLimitEnabled = limitOn
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        VolumeHealthCalculator.compute(readCurrentMediaVolumePercent(), 34, true)
    )

    // Spatial Audio Soundstage Studio
    private val _spatialAudioEnabled = MutableStateFlow(false)
    val spatialAudioEnabled: StateFlow<Boolean> = _spatialAudioEnabled.asStateFlow()
    private val _spatialRoomSize = MutableStateFlow(50)
    val spatialRoomSize: StateFlow<Int> = _spatialRoomSize.asStateFlow()
    private val _spatialWidth = MutableStateFlow(65)
    val spatialWidth: StateFlow<Int> = _spatialWidth.asStateFlow()
    private val _spatialWarmth = MutableStateFlow(40)
    val spatialWarmth: StateFlow<Int> = _spatialWarmth.asStateFlow()

    // Ear Tip Fit Test Result (Left, Right) and Progress
    private val _fitTestResult = MutableStateFlow<Pair<Boolean, Boolean>?>(null)
    val fitTestResult: StateFlow<Pair<Boolean, Boolean>?> = _fitTestResult.asStateFlow()
    private val _fitTestProgress = MutableStateFlow(0f)
    val fitTestProgress: StateFlow<Float> = _fitTestProgress.asStateFlow()

    val savedEqProfiles = settingsRepository.savedEqProfiles.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        EqProfile.OFFICIAL_MOOD_PRESETS + EqProfile.OFFICIAL_ARTIST_PRESETS + EqProfile.DEFAULT_CUSTOM_PRESETS
    )

    val savedTouchSettings = settingsRepository.savedTouchSettings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DeviceTouchSettings()
    )

    init {
        viewModelScope.launch { settingsRepository.appTheme.collect { _activeTheme.value = it } }
        viewModelScope.launch { settingsRepository.appearanceMode.collect { _appearanceMode.value = it } }
        viewModelScope.launch { settingsRepository.amoledDarkEnabled.collect { _amoledDarkEnabled.value = it } }
        viewModelScope.launch { settingsRepository.dynamicColorEnabled.collect { _dynamicColorEnabled.value = it } }
        viewModelScope.launch { settingsRepository.earbudFinish.collect { _earbudFinish.value = it } }
        viewModelScope.launch { settingsRepository.darkScheduleEnabled.collect { _darkScheduleEnabled.value = it } }
        viewModelScope.launch { settingsRepository.darkScheduleStartHour.collect { _darkScheduleStartHour.value = it } }
        viewModelScope.launch { settingsRepository.darkScheduleEndHour.collect { _darkScheduleEndHour.value = it } }
        viewModelScope.launch { settingsRepository.highContrastEnabled.collect { _highContrastEnabled.value = it } }
        viewModelScope.launch { settingsRepository.quickStartDismissed.collect { _quickStartDismissed.value = it } }
        viewModelScope.launch { settingsRepository.channelBalance.collect { _channelBalance.value = it } }
        viewModelScope.launch { settingsRepository.careTaskTimestamps.collect { _careTaskTimestamps.value = it } }
        viewModelScope.launch { settingsRepository.ancStrengthPercent.collect { _ancStrengthPercent.value = it } }
        viewModelScope.launch { settingsRepository.windNoiseReductionEnabled.collect { _windNoiseReductionEnabled.value = it } }
        viewModelScope.launch { settingsRepository.chargeCycleCount.collect { _chargeCycleCount.value = it } }
        viewModelScope.launch { settingsRepository.smartChargeGuardEnabled.collect { _smartChargeGuardEnabled.value = it } }
        viewModelScope.launch { settingsRepository.sleepAutoFadeEnabled.collect { _sleepAutoFadeEnabled.value = it } }
        viewModelScope.launch {
            settingsRepository.callVoicePresetName.collect { savedName ->
                val matched = CallVoicePreset.entries.firstOrNull { it.name == savedName }
                if (matched != null) _activeCallVoicePreset.value = matched
            }
        }
        viewModelScope.launch {
            settingsRepository.activeAudioSceneId.collect { savedId ->
                _activeAudioScene.value = savedId?.let { id ->
                    AudioScene.entries.firstOrNull { it.name == id }
                }
            }
        }

        // Sync active EQ profile ID from settings
        viewModelScope.launch {
            combine(settingsRepository.activeEqProfileId, savedEqProfiles) { activeId, profiles ->
                profiles.find { it.id == activeId } ?: profiles.firstOrNull()
            }.collect { matched ->
                if (matched != null) {
                    _activeEqProfile.value = matched
                }
            }
        }

        // Initialize draft touch settings from saved
        viewModelScope.launch {
            savedTouchSettings.collect { saved ->
                _draftTouchSettings.value = saved
            }
        }

        // Watch BLE connection errors to surface structured inline error & recovery
        viewModelScope.launch {
            bluetoothRepository.connectionState.collect { conn ->
                when (conn.phase) {
                    ConnectionPhase.ERROR -> {
                        val msg = conn.message ?: "Unable to connect to earbuds."
                        val needsPermission = msg.contains("permission", ignoreCase = true)
                        reportError(
                            AppError(
                                title = "Bluetooth Connection Issue",
                                message = msg,
                                severity = ErrorSeverity.ERROR,
                                recoveryLabel = if (needsPermission) "Grant Permission" else "Retry Scan",
                                recoveryAction = if (needsPermission) RecoveryActionType.REQUEST_BLE_PERMISSION else RecoveryActionType.RETRY_SCAN,
                                scope = ErrorScope.SCAN
                            )
                        )
                    }
                    ConnectionPhase.READY -> {
                        clearError(ErrorScope.SCAN)
                        smartGuardAlertedThisSession = false
                    }
                    ConnectionPhase.DISCONNECTED -> {
                        smartGuardAlertedThisSession = false
                    }
                    else -> Unit
                }
            }
        }

        // Watch Smart Charge Guard threshold when connected
        viewModelScope.launch {
            combine(batteryHealthInsights, bluetoothRepository.connectionState) { insights, conn ->
                insights.smartChargeGuardTriggered to (conn.phase == ConnectionPhase.READY)
            }.collect { (triggered, ready) ->
                if (ready && triggered && !smartGuardAlertedThisSession) {
                    smartGuardAlertedThisSession = true
                    showNotification("Smart Charge Guard: Earbuds reached 80% — unplugging soon preserves battery longevity.")
                }
            }
        }

        // Surface engine audio errors inline
        viewModelScope.launch {
            soundToolsEngine.errorMessage.collect { msg ->
                if (!msg.isNullOrBlank()) {
                    reportError(
                        AppError(
                            title = "Audio Playback Interrupted",
                            message = msg,
                            severity = ErrorSeverity.ERROR,
                            recoveryLabel = "Dismiss",
                            recoveryAction = RecoveryActionType.NONE,
                            scope = ErrorScope.AUDIO_TOOLS
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            hearingAssistEngine.errorMessage.collect { msg ->
                if (!msg.isNullOrBlank()) {
                    val isPerm = msg.contains("permission", ignoreCase = true)
                    reportError(
                        AppError(
                            title = "Hearing Assist Error",
                            message = msg,
                            severity = ErrorSeverity.ERROR,
                            recoveryLabel = if (isPerm) "Grant Mic" else "Retry",
                            recoveryAction = if (isPerm) RecoveryActionType.REQUEST_MIC_PERMISSION else RecoveryActionType.RETRY_AUDIO,
                            scope = ErrorScope.HEARING_ASSIST
                        )
                    )
                }
            }
        }
        viewModelScope.launch {
            callMicTestEngine.errorMessage.collect { msg ->
                if (!msg.isNullOrBlank()) {
                    val isPerm = msg.contains("permission", ignoreCase = true)
                    reportError(
                        AppError(
                            title = "Microphone Test Unavailable",
                            message = msg,
                            severity = ErrorSeverity.ERROR,
                            recoveryLabel = if (isPerm) "Grant Mic" else "Retry",
                            recoveryAction = if (isPerm) RecoveryActionType.REQUEST_MIC_PERMISSION else RecoveryActionType.RETRY_AUDIO,
                            scope = ErrorScope.CALL_VOICE
                        )
                    )
                }
            }
        }

        // Keep home screen widget & Quick Settings tile synced with live telemetry
        viewModelScope.launch {
            combine(
                bluetoothRepository.connectionState,
                bluetoothRepository.batteryState,
                bluetoothRepository.currentListeningMode
            ) { conn, batt, mode ->
                Triple(conn, batt, mode)
            }.collect { (conn, batt, mode) ->
                com.example.widget.EclipseAppWidgetProvider.syncFromApp(
                    context = getApplication(),
                    isConnected = conn.phase == ConnectionPhase.READY,
                    deviceName = conn.deviceName,
                    leftBattery = batt.left.valueOrNull(),
                    rightBattery = batt.right.valueOrNull(),
                    caseBattery = batt.case.valueOrNull(),
                    activeModeName = mode?.name
                )
            }
        }
        // Poll RSSI signal quality and media volume safely while connected
        viewModelScope.launch {
            while (isActive) {
                refreshSystemVolume()
                if (bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY) {
                    bluetoothRepository.refreshSignalStrength()
                }
                delay(4_500L)
            }
        }
    }

    private fun readCurrentMediaVolumePercent(): Int {
        return try {
            val am = getApplication<Application>().getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 55
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (maxVol <= 0) return 55
            val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            ((current.toFloat() / maxVol.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } catch (_: Exception) {
            55
        }
    }

    fun refreshSystemVolume() {
        _systemVolumePercent.value = readCurrentMediaVolumePercent()
    }

    fun syncListeningModeFromSystem() {
        refreshSystemVolume()
        val prefs = getApplication<Application>().getSharedPreferences(
            com.example.widget.EclipseAppWidgetProvider.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        val systemModeName = prefs.getString(com.example.widget.EclipseAppWidgetProvider.KEY_ACTIVE_MODE, null)
            ?: return
        val targetMode = try { ListeningMode.valueOf(systemModeName) } catch (_: Exception) { null } ?: return
        val currentMode = bluetoothRepository.currentListeningMode.value
        val isReady = bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY
        if (isReady && currentMode != null && currentMode != targetMode) {
            selectListeningMode(targetMode)
        }
    }

    fun navigateTo(screen: AppScreen) {
        if (screen != AppScreen.CALL_VOICE_STUDIO) {
            callMicTestEngine.stop()
        }
        if (_currentScreen.value == AppScreen.CHANNEL_LATENCY && screen != AppScreen.CHANNEL_LATENCY) {
            val mode = soundToolsEngine.currentMode.value
            if (mode == ToolMode.FREQUENCY_SWEEP || mode == ToolMode.CHANNEL_CHECK) {
                soundToolsEngine.stop()
            }
        }
        _currentScreen.value = screen
    }

    fun stopForegroundAudioMonitors() {
        soundToolsEngine.stop()
        callMicTestEngine.stop()
    }

    fun showNotification(message: String, isError: Boolean = false) {
        _notification.value = UserNotification(message = message, isError = isError)
    }

    fun dismissNotification() {
        _notification.value = null
    }

    fun reportError(error: AppError) {
        _activeError.value = error
    }

    fun clearError(scope: ErrorScope? = null) {
        val current = _activeError.value ?: return
        if (scope == null || current.scope == scope || current.scope == ErrorScope.GLOBAL) {
            _activeError.value = null
        }
        soundToolsEngine.clearError()
        callMicTestEngine.clearError()
    }

    fun clearEqImportError() {
        _eqImportError.value = null
    }

    fun performErrorRecovery(
        error: AppError,
        onRequestBlePermission: () -> Unit = {},
        onRequestMicPermission: () -> Unit = {}
    ) {
        clearError(error.scope)
        when (error.recoveryAction) {
            RecoveryActionType.RETRY_SCAN -> startBleScan()
            RecoveryActionType.RETRY_CONNECT -> lastAttemptedDeviceId?.let { connectDevice(it) } ?: startBleScan()
            RecoveryActionType.RETRY_LAST_COMMAND -> lastRetryCommand?.invoke()
            RecoveryActionType.RETRY_AUDIO -> {
                when (error.scope) {
                    ErrorScope.HEARING_ASSIST -> startHearingAssist()
                    ErrorScope.CALL_VOICE -> startCallMicTest()
                    else -> Unit
                }
            }
            RecoveryActionType.REQUEST_BLE_PERMISSION -> onRequestBlePermission()
            RecoveryActionType.REQUEST_MIC_PERMISSION -> onRequestMicPermission()
            RecoveryActionType.OPEN_SCAN -> navigateTo(AppScreen.SCAN)
            RecoveryActionType.USE_VIRTUAL_DEMO -> connectVirtualDemoDevice()
            RecoveryActionType.NONE -> Unit
        }
    }

    fun startBleScan() {
        clearError(ErrorScope.SCAN)
        if (!bluetoothRepository.isBluetoothEnabled()) {
            reportError(
                AppError(
                    title = "Bluetooth Is Off",
                    message = "Turn on phone Bluetooth to scan for earbuds, or test features offline with Virtual Emulator Mode.",
                    severity = ErrorSeverity.WARNING,
                    recoveryLabel = "Use Virtual Demo",
                    recoveryAction = RecoveryActionType.USE_VIRTUAL_DEMO,
                    scope = ErrorScope.SCAN
                )
            )
            return
        }
        viewModelScope.launch {
            bluetoothRepository.startScan()
        }
    }

    fun stopBleScan() {
        viewModelScope.launch {
            bluetoothRepository.stopScan()
        }
    }

    val isVirtualDemoActive: StateFlow<Boolean> = bluetoothRepository.connectionState.map {
        it.deviceId == AndroidBluetoothRepository.VIRTUAL_DEVICE_ID && it.phase == ConnectionPhase.READY
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val signalQualityState: StateFlow<SignalQualityState> = combine(
        bluetoothRepository.signalRssiDbm,
        bluetoothRepository.connectionState,
        isVirtualDemoActive
    ) { rssi, conn, isVirtual ->
        SignalQualityCalculator.evaluate(
            rssiDbm = rssi,
            isConnected = conn.phase == ConnectionPhase.READY,
            isVirtualDemo = isVirtual
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        SignalQualityCalculator.evaluate(null, isConnected = false, isVirtualDemo = false)
    )

    fun connectDevice(deviceId: String) {
        val cleaned = deviceId.trim()
        if (cleaned.isEmpty()) {
            reportError(
                AppError(
                    title = "Invalid Device Selection",
                    message = "Selected device had an empty Bluetooth address. Refresh the scan list and try again.",
                    severity = ErrorSeverity.ERROR,
                    recoveryLabel = "Scan Again",
                    recoveryAction = RecoveryActionType.RETRY_SCAN,
                    scope = ErrorScope.SCAN
                )
            )
            return
        }
        if (cleaned != AndroidBluetoothRepository.VIRTUAL_DEVICE_ID && !bluetoothRepository.isBluetoothEnabled()) {
            reportError(
                AppError(
                    title = "Bluetooth Is Turned Off",
                    message = "Enable Bluetooth in system settings to pair, or launch Virtual Emulator Mode.",
                    severity = ErrorSeverity.WARNING,
                    recoveryLabel = "Use Virtual Demo",
                    recoveryAction = RecoveryActionType.USE_VIRTUAL_DEMO,
                    scope = ErrorScope.SCAN
                )
            )
            return
        }
        lastAttemptedDeviceId = cleaned
        clearError(ErrorScope.SCAN)

        viewModelScope.launch {
            bluetoothRepository.connect(cleaned)
            val state = bluetoothRepository.connectionState.value
            if (state.phase != ConnectionPhase.ERROR && state.phase != ConnectionPhase.DISCONNECTED) {
                settingsRepository.setLastConnectedDevice(cleaned, state.deviceName ?: "Ronin Eclipse")
                _currentScreen.value = AppScreen.HOME
            } else {
                reportError(
                    AppError(
                        title = "Connection Failed",
                        message = state.message ?: "Could not establish a GATT connection with that device.",
                        severity = ErrorSeverity.ERROR,
                        recoveryLabel = "Retry",
                        recoveryAction = RecoveryActionType.RETRY_CONNECT,
                        scope = ErrorScope.SCAN
                    )
                )
            }
        }
    }

    fun connectVirtualDemoDevice() {
        clearError(ErrorScope.SCAN)
        lastAttemptedDeviceId = AndroidBluetoothRepository.VIRTUAL_DEVICE_ID
        viewModelScope.launch {
            bluetoothRepository.connect(AndroidBluetoothRepository.VIRTUAL_DEVICE_ID)
            settingsRepository.setLastConnectedDevice(
                AndroidBluetoothRepository.VIRTUAL_DEVICE_ID,
                AndroidBluetoothRepository.VIRTUAL_DEVICE_NAME
            )
            showNotification("Connected to Virtual Ronin Eclipse (Emulator Test Mode)")
            _currentScreen.value = AppScreen.HOME
        }
    }

    fun disconnectDevice() {
        viewModelScope.launch {
            bluetoothRepository.disconnect()
            showNotification("Disconnected from earbuds")
        }
    }

    private val _pendingListeningMode = MutableStateFlow<ListeningMode?>(null)
    val pendingListeningMode: StateFlow<ListeningMode?> = _pendingListeningMode.asStateFlow()

    fun refreshBattery() {
        if (bluetoothRepository.connectionState.value.phase != ConnectionPhase.READY) {
            showNotification("Connect earbuds first to refresh battery telemetry", isError = true)
            return
        }
        viewModelScope.launch {
            bluetoothRepository.refreshBattery()
            showNotification("Battery status refreshed")
        }
    }

    fun selectListeningMode(mode: ListeningMode) {
        if (_isModePending.value) return
        lastRetryCommand = { selectListeningMode(mode) }
        viewModelScope.launch {
            _isModePending.value = true
            _pendingListeningMode.value = mode
            when (val res = bluetoothRepository.setListeningMode(mode)) {
                is DeviceCommandResult.Confirmed -> {
                    clearError(ErrorScope.HOME)
                    settingsRepository.setPreferredListeningMode(mode)
                    showNotification(res.description)
                }
                is DeviceCommandResult.Rejected -> {
                    reportError(
                        AppError(
                            title = "Mode Command Rejected",
                            message = res.reason,
                            severity = ErrorSeverity.ERROR,
                            recoveryLabel = "Retry",
                            recoveryAction = RecoveryActionType.RETRY_LAST_COMMAND,
                            scope = ErrorScope.HOME
                        )
                    )
                    showNotification(res.reason, isError = true)
                }
                is DeviceCommandResult.Unsupported -> {
                    showNotification(res.reason, isError = true)
                }
                is DeviceCommandResult.SentButUnconfirmed -> {
                    showNotification(res.description)
                }
            }
            _isModePending.value = false
            _pendingListeningMode.value = null
        }
    }

    // ANC Strength & Wind-Noise Reduction
    fun setAncTuning(strengthPercent: Int, windReduction: Boolean) {
        val clamped = strengthPercent.coerceIn(25, 100)
        _ancStrengthPercent.value = clamped
        _windNoiseReductionEnabled.value = windReduction
        lastRetryCommand = { setAncTuning(clamped, windReduction) }
        viewModelScope.launch {
            settingsRepository.setAncStrengthPercent(clamped)
            settingsRepository.setWindNoiseReductionEnabled(windReduction)
            if (bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY) {
                when (val res = bluetoothRepository.setAncTuning(clamped, windReduction)) {
                    is DeviceCommandResult.Confirmed -> showNotification(res.description)
                    is DeviceCommandResult.Rejected -> showNotification(res.reason, isError = true)
                    else -> showNotification("ANC tuning saved ($clamped%)")
                }
            } else {
                showNotification("ANC tuning saved ($clamped%) — will sync on connect")
            }
        }
    }

    fun sendRawDiagnosticCommand(payload: ByteArray) {
        if (payload.isEmpty()) {
            showNotification("Cannot send empty command payload", isError = true)
            return
        }
        viewModelScope.launch {
            when (val res = bluetoothRepository.sendRawCommand(payload)) {
                is DeviceCommandResult.Confirmed -> showNotification(res.description)
                is DeviceCommandResult.Rejected -> showNotification(res.reason, isError = true)
                is DeviceCommandResult.Unsupported -> showNotification(res.reason, isError = true)
                is DeviceCommandResult.SentButUnconfirmed -> showNotification(res.description)
            }
        }
    }

    fun queryFirmwareVersion() {
        viewModelScope.launch {
            val fw = bluetoothRepository.readFirmwareVersion()
            showNotification("Firmware: ${fw ?: "Not returned by hardware"}")
        }
    }

    // Independent EQ band editing
    fun updateActiveEqBand(centerHz: Int, gainDb: Float) {
        val current = _activeEqProfile.value
        val updated = current.updateBand(centerHz, gainDb)
        _activeEqProfile.value = updated
        viewModelScope.launch {
            if (updated.isUserEditable) {
                settingsRepository.saveEqProfile(updated)
            }
            bluetoothRepository.applyEqProfile(updated)
        }
    }

    fun selectEqProfile(profile: EqProfile) {
        _activeEqProfile.value = profile
        viewModelScope.launch {
            settingsRepository.setActiveEqProfileId(profile.id)
            bluetoothRepository.applyEqProfile(profile)
            showNotification("EQ '${profile.name}' selected")
        }
    }

    fun resetActiveEqProfile() {
        val current = _activeEqProfile.value
        val flat = current.copy(bands = EqProfile.FREQUENCIES.map { EqBand(it, 0.0f) })
        _activeEqProfile.value = flat
        viewModelScope.launch {
            if (flat.isUserEditable) {
                settingsRepository.saveEqProfile(flat)
            }
            bluetoothRepository.applyEqProfile(flat)
            showNotification("EQ profile reset to flat")
        }
    }

    fun saveCustomEqProfile(name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) {
            showNotification("Please enter a preset name", isError = true)
            return
        }
        val safeName = cleaned.take(32)
        val currentBands = _activeEqProfile.value.bands
        val customId = "custom_${System.currentTimeMillis()}"
        val newProfile = EqProfile(
            id = customId,
            name = safeName,
            category = EqPresetCategory.CUSTOM,
            bands = currentBands,
            isUserEditable = true
        )
        viewModelScope.launch {
            settingsRepository.saveEqProfile(newProfile)
            settingsRepository.setActiveEqProfileId(newProfile.id)
            _activeEqProfile.value = newProfile
            bluetoothRepository.applyEqProfile(newProfile)
            showNotification("Saved '${newProfile.name}' as custom preset")
        }
    }

    fun deleteCustomEqProfile(profileId: String) {
        viewModelScope.launch {
            settingsRepository.deleteEqProfile(profileId)
            if (_activeEqProfile.value.id == profileId) {
                val fallback = EqProfile.DEFAULT_PROFILE
                _activeEqProfile.value = fallback
                settingsRepository.setActiveEqProfileId(fallback.id)
                bluetoothRepository.applyEqProfile(fallback)
            }
            showNotification("Custom preset deleted")
        }
    }

    fun duplicateEqProfile(profile: EqProfile) {
        val copyName = "${profile.name} Copy".take(32)
        val duplicated = EqProfile(
            id = "custom_copy_${System.currentTimeMillis()}",
            name = copyName,
            category = EqPresetCategory.CUSTOM,
            bands = profile.bands.map { it.copy() },
            isUserEditable = true
        )
        viewModelScope.launch {
            settingsRepository.saveEqProfile(duplicated)
            settingsRepository.setActiveEqProfileId(duplicated.id)
            _activeEqProfile.value = duplicated
            bluetoothRepository.applyEqProfile(duplicated)
            showNotification("Duplicated '${profile.name}' to Custom presets")
        }
    }

    fun renameCustomEqProfile(profileId: String, newName: String) {
        val cleaned = newName.trim().take(32)
        if (cleaned.isEmpty()) {
            showNotification("Preset name cannot be blank", isError = true)
            return
        }
        viewModelScope.launch {
            settingsRepository.renameEqProfile(profileId, cleaned)
            if (_activeEqProfile.value.id == profileId) {
                _activeEqProfile.value = _activeEqProfile.value.copy(name = cleaned)
            }
            showNotification("Renamed preset to '$cleaned'")
        }
    }

    // A/B Comparison Bypass Toggle
    fun toggleAbBypass() {
        if (_isAbBypassActive.value) {
            preBypassProfile?.let { saved ->
                _activeEqProfile.value = saved
                viewModelScope.launch {
                    bluetoothRepository.applyEqProfile(saved)
                }
            }
            _isAbBypassActive.value = false
            showNotification("A/B: Restored custom EQ curve")
        } else {
            val current = _activeEqProfile.value
            preBypassProfile = current
            val flat = current.copy(bands = EqProfile.FREQUENCIES.map { EqBand(it, 0.0f) })
            _activeEqProfile.value = flat
            _isAbBypassActive.value = true
            viewModelScope.launch {
                bluetoothRepository.applyEqProfile(flat)
            }
            showNotification("A/B: Comparing against Flat (0 dB)")
        }
    }

    // Bass Boost & Spatial Virtualizer Controls
    fun setBassBoost(enabled: Boolean, level: Int = _bassBoostLevel.value) {
        _bassBoostEnabled.value = enabled
        _bassBoostLevel.value = level.coerceIn(0, 100)
        showNotification(if (enabled) "Bass Boost active ($level%)" else "Bass Boost disabled")
    }

    fun setVirtualizer(enabled: Boolean, level: Int = _virtualizerLevel.value) {
        _virtualizerEnabled.value = enabled
        _virtualizerLevel.value = level.coerceIn(0, 100)
        showNotification(if (enabled) "Spatial Virtualizer active ($level%)" else "Virtualizer disabled")
    }

    // Hearing Calibration Engine Integration
    fun playHearingTone(freqHz: Double, amp: Float) {
        soundToolsEngine.playHearingTestTone(freqHz = freqHz, amplitude = amp, durationMs = 500)
    }

    fun stopHearingTone() {
        soundToolsEngine.stop()
    }

    fun applyHearingTestCompensation(testResults: Map<Int, Float>) {
        val baseFrequencies = EqProfile.FREQUENCIES
        val compensatedBands = baseFrequencies.map { hz ->
            val closestTestedHz = testResults.keys.minByOrNull { Math.abs(it - hz) } ?: 1000
            val thresholdFraction = testResults[closestTestedHz] ?: 0.5f
            val delta = (thresholdFraction - 0.15f) / 0.35f
            val gain = (delta * 6.0f).coerceIn(-3.0f, 7.5f)
            val roundedGain = Math.round(gain * 2) / 2.0f
            EqBand(hz, roundedGain)
        }

        val customProfile = EqProfile(
            id = "hearing_calibrated_${System.currentTimeMillis()}",
            name = "Personal Hearing Curve",
            category = EqPresetCategory.CUSTOM,
            bands = compensatedBands,
            isUserEditable = true
        )

        viewModelScope.launch {
            settingsRepository.saveEqProfile(customProfile)
            settingsRepository.setActiveEqProfileId(customProfile.id)
            _activeEqProfile.value = customProfile
            bluetoothRepository.applyEqProfile(customProfile)
            showNotification("Calibrated EQ applied & saved to presets!")
        }
    }

    // Touch controls draft & apply
    fun updateDraftTouchAction(side: EarbudSide, gesture: TouchGesture, action: TouchAction) {
        val current = _draftTouchSettings.value
        val updated = if (side == EarbudSide.LEFT) {
            current.copy(leftConfig = current.leftConfig.withAction(gesture, action))
        } else {
            current.copy(rightConfig = current.rightConfig.withAction(gesture, action))
        }
        _draftTouchSettings.value = updated
    }

    fun applyTouchSettings() {
        viewModelScope.launch {
            val toSave = _draftTouchSettings.value.copy(
                isAppliedToEarbuds = true,
                lastAppliedTimestamp = System.currentTimeMillis()
            )
            settingsRepository.saveTouchSettings(toSave)
            when (val res = bluetoothRepository.applyTouchSettings(toSave)) {
                is DeviceCommandResult.Confirmed -> {
                    showNotification("Touch settings applied to Ronin Eclipse")
                }
                is DeviceCommandResult.Rejected -> {
                    showNotification("Device rejected touch settings: ${res.reason}", isError = true)
                }
                else -> {
                    showNotification("Touch settings saved locally")
                }
            }
        }
    }

    fun resetTouchSettingsToDefault() {
        val def = DeviceTouchSettings()
        _draftTouchSettings.value = def
        viewModelScope.launch {
            settingsRepository.saveTouchSettings(def)
            bluetoothRepository.applyTouchSettings(def)
            showNotification("Touch controls restored to factory defaults")
        }
    }

    fun applyTouchBundle(bundle: TouchControlBundle) {
        val updated = _draftTouchSettings.value.copy(
            leftConfig = bundle.leftConfig,
            rightConfig = bundle.rightConfig,
            isAppliedToEarbuds = false
        )
        _draftTouchSettings.value = updated
        showNotification("Loaded '${bundle.displayName}' bundle — tap Apply to sync")
    }

    // Hearing assist
    fun startHearingAssist(): Boolean {
        clearError(ErrorScope.HEARING_ASSIST)
        val started = hearingAssistEngine.start()
        if (started) {
            HearingAssistService.startService(getApplication())
            showNotification("Hearing Assist started")
        } else {
            showNotification(hearingAssistEngine.errorMessage.value ?: "Could not start audio stream", isError = true)
        }
        return started
    }

    fun stopHearingAssist() {
        hearingAssistEngine.stop()
        HearingAssistService.stopService(getApplication())
        showNotification("Hearing Assist stopped")
    }

    fun updateHearingAssistSettings(settings: HearingAssistSettings) {
        hearingAssistEngine.updateSettings(settings)
    }

    // Call Voice Clarity Studio
    fun selectCallVoicePreset(preset: CallVoicePreset) {
        _activeCallVoicePreset.value = preset
        viewModelScope.launch {
            settingsRepository.setCallVoicePresetName(preset.name)
            val bands = EqProfile.FREQUENCIES.mapIndexed { idx, hz ->
                EqBand(hz, preset.bandsDb.getOrElse(idx) { 0f })
            }
            val voiceProfile = EqProfile(
                id = "call_voice_${preset.name.lowercase()}",
                name = "Call: ${preset.displayName}",
                category = EqPresetCategory.MOOD,
                bands = bands,
                isUserEditable = false
            )
            if (bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY) {
                bluetoothRepository.applyEqProfile(voiceProfile)
            }
            showNotification("Call Voice Clarity: ${preset.displayName}")
        }
    }

    fun startCallMicTest(): Boolean {
        clearError(ErrorScope.CALL_VOICE)
        val started = callMicTestEngine.start()
        if (started) {
            showNotification("Microphone test running")
        }
        return started
    }

    fun stopCallMicTest() {
        callMicTestEngine.stop()
        showNotification("Microphone test stopped")
    }

    fun setCallMicMonitorEnabled(enabled: Boolean) {
        callMicTestEngine.setMonitorEnabled(enabled)
        showNotification(if (enabled) "Live headphone monitor ON" else "Live headphone monitor muted")
    }

    // Battery Health & Smart Charge Guard
    fun logChargeCycle() {
        viewModelScope.launch {
            settingsRepository.incrementChargeCycleCount(1)
            showNotification("Logged 1 full charge cycle")
        }
    }

    fun setSmartChargeGuard(enabled: Boolean) {
        _smartChargeGuardEnabled.value = enabled
        viewModelScope.launch {
            settingsRepository.setSmartChargeGuardEnabled(enabled)
        }
        showNotification(if (enabled) "80% Smart Charge Guard enabled" else "80% Smart Charge Guard paused")
    }

    // Sound tools & Relaxation with Sleep Auto Fade-Out
    fun startCleanDust() {
        clearError(ErrorScope.AUDIO_TOOLS)
        soundToolsEngine.startCleanDust(15)
        showNotification("Dust cleaning vibration pulse started")
    }

    fun startDrainMoisture() {
        clearError(ErrorScope.AUDIO_TOOLS)
        soundToolsEngine.startDrainMoisture(15)
        showNotification("Moisture drainage pulse started")
    }

    fun setSleepAutoFadeEnabled(enabled: Boolean) {
        _sleepAutoFadeEnabled.value = enabled
        viewModelScope.launch {
            settingsRepository.setSleepAutoFadeEnabled(enabled)
        }
        showNotification(
            if (enabled) "Gentle 30s sleep fade-out enabled"
            else "Auto fade-out disabled"
        )
    }

    fun setRelaxationDuration(minutes: Int) {
        val clamped = minutes.coerceIn(1, 60)
        _selectedRelaxationMinutes.value = clamped
        if (soundToolsEngine.currentMode.value == com.example.audio.ToolMode.RELAXATION) {
            soundToolsEngine.startRelaxation(
                sound = soundToolsEngine.activeRelaxationSound.value,
                durationMinutes = clamped,
                autoFadeOut = _sleepAutoFadeEnabled.value
            )
        }
    }

    fun startRelaxation(sound: RelaxationSound, durationMinutes: Int = _selectedRelaxationMinutes.value) {
        clearError(ErrorScope.AUDIO_TOOLS)
        _selectedRelaxationMinutes.value = durationMinutes
        soundToolsEngine.startRelaxation(
            sound = sound,
            durationMinutes = durationMinutes,
            autoFadeOut = _sleepAutoFadeEnabled.value
        )
        showNotification("Playing ${sound.displayName} (${durationMinutes}m)")
    }

    fun stopSoundTool() {
        soundToolsEngine.stop()
        showNotification("Audio stopped")
    }

    // Theme & appearance selection (persisted)
    fun setTheme(theme: AppThemeOption) {
        _activeTheme.value = theme
        viewModelScope.launch { settingsRepository.setAppTheme(theme) }
        showNotification("Palette changed to ${theme.displayName}")
    }

    fun setAppearanceMode(mode: AppearanceMode) {
        _appearanceMode.value = mode
        viewModelScope.launch { settingsRepository.setAppearanceMode(mode) }
        showNotification("Appearance: ${mode.label} mode")
    }

    fun setAmoledDarkEnabled(enabled: Boolean) {
        _amoledDarkEnabled.value = enabled
        viewModelScope.launch { settingsRepository.setAmoledDarkEnabled(enabled) }
        showNotification(if (enabled) "AMOLED Pure Black enabled" else "Standard dark surfaces enabled")
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        _dynamicColorEnabled.value = enabled
        viewModelScope.launch { settingsRepository.setDynamicColorEnabled(enabled) }
        showNotification(if (enabled) "Material You Dynamic Color enabled" else "Signature palette restored")
    }

    fun setEarbudFinish(finish: EarbudFinish) {
        _earbudFinish.value = finish
        viewModelScope.launch { settingsRepository.setEarbudFinish(finish) }
        showNotification("Hardware colorway: ${finish.label}")
    }

    fun toggleQuickDarkLight(currentlyDark: Boolean) {
        if (_darkScheduleEnabled.value) {
            _darkScheduleEnabled.value = false
            viewModelScope.launch { settingsRepository.setDarkScheduleEnabled(false) }
        }
        val next = if (currentlyDark) AppearanceMode.LIGHT else AppearanceMode.DARK
        setAppearanceMode(next)
    }

    fun setDarkScheduleEnabled(enabled: Boolean) {
        _darkScheduleEnabled.value = enabled
        viewModelScope.launch { settingsRepository.setDarkScheduleEnabled(enabled) }
        showNotification(
            if (enabled) "Evening Dark Mode schedule enabled"
            else "Evening Dark Mode schedule disabled"
        )
    }

    fun setDarkScheduleHours(startHour: Int, endHour: Int) {
        val s = startHour.coerceIn(0, 23)
        val e = endHour.coerceIn(0, 23)
        _darkScheduleStartHour.value = s
        _darkScheduleEndHour.value = e
        viewModelScope.launch { settingsRepository.setDarkScheduleHours(s, e) }
    }

    fun setHighContrastEnabled(enabled: Boolean) {
        _highContrastEnabled.value = enabled
        viewModelScope.launch { settingsRepository.setHighContrastEnabled(enabled) }
        showNotification(if (enabled) "High-Contrast accessibility boost enabled" else "Standard contrast restored")
    }

    fun dismissQuickStart() {
        _quickStartDismissed.value = true
        viewModelScope.launch { settingsRepository.setQuickStartDismissed(true) }
    }

    fun replayQuickStart() {
        _quickStartDismissed.value = false
        viewModelScope.launch { settingsRepository.setQuickStartDismissed(false) }
        _currentScreen.value = AppScreen.HOME
        showNotification("Quick-Start Guide restored on Home")
    }

    fun applyAudioScene(scene: AudioScene) {
        _activeAudioScene.value = scene
        viewModelScope.launch {
            settingsRepository.setActiveAudioSceneId(scene.name)
            settingsRepository.setPreferredListeningMode(scene.listeningMode)
            settingsRepository.setGamingMode(scene.gamingMode)

            if (bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY) {
                bluetoothRepository.setListeningMode(scene.listeningMode)
                bluetoothRepository.setGamingMode(scene.gamingMode)
            }

            val matchedEq = savedEqProfiles.value.firstOrNull { it.id == scene.eqProfileId }
                ?: EqProfile.OFFICIAL_MOOD_PRESETS.firstOrNull { it.id == scene.eqProfileId }
            if (matchedEq != null) {
                _activeEqProfile.value = matchedEq
                settingsRepository.setActiveEqProfileId(matchedEq.id)
                bluetoothRepository.applyEqProfile(matchedEq)
            }

            _spatialAudioEnabled.value = scene.spatialEnabled
            _spatialRoomSize.value = scene.spatialRoomSize
            _spatialWidth.value = scene.spatialWidth
            _spatialWarmth.value = scene.spatialWarmth

            val updatedTouch = _draftTouchSettings.value.copy(
                leftConfig = scene.touchBundle.leftConfig,
                rightConfig = scene.touchBundle.rightConfig,
                isAppliedToEarbuds = bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY,
                lastAppliedTimestamp = System.currentTimeMillis()
            )
            _draftTouchSettings.value = updatedTouch
            settingsRepository.saveTouchSettings(updatedTouch)

            showNotification("Scene activated: ${scene.displayName}")
        }
    }

    fun playChannelCheck(mode: ChannelCheckMode) {
        clearError(ErrorScope.AUDIO_TOOLS)
        _lastTestedChannel.value = mode
        soundToolsEngine.playChannelCheckTone(mode, balanceTrim = _channelBalance.value)
        showNotification("Testing ${mode.label}")
    }

    fun startFrequencySweep(channel: SweepChannel) {
        clearError(ErrorScope.AUDIO_TOOLS)
        soundToolsEngine.startFrequencySweep(channel = channel, balanceTrim = _channelBalance.value)
        showNotification("Sweeping 20 Hz – 16 kHz (${channel.label})")
    }

    fun stopFrequencySweep() {
        soundToolsEngine.stop()
    }

    fun setChannelBalance(balance: Float) {
        val clamped = balance.coerceIn(-1.0f, 1.0f)
        _channelBalance.value = clamped
        viewModelScope.launch { settingsRepository.setChannelBalance(clamped) }
    }

    fun triggerLatencyPulse() {
        _lastLatencyPulseAtMs.value = System.currentTimeMillis()
        soundToolsEngine.playLatencyPulseOnce()
    }

    fun recordLatencyTap() {
        val pulseAt = _lastLatencyPulseAtMs.value
        if (pulseAt <= 0L) return
        val delta = (System.currentTimeMillis() - pulseAt).coerceIn(10L, 1200L).toInt()
        _lastLatencyPulseAtMs.value = 0L
        _latencySamplesMs.value = (_latencySamplesMs.value + delta).takeLast(6)
    }

    fun resetLatencySamples() {
        _latencySamplesMs.value = emptyList()
        _lastLatencyPulseAtMs.value = 0L
    }

    fun markCareTaskCompleted(task: CareTask) {
        val now = System.currentTimeMillis()
        _careTaskTimestamps.value = _careTaskTimestamps.value + (task.id to now)
        viewModelScope.launch { settingsRepository.markCareTaskCompleted(task.id, now) }
        showNotification("Checked off: ${task.title}")
    }

    fun clearDiagnosticsLogs() {
        bluetoothRepository.clearDiagnosticsLogs()
        showNotification("Diagnostics log cleared")
    }

    fun setLowBatteryThreshold(threshold: Int) {
        viewModelScope.launch {
            settingsRepository.setLowBatteryWarningThreshold(threshold.coerceIn(5, 50))
        }
    }

    // Find My Earbuds
    fun startLocatorChirp(side: String = "BOTH") {
        clearError(ErrorScope.AUDIO_TOOLS)
        soundToolsEngine.startLocatorChirp(side, durationSeconds = 15)
        showNotification("Playing locator alarm on $side earbud(s)")
    }

    // Ear Tip Fit Test
    fun startFitTest() {
        clearError(ErrorScope.AUDIO_TOOLS)
        _fitTestResult.value = null
        _fitTestProgress.value = 0f
        soundToolsEngine.startFitTestSweep(
            onProgress = { progress -> _fitTestProgress.value = progress },
            onFinished = { leftGood, rightGood ->
                _fitTestProgress.value = 1f
                _fitTestResult.value = Pair(leftGood, rightGood)
                val summary = if (leftGood && rightGood) "Great fit on both earbuds!" else "Adjust ear tip placement"
                showNotification("Acoustic seal test complete: $summary")
            }
        )
        showNotification("Running acoustic seal test...")
    }

    // Hearing Health
    fun setSafeVolumeLimit(enabled: Boolean) {
        _safeVolumeLimitEnabled.value = enabled
        showNotification(if (enabled) "Safe Volume Limiter active (85 dBA)" else "Volume Limiter disabled")
    }

    // Spatial Audio
    fun setSpatialAudio(enabled: Boolean, roomSize: Int = _spatialRoomSize.value, width: Int = _spatialWidth.value, warmth: Int = _spatialWarmth.value) {
        val toggled = _spatialAudioEnabled.value != enabled
        _spatialAudioEnabled.value = enabled
        _spatialRoomSize.value = roomSize.coerceIn(10, 100)
        _spatialWidth.value = width.coerceIn(10, 100)
        _spatialWarmth.value = warmth.coerceIn(0, 100)
        if (toggled) {
            showNotification(if (enabled) "Spatial Soundstage active" else "Spatial Audio disabled")
        }
    }

    fun updateSpatialParameters(roomSize: Int, width: Int, warmth: Int) {
        _spatialRoomSize.value = roomSize.coerceIn(10, 100)
        _spatialWidth.value = width.coerceIn(10, 100)
        _spatialWarmth.value = warmth.coerceIn(0, 100)
    }

    fun applySpatialRoomPreset(preset: SpatialRoomPreset) {
        _spatialAudioEnabled.value = true
        _spatialRoomSize.value = preset.roomSize
        _spatialWidth.value = preset.stageWidth
        _spatialWarmth.value = preset.warmth
        showNotification("Spatial preset: ${preset.displayName}")
    }

    fun renameEarbuds(newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) {
            showNotification("Device name cannot be empty", isError = true)
            return
        }
        val safeName = cleaned.take(28)
        viewModelScope.launch {
            when (val res = bluetoothRepository.setDeviceName(safeName)) {
                is DeviceCommandResult.Confirmed -> showNotification("Renamed to '$safeName'")
                is DeviceCommandResult.Rejected -> showNotification(res.reason, isError = true)
                else -> showNotification("Name change saved locally")
            }
        }
    }

    fun openSoundTool(mode: com.example.audio.ToolMode) {
        selectedSoundTool.value = mode
        _currentScreen.value = AppScreen.SOUND_TOOLS
    }

    fun exportCustomProfilesJson(): String {
        val customOnly = savedEqProfiles.value.filter { it.category == EqPresetCategory.CUSTOM }
        val array = org.json.JSONArray()
        for (p in customOnly) {
            val obj = org.json.JSONObject().apply {
                put("version", 1)
                put("name", p.name)
                val bandsArray = org.json.JSONArray()
                p.bands.forEach { b ->
                    bandsArray.put(org.json.JSONObject().apply {
                        put("hz", b.centerHz)
                        put("gain", b.gainDb.toDouble())
                    })
                }
                put("bands", bandsArray)
            }
            array.put(obj)
        }
        return array.toString(2)
    }

    fun importCustomProfilesJson(jsonStr: String): Boolean {
        val parsedResult = parseAndValidateEqJson(jsonStr)
        if (parsedResult.isFailure) {
            val errMsg = parsedResult.exceptionOrNull()?.message ?: "Invalid EQ profile JSON format"
            _eqImportError.value = errMsg
            showNotification(errMsg, isError = true)
            return false
        }
        val profiles = parsedResult.getOrNull().orEmpty()
        _eqImportError.value = null
        viewModelScope.launch {
            profiles.forEach { settingsRepository.saveEqProfile(it) }
            showNotification("Successfully imported ${profiles.size} custom EQ preset(s)")
        }
        return true
    }

    fun clearLocalData() {
        viewModelScope.launch {
            settingsRepository.clearLocalData()
            bluetoothRepository.disconnect()
            showNotification("All local app preferences cleared")
        }
    }

    override fun onCleared() {
        super.onCleared()
        soundToolsEngine.stop()
        hearingAssistEngine.stop()
        callMicTestEngine.stop()
    }

    companion object {
        fun parseAndValidateEqJson(jsonStr: String): Result<List<EqProfile>> {
            val trimmed = jsonStr.trim()
            if (trimmed.isEmpty()) {
                return Result.failure(IllegalArgumentException("Paste a JSON array of EQ presets first."))
            }
            return try {
                val array = org.json.JSONArray(trimmed)
                if (array.length() == 0) {
                    return Result.failure(IllegalArgumentException("JSON array is empty — no EQ presets found."))
                }
                val parsed = mutableListOf<EqProfile>()
                val baseTs = System.currentTimeMillis()
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val name = obj.optString("name", "").trim().take(32)
                    if (name.isEmpty()) {
                        return Result.failure(IllegalArgumentException("Preset #${i + 1} is missing a non-empty 'name'."))
                    }
                    val bandsArray = obj.optJSONArray("bands")
                        ?: return Result.failure(IllegalArgumentException("Preset '$name' is missing a 'bands' array."))
                    if (bandsArray.length() == 0) {
                        return Result.failure(IllegalArgumentException("Preset '$name' has an empty 'bands' array."))
                    }
                    val bands = mutableListOf<EqBand>()
                    for (j in 0 until bandsArray.length()) {
                        val bObj = bandsArray.getJSONObject(j)
                        if (!bObj.has("hz") || !bObj.has("gain")) {
                            return Result.failure(IllegalArgumentException("Band #${j + 1} in '$name' must include 'hz' and 'gain'."))
                        }
                        val hz = bObj.getInt("hz")
                        val rawGain = bObj.getDouble("gain").toFloat()
                        if (rawGain.isNaN() || rawGain.isInfinite()) {
                            return Result.failure(IllegalArgumentException("Band ${hz}Hz in '$name' has an invalid gain."))
                        }
                        bands.add(EqBand(hz, rawGain.coerceIn(-12f, 12f)))
                    }
                    parsed.add(
                        EqProfile(
                            id = "imported_${baseTs}_$i",
                            name = name,
                            category = EqPresetCategory.CUSTOM,
                            bands = bands,
                            isUserEditable = true
                        )
                    )
                }
                Result.success(parsed)
            } catch (e: Exception) {
                Result.failure(IllegalArgumentException("Malformed JSON: ${e.message ?: "check syntax and brackets"}"))
            }
        }
    }
}
