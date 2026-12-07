package com.example.viewmodel

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioProcessor
import com.example.audio.AudioRouteMonitor
import com.example.audio.CallMicTestEngine
import com.example.audio.HearingAssistEngine
import com.example.audio.HearingAssistPhase
import com.example.audio.HearingAssistService
import com.example.audio.HearingAssistSettings
import com.example.audio.RelaxationSound
import com.example.audio.SoundToolsEngine
import com.example.audio.SystemVolumeObserver
import com.example.audio.ToolMode
import com.example.bluetooth.AndroidBluetoothRepository
import com.example.bluetooth.BluetoothRepository
import com.example.bluetooth.DeviceCommandResult
import com.example.EclipseApplication
import com.example.data.ErrorLogRepository
import com.example.data.LocalFileErrorLogRepository
import com.example.data.LocalSettingsRepository
import com.example.data.SettingsRepository
import com.example.domain.AppError
import com.example.domain.ErrorLogEntry
import com.example.domain.ErrorLogSeverity
import com.example.domain.ErrorLogStatus
import com.example.domain.AudioCodecInfo
import com.example.domain.AudioScene
import com.example.domain.BatteryHealthCalculator
import com.example.domain.BatteryHealthInsights
import com.example.domain.CallVoicePreset
import com.example.domain.CareTask
import com.example.domain.ChannelCheckMode
import com.example.domain.ChargeCycleTracker
import com.example.domain.ConnectionPhase
import com.example.domain.DailyDoseLedger
import com.example.domain.DeviceAcousticProfile
import com.example.domain.DeviceTouchSettings
import com.example.domain.EarbudSide
import com.example.domain.EqBand
import com.example.domain.EqPresetCategory
import com.example.domain.EqProfile
import com.example.domain.ErrorScope
import com.example.domain.ErrorSeverity
import com.example.domain.FontScalePreference
import com.example.domain.FullBackupPayload
import com.example.domain.LinkStabilityState
import com.example.domain.ListeningMode
import com.example.domain.OfflineJsonParser
import com.example.domain.OnboardingChecklistState
import com.example.domain.OnboardingStep
import com.example.domain.ProfileAutomationRule
import com.example.domain.RecoveryActionType
import com.example.domain.SignalQualityState
import com.example.domain.SpatialRoomPreset
import com.example.domain.SweepChannel
import com.example.domain.TouchAction
import com.example.domain.TouchControlBundle
import com.example.domain.TouchGesture
import com.example.domain.VolumeHealthSnapshot
import com.example.sync.CompanionSyncBridge
import com.example.sync.SurfaceSyncCommand
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class AppScreen {
    HOME,
    SCAN,
    SOUND_SETTINGS,
    TOUCH_SETTINGS,
    HEARING_ASSIST,
    RELAXATION,
    SOUND_TOOLS,
    DIAGNOSTICS,
    ERROR_LOG,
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

sealed interface NavCommand {
    data class Navigate(val screen: AppScreen) : NavCommand
    data class SwitchTopLevelTab(val screen: AppScreen) : NavCommand
    data class SwitchStudioTab(val screen: AppScreen) : NavCommand
    data object PopBack : NavCommand
}

private val notificationIdSeq = AtomicLong(1L)

data class UserNotification(
    val id: Long = notificationIdSeq.getAndIncrement(),
    val message: String,
    val isError: Boolean = false,
    val actionLabel: String? = null,
    val actionScreen: AppScreen? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val errorLogRepository: ErrorLogRepository =
        (application as? EclipseApplication)?.errorLogRepository
            ?: LocalFileErrorLogRepository(application)

    private val errorLogCoordinator = ErrorLogCoordinator(
        scope = viewModelScope,
        repository = errorLogRepository
    )

    val errorLogs: StateFlow<List<ErrorLogEntry>> = errorLogCoordinator.logs
    val unacknowledgedCrashCount: StateFlow<Int> = errorLogCoordinator.unacknowledgedCrashCount
    val openErrorLogCount: StateFlow<Int> = errorLogCoordinator.openErrorCount

    @Volatile
    private var lastRepoErrorAtMs: Long = 0L

    val bluetoothRepository: BluetoothRepository = AndroidBluetoothRepository(
        context = application,
        coroutineScope = viewModelScope,
        onErrorEvent = { title, message, throwable ->
            lastRepoErrorAtMs = System.currentTimeMillis()
            errorLogCoordinator.captureNonFatal(
                title = title,
                message = message,
                severity = ErrorLogSeverity.ERROR,
                throwable = throwable,
                scopeName = "BLUETOOTH_GATT",
                contextAttributes = currentRuntimeContextMap(),
                isBluetoothEnabled = runCatching { bluetoothRepository.isBluetoothEnabled() }.getOrNull()
            )
        }
    )
    val settingsRepository: SettingsRepository = LocalSettingsRepository(application)
    val audioRouteMonitor = AudioRouteMonitor(application)
    val systemVolumeObserver = SystemVolumeObserver(application)
    val hearingAssistEngine = HearingAssistEngine(
        context = application,
        onAutoStopped = { HearingAssistService.stopService(application) }
    )
    val soundToolsEngine = SoundToolsEngine(application, viewModelScope)
    val callMicTestEngine = CallMicTestEngine(application)

    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _navCommands = Channel<NavCommand>(Channel.BUFFERED)
    val navCommands = _navCommands.receiveAsFlow()

    private val _notification = MutableStateFlow<UserNotification?>(null)
    val notification: StateFlow<UserNotification?> = _notification.asStateFlow()

    private val _activeError = MutableStateFlow<AppError?>(null)
    val activeError: StateFlow<AppError?> = _activeError.asStateFlow()

    private val _isModePending = MutableStateFlow(false)
    val isModePending: StateFlow<Boolean> = _isModePending.asStateFlow()

    private val _pendingListeningMode = MutableStateFlow<ListeningMode?>(null)
    val pendingListeningMode: StateFlow<ListeningMode?> = _pendingListeningMode.asStateFlow()

    private var lastAttemptedDeviceId: String? = null
    private var lastRetryCommand: (() -> Unit)? = null
    private var smartGuardAlertedThisSession = false
    private var manualDisconnectRequested = false
    private var wasConnectedReady = false
    private var lastAutoRecoveryAtMs = 0L

    val isVirtualDemoActive: StateFlow<Boolean> = bluetoothRepository.connectionState.map {
        it.deviceId == AndroidBluetoothRepository.VIRTUAL_DEVICE_ID && it.phase == ConnectionPhase.READY
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val deviceProfileCoordinator = DeviceProfileCoordinator(
        settingsRepository = settingsRepository,
        bluetoothRepository = bluetoothRepository
    )
    val rememberedDeviceProfiles: StateFlow<Map<String, DeviceAcousticProfile>> =
        deviceProfileCoordinator.rememberedDevices

    private val audioTelemetryCoordinator = AudioTelemetryCoordinator(
        scope = viewModelScope,
        settingsRepository = settingsRepository,
        volumeObserver = systemVolumeObserver,
        audioRouteMonitor = audioRouteMonitor
    )

    private val automationLinkCoordinator = AutomationLinkCoordinator(
        scope = viewModelScope,
        settingsRepository = settingsRepository,
        bluetoothRepository = bluetoothRepository,
        isVirtualDemoActive = isVirtualDemoActive
    )

    private val eqStudioCoordinator = EqStudioCoordinator(
        scope = viewModelScope,
        settingsRepository = settingsRepository,
        bluetoothRepository = bluetoothRepository,
        onProfileActivated = { snapshotActiveDeviceProfile() },
        onNotify = { msg, isErr -> showNotification(msg, isError = isErr) }
    )

    // Exposed EQ states
    val savedEqProfiles: StateFlow<List<EqProfile>> = eqStudioCoordinator.savedEqProfiles
    val activeEqProfile: StateFlow<EqProfile> = eqStudioCoordinator.activeEqProfile
    val eqImportError: StateFlow<String?> = eqStudioCoordinator.eqImportError
    val isAbBypassActive: StateFlow<Boolean> = eqStudioCoordinator.isAbBypassActive

    // Exposed Automation & Link Quality states
    val automationRules: StateFlow<List<ProfileAutomationRule>> = automationLinkCoordinator.automationRules
    val activeAutomationRule: StateFlow<ProfileAutomationRule?> = automationLinkCoordinator.activeAutomationRule
    val linkStabilityGuardEnabled: StateFlow<Boolean> = automationLinkCoordinator.linkStabilityGuardEnabled
    val signalQualityState: StateFlow<SignalQualityState> = automationLinkCoordinator.signalQualityState
    val linkStabilityState: StateFlow<LinkStabilityState> = automationLinkCoordinator.linkStabilityState
    val audioCodecInfo: StateFlow<AudioCodecInfo> = bluetoothRepository.audioCodecInfo

    // Exposed Volume & Daily Safe-Listening Dose states
    val systemVolumePercent: StateFlow<Int> = audioTelemetryCoordinator.systemVolumePercent
    val dailyDoseLedger: StateFlow<DailyDoseLedger> = audioTelemetryCoordinator.dailyDoseLedger
    val dailyNoiseDosePercent: StateFlow<Int> = audioTelemetryCoordinator.dailyNoiseDosePercent
    val safeVolumeLimitEnabled: StateFlow<Boolean> = audioTelemetryCoordinator.safeVolumeLimitEnabled
    val volumeHealthSnapshot: StateFlow<VolumeHealthSnapshot> = audioTelemetryCoordinator.volumeHealthSnapshot
    val showLoudVolumeBanner: StateFlow<Boolean> = audioTelemetryCoordinator.shouldShowLoudVolumeBanner

    // Touch controls draft
    private val _draftTouchSettings = MutableStateFlow(DeviceTouchSettings())
    val draftTouchSettings: StateFlow<DeviceTouchSettings> = _draftTouchSettings.asStateFlow()

    val savedTouchSettings = settingsRepository.savedTouchSettings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        DeviceTouchSettings()
    )

    // Preselected Sound Tool tab (Clean Dust vs Drain Moisture)
    val selectedSoundTool = MutableStateFlow(ToolMode.CLEAN_DUST)

    // Audio Enhancements (Bass Boost & Spatial Virtualizer)
    private val _bassBoostEnabled = MutableStateFlow(false)
    val bassBoostEnabled: StateFlow<Boolean> = _bassBoostEnabled.asStateFlow()
    private val _bassBoostLevel = MutableStateFlow(50)
    val bassBoostLevel: StateFlow<Int> = _bassBoostLevel.asStateFlow()

    private val _virtualizerEnabled = MutableStateFlow(false)
    val virtualizerEnabled: StateFlow<Boolean> = _virtualizerEnabled.asStateFlow()
    private val _virtualizerLevel = MutableStateFlow(50)
    val virtualizerLevel: StateFlow<Int> = _virtualizerLevel.asStateFlow()

    // ANC Fine-Tuning
    private val _ancStrengthPercent = MutableStateFlow(85)
    val ancStrengthPercent: StateFlow<Int> = _ancStrengthPercent.asStateFlow()
    private val _windNoiseReductionEnabled = MutableStateFlow(false)
    val windNoiseReductionEnabled: StateFlow<Boolean> = _windNoiseReductionEnabled.asStateFlow()

    // Battery Health Cycle Insights & Smart Charging Guard
    private val _chargeCycleCount = MutableStateFlow(14)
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
        BatteryHealthCalculator.compute(14, null, null, null, true)
    )

    // Sleep Soundscape Auto Fade-Out & Call Voice Clarity
    private val _sleepAutoFadeEnabled = MutableStateFlow(true)
    val sleepAutoFadeEnabled: StateFlow<Boolean> = _sleepAutoFadeEnabled.asStateFlow()
    private val _activeCallVoicePreset = MutableStateFlow(CallVoicePreset.CRISP_VOICE)
    val activeCallVoicePreset: StateFlow<CallVoicePreset> = _activeCallVoicePreset.asStateFlow()

    // Visual Theme & Typography Customization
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
    private val _fontScalePreference = MutableStateFlow(FontScalePreference.STANDARD)
    val fontScalePreference: StateFlow<FontScalePreference> = _fontScalePreference.asStateFlow()

    // Onboarding & Fit Reminders
    private val _quickStartDismissed = MutableStateFlow(false)
    val quickStartDismissed: StateFlow<Boolean> = _quickStartDismissed.asStateFlow()
    private val _onboardingState = MutableStateFlow(OnboardingChecklistState())
    val onboardingState: StateFlow<OnboardingChecklistState> = _onboardingState.asStateFlow()
    private val _fitReminderSnoozed = MutableStateFlow(false)
    val fitReminderSnoozed: StateFlow<Boolean> = _fitReminderSnoozed.asStateFlow()

    // Active Audio Scene & Pinned Context
    private val _activeAudioScene = MutableStateFlow<AudioScene?>(null)
    val activeAudioScene: StateFlow<AudioScene?> = _activeAudioScene.asStateFlow()
    private val _activeActivityContext = MutableStateFlow<String?>(null)
    val activeActivityContext: StateFlow<String?> = _activeActivityContext.asStateFlow()

    // Channel Balance & Tap Latency
    private val _channelBalance = MutableStateFlow(0.0f)
    val channelBalance: StateFlow<Float> = _channelBalance.asStateFlow()
    private val _lastTestedChannel = MutableStateFlow<ChannelCheckMode?>(null)
    val lastTestedChannel: StateFlow<ChannelCheckMode?> = _lastTestedChannel.asStateFlow()
    private val _latencySamplesMs = MutableStateFlow<List<Int>>(emptyList())
    val latencySamplesMs: StateFlow<List<Int>> = _latencySamplesMs.asStateFlow()
    private val _lastLatencyPulseAtMs = MutableStateFlow(0L)
    val lastLatencyPulseAtMs: StateFlow<Long> = _lastLatencyPulseAtMs.asStateFlow()

    // Care Checklist & Relaxation Timer
    private val _careTaskTimestamps = MutableStateFlow<Map<String, Long>>(emptyMap())
    val careTaskTimestamps: StateFlow<Map<String, Long>> = _careTaskTimestamps.asStateFlow()
    private val _selectedRelaxationMinutes = MutableStateFlow(10)
    val selectedRelaxationMinutes: StateFlow<Int> = _selectedRelaxationMinutes.asStateFlow()

    // Spatial Audio Soundstage Studio
    private val _spatialAudioEnabled = MutableStateFlow(false)
    val spatialAudioEnabled: StateFlow<Boolean> = _spatialAudioEnabled.asStateFlow()
    private val _spatialRoomSize = MutableStateFlow(50)
    val spatialRoomSize: StateFlow<Int> = _spatialRoomSize.asStateFlow()
    private val _spatialWidth = MutableStateFlow(65)
    val spatialWidth: StateFlow<Int> = _spatialWidth.asStateFlow()
    private val _spatialWarmth = MutableStateFlow(40)
    val spatialWarmth: StateFlow<Int> = _spatialWarmth.asStateFlow()

    // Ear Tip Fit Test
    private val _fitTestResult = MutableStateFlow<Pair<Boolean, Boolean>?>(null)
    val fitTestResult: StateFlow<Pair<Boolean, Boolean>?> = _fitTestResult.asStateFlow()
    private val _fitTestProgress = MutableStateFlow(0f)
    val fitTestProgress: StateFlow<Float> = _fitTestProgress.asStateFlow()

    // Launch Auto-Reconnect & Hearing Assist EQ Presence Sync
    private val _autoReconnectOnLaunch = MutableStateFlow(false)
    val autoReconnectOnLaunch: StateFlow<Boolean> = _autoReconnectOnLaunch.asStateFlow()
    private val _hearingAssistEqSyncEnabled = MutableStateFlow(false)
    val hearingAssistEqSyncEnabled: StateFlow<Boolean> = _hearingAssistEqSyncEnabled.asStateFlow()

    init {
        (getApplication<Application>() as? EclipseApplication)?.runtimeContextSnapshotProvider = {
            currentRuntimeContextMap() to runCatching { bluetoothRepository.isBluetoothEnabled() }.getOrNull()
        }

        viewModelScope.launch { settingsRepository.appTheme.collect { _activeTheme.value = it } }
        viewModelScope.launch { settingsRepository.appearanceMode.collect { _appearanceMode.value = it } }
        viewModelScope.launch { settingsRepository.amoledDarkEnabled.collect { _amoledDarkEnabled.value = it } }
        viewModelScope.launch { settingsRepository.dynamicColorEnabled.collect { _dynamicColorEnabled.value = it } }
        viewModelScope.launch { settingsRepository.earbudFinish.collect { _earbudFinish.value = it } }
        viewModelScope.launch { settingsRepository.darkScheduleEnabled.collect { _darkScheduleEnabled.value = it } }
        viewModelScope.launch { settingsRepository.darkScheduleStartHour.collect { _darkScheduleStartHour.value = it } }
        viewModelScope.launch { settingsRepository.darkScheduleEndHour.collect { _darkScheduleEndHour.value = it } }
        viewModelScope.launch { settingsRepository.highContrastEnabled.collect { _highContrastEnabled.value = it } }
        viewModelScope.launch { settingsRepository.fontScalePreference.collect { _fontScalePreference.value = it } }
        viewModelScope.launch { settingsRepository.quickStartDismissed.collect { _quickStartDismissed.value = it } }
        viewModelScope.launch { settingsRepository.onboardingState.collect { _onboardingState.value = it } }
        viewModelScope.launch {
            settingsRepository.automationRules.collect { automationLinkCoordinator.updateStoredRules(it) }
        }
        viewModelScope.launch {
            settingsRepository.linkStabilityGuardEnabled.collect {
                automationLinkCoordinator.updateLinkGuardEnabled(it)
            }
        }
        viewModelScope.launch {
            settingsRepository.deviceProfiles.collect { profiles ->
                deviceProfileCoordinator.updateStoredProfiles(profiles)
                profiles.values.forEach { profile ->
                    errorLogCoordinator.registerSensitiveAlias(profile.deviceName)
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.lastConnectedDeviceName.collect { savedName ->
                errorLogCoordinator.registerSensitiveAlias(savedName)
            }
        }
        viewModelScope.launch { settingsRepository.channelBalance.collect { _channelBalance.value = it } }
        viewModelScope.launch { settingsRepository.careTaskTimestamps.collect { _careTaskTimestamps.value = it } }
        viewModelScope.launch { settingsRepository.ancStrengthPercent.collect { _ancStrengthPercent.value = it } }
        viewModelScope.launch { settingsRepository.windNoiseReductionEnabled.collect { _windNoiseReductionEnabled.value = it } }
        viewModelScope.launch { settingsRepository.chargeCycleCount.collect { _chargeCycleCount.value = it } }
        viewModelScope.launch { settingsRepository.smartChargeGuardEnabled.collect { _smartChargeGuardEnabled.value = it } }
        viewModelScope.launch { settingsRepository.sleepAutoFadeEnabled.collect { _sleepAutoFadeEnabled.value = it } }
        viewModelScope.launch { settingsRepository.bassBoostEnabled.collect { _bassBoostEnabled.value = it } }
        viewModelScope.launch { settingsRepository.bassBoostLevel.collect { _bassBoostLevel.value = it } }
        viewModelScope.launch { settingsRepository.virtualizerEnabled.collect { _virtualizerEnabled.value = it } }
        viewModelScope.launch { settingsRepository.virtualizerLevel.collect { _virtualizerLevel.value = it } }
        viewModelScope.launch { settingsRepository.spatialAudioEnabled.collect { _spatialAudioEnabled.value = it } }
        viewModelScope.launch { settingsRepository.spatialRoomSize.collect { _spatialRoomSize.value = it } }
        viewModelScope.launch { settingsRepository.spatialWidth.collect { _spatialWidth.value = it } }
        viewModelScope.launch { settingsRepository.spatialWarmth.collect { _spatialWarmth.value = it } }
        viewModelScope.launch { settingsRepository.autoReconnectOnLaunch.collect { _autoReconnectOnLaunch.value = it } }
        viewModelScope.launch { settingsRepository.hearingAssistEqSyncEnabled.collect { _hearingAssistEqSyncEnabled.value = it } }
        viewModelScope.launch {
            settingsRepository.callVoicePresetName.collect { savedName ->
                CallVoicePreset.entries.firstOrNull { it.name == savedName }?.let { _activeCallVoicePreset.value = it }
            }
        }
        viewModelScope.launch {
            settingsRepository.activeAudioSceneId.collect { savedId ->
                _activeAudioScene.value = savedId?.let { id -> AudioScene.entries.firstOrNull { it.name == id } }
            }
        }
        viewModelScope.launch {
            savedTouchSettings.collect { _draftTouchSettings.value = it }
        }

        // Keep Hearing Assist stereo L/R balance & EQ 2-8 kHz clarity curve synced
        viewModelScope.launch {
            combine(
                _channelBalance,
                activeEqProfile,
                _hearingAssistEqSyncEnabled
            ) { balance, eq, syncEnabled ->
                val presence = if (syncEnabled) AudioProcessor.computeEqPresenceBoostDb(eq.bands) else 0.0f
                balance to presence
            }.collect { (balance, presence) ->
                val current = hearingAssistEngine.settings.value
                if (current.channelBalance != balance || current.presenceBoostDb != presence) {
                    hearingAssistEngine.updateSettings(
                        current.copy(
                            channelBalance = balance,
                            presenceBoostDb = presence
                        )
                    )
                }
            }
        }

        // Optional auto-reconnect to last paired physical earbuds on launch
        viewModelScope.launch {
            val shouldReconnect = settingsRepository.autoReconnectOnLaunch.first()
            val lastAddr = settingsRepository.lastConnectedDeviceAddress.first()
            if (shouldReconnect &&
                !lastAddr.isNullOrBlank() &&
                lastAddr != AndroidBluetoothRepository.VIRTUAL_DEVICE_ID &&
                bluetoothRepository.connectionState.value.phase == ConnectionPhase.DISCONNECTED &&
                bluetoothRepository.isBluetoothEnabled() &&
                hasBleConnectPermissionForAutoReconnect()
            ) {
                errorLogCoordinator.recordBreadcrumb("Auto-reconnecting last earbuds on launch")
                connectDevice(lastAddr)
            }
        }

        // Automatic battery charge-cycle estimation from positive battery deltas while connected
        viewModelScope.launch {
            var trackedDeviceId: String? = null
            var previousAvgPercent: Int? = null
            combine(
                bluetoothRepository.connectionState,
                bluetoothRepository.batteryState
            ) { conn, batt -> conn to batt }.collect { (conn, batt) ->
                val isPhysicalReady = conn.phase == ConnectionPhase.READY &&
                    !conn.deviceId.isNullOrBlank() &&
                    conn.deviceId != AndroidBluetoothRepository.VIRTUAL_DEVICE_ID
                if (!isPhysicalReady) {
                    trackedDeviceId = null
                    previousAvgPercent = null
                    return@collect
                }
                val deviceId = conn.deviceId
                if (trackedDeviceId != deviceId) {
                    trackedDeviceId = deviceId
                    previousAvgPercent = null
                }
                val budValues = listOfNotNull(batt.left.valueOrNull(), batt.right.valueOrNull())
                if (budValues.isEmpty()) return@collect
                val currentAvg = budValues.average().toInt()
                val prev = previousAvgPercent
                previousAvgPercent = currentAvg
                if (prev != null && currentAvg > prev) {
                    val pending = settingsRepository.pendingChargePercent.first()
                    val delta = ChargeCycleTracker.accumulate(
                        previousAveragePercent = prev,
                        currentAveragePercent = currentAvg,
                        pendingChargePercent = pending
                    )
                    if (delta.nextPendingChargePercent != pending) {
                        settingsRepository.setPendingChargePercent(delta.nextPendingChargePercent)
                    }
                    if (delta.cyclesGained > 0) {
                        settingsRepository.incrementChargeCycleCount(delta.cyclesGained)
                        errorLogCoordinator.recordBreadcrumb("Auto-logged +${delta.cyclesGained} battery charge cycle(s)")
                    }
                }
            }
        }

        // Connection lifecycle, per-earbud profile memory hydration & link dropout recovery
        viewModelScope.launch {
            bluetoothRepository.connectionState.collect { conn ->
                errorLogCoordinator.registerSensitiveAlias(conn.deviceName)
                when (conn.phase) {
                    ConnectionPhase.ERROR -> {
                        wasConnectedReady = false
                        deviceProfileCoordinator.clearSessionHydration()
                        val msg = conn.message ?: "Unable to connect to earbuds."
                        val needsPermission = msg.contains("permission", ignoreCase = true)
                        val alreadyLoggedByRepo = System.currentTimeMillis() - lastRepoErrorAtMs < 1500L
                        reportError(
                            AppError(
                                title = "Bluetooth Connection Issue",
                                message = msg,
                                severity = ErrorSeverity.ERROR,
                                recoveryLabel = if (needsPermission) "Grant Permission" else "Retry Scan",
                                recoveryAction = if (needsPermission) RecoveryActionType.REQUEST_BLE_PERMISSION else RecoveryActionType.RETRY_SCAN,
                                scope = ErrorScope.SCAN
                            ),
                            recordToErrorLog = !alreadyLoggedByRepo
                        )
                    }
                    ConnectionPhase.READY -> {
                        clearError(ErrorScope.SCAN)
                        smartGuardAlertedThisSession = false
                        wasConnectedReady = true
                        manualDisconnectRequested = false
                        conn.deviceId?.let { id ->
                            settingsRepository.setLastConnectedDevice(id, conn.deviceName ?: "Ronin Eclipse")
                        }
                        settingsRepository.markOnboardingStepCompleted(OnboardingStep.PAIR_OR_DEMO)
                        bluetoothRepository.refreshAudioCodec()

                        val hydrated = deviceProfileCoordinator.hydrateForConnectedDevice(
                            rawAddress = conn.deviceId,
                            deviceName = conn.deviceName,
                            availableEqProfiles = savedEqProfiles.value,
                            fallbackMode = bluetoothRepository.currentListeningMode.value ?: ListeningMode.ANC,
                            fallbackAncStrength = _ancStrengthPercent.value,
                            fallbackWind = _windNoiseReductionEnabled.value,
                            fallbackEqId = activeEqProfile.value.id,
                            fallbackFinish = _earbudFinish.value,
                            fallbackBassBoostEnabled = _bassBoostEnabled.value,
                            fallbackBassBoostLevel = _bassBoostLevel.value,
                            fallbackVirtualizerEnabled = _virtualizerEnabled.value,
                            fallbackVirtualizerLevel = _virtualizerLevel.value,
                            fallbackSpatialAudioEnabled = _spatialAudioEnabled.value,
                            fallbackSpatialRoomSize = _spatialRoomSize.value,
                            fallbackSpatialWidth = _spatialWidth.value,
                            fallbackSpatialWarmth = _spatialWarmth.value,
                            onApplyHydrated = { saved ->
                                _ancStrengthPercent.value = saved.ancStrengthPercent
                                _windNoiseReductionEnabled.value = saved.windNoiseReduction
                                _earbudFinish.value = saved.earbudFinish
                                _bassBoostEnabled.value = saved.bassBoostEnabled
                                _bassBoostLevel.value = saved.bassBoostLevel
                                _virtualizerEnabled.value = saved.virtualizerEnabled
                                _virtualizerLevel.value = saved.virtualizerLevel
                                _spatialAudioEnabled.value = saved.spatialAudioEnabled
                                _spatialRoomSize.value = saved.spatialRoomSize
                                _spatialWidth.value = saved.spatialWidth
                                _spatialWarmth.value = saved.spatialWarmth
                                savedEqProfiles.value.firstOrNull { it.id == saved.eqProfileId }?.let { eq ->
                                    eqStudioCoordinator.setActiveProfileDirect(eq)
                                }
                            }
                        )
                        if (hydrated != null) {
                            if (!audioTelemetryCoordinator.isInVoiceCall()) {
                                automationLinkCoordinator.manualRuleOverrideUntilMs =
                                    System.currentTimeMillis() + 60_000L
                            }
                            showNotification("Loaded saved profile for ${hydrated.deviceName} (${hydrated.listeningMode.displayName})")
                        }
                        evaluateAndApplyAutomationRule()
                    }
                    ConnectionPhase.DISCONNECTED -> {
                        smartGuardAlertedThisSession = false
                        deviceProfileCoordinator.clearSessionHydration()
                        val droppedUnexpectedly = wasConnectedReady && !manualDisconnectRequested
                        wasConnectedReady = false
                        manualDisconnectRequested = false
                        automationLinkCoordinator.clearActiveRule()
                        if (droppedUnexpectedly && linkStabilityGuardEnabled.value) {
                            val target = lastAttemptedDeviceId
                            val now = System.currentTimeMillis()
                            if (target != null && target != AndroidBluetoothRepository.VIRTUAL_DEVICE_ID && now - lastAutoRecoveryAtMs > 15_000L) {
                                lastAutoRecoveryAtMs = now
                                automationLinkCoordinator.triggerUnexpectedDropoutRecovery(target) {
                                    showNotification("Link Guard: Unexpected drop detected — attempting reconnect…")
                                }
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }

        // Smart Charge Guard threshold monitor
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

        // Inline engine errors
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

        // Sync foreground service notification "Stop Assist" action back into engine state
        viewModelScope.launch {
            HearingAssistService.stopRequests.collect {
                if (hearingAssistEngine.phase.value != HearingAssistPhase.STOPPED) {
                    hearingAssistEngine.stop()
                    showNotification("Hearing Assist stopped from notification")
                }
            }
        }

        // Prevent speaker feedback howl if Bluetooth/wired headset disconnects during live mic playback
        viewModelScope.launch {
            var wasHeadsetConnected = false
            audioRouteMonitor.routeState.collect { route ->
                val isHeadsetNow = route.isBluetoothHeadsetConnected || route.isWiredHeadsetConnected
                if (wasHeadsetConnected && !isHeadsetNow) {
                    if (hearingAssistEngine.phase.value == HearingAssistPhase.RUNNING ||
                        hearingAssistEngine.phase.value == HearingAssistPhase.PREPARING_AUDIO
                    ) {
                        stopHearingAssist()
                        errorLogCoordinator.captureNonFatal(
                            title = "Audio Route Disconnected",
                            message = "Headset disconnected during Hearing Assist — paused playback to protect against speaker feedback.",
                            severity = ErrorLogSeverity.WARNING,
                            scopeName = "AUDIO_ROUTE",
                            contextAttributes = currentRuntimeContextMap(),
                            isBluetoothEnabled = runCatching { bluetoothRepository.isBluetoothEnabled() }.getOrNull()
                        )
                        showNotification(
                            message = "Headset disconnected — paused Hearing Assist to prevent speaker feedback",
                            isError = true,
                            recordErrorLog = false
                        )
                    } else if (callMicTestEngine.phase.value == HearingAssistPhase.RUNNING &&
                        callMicTestEngine.monitorEnabled.value
                    ) {
                        callMicTestEngine.setMonitorEnabled(false)
                        showNotification(
                            message = "Headset disconnected — muted live mic monitor to prevent speaker feedback",
                            isError = true,
                            recordErrorLog = false
                        )
                    }
                }
                wasHeadsetConnected = isHeadsetNow
            }
        }

        // Widget & Quick Settings Tile commands
        viewModelScope.launch {
            CompanionSyncBridge.commands.collect { cmd ->
                when (cmd) {
                    is SurfaceSyncCommand.SetListeningMode -> {
                        automationLinkCoordinator.manualRuleOverrideUntilMs = System.currentTimeMillis() + 30 * 60 * 1000L
                        selectListeningMode(cmd.mode)
                    }
                    is SurfaceSyncCommand.ApplyScene -> {
                        automationLinkCoordinator.manualRuleOverrideUntilMs = System.currentTimeMillis() + 30 * 60 * 1000L
                        applyAudioScene(cmd.scene)
                    }
                    is SurfaceSyncCommand.RequestRefresh -> triggerLinkRefresh()
                }
            }
        }

        // Keep widget & Quick Settings tile synced with live telemetry
        viewModelScope.launch {
            combine(
                combine(
                    bluetoothRepository.connectionState,
                    bluetoothRepository.batteryState,
                    bluetoothRepository.currentListeningMode
                ) { conn, batt, mode -> Triple(conn, batt, mode) },
                combine(
                    _activeAudioScene,
                    activeEqProfile,
                    audioCodecInfo,
                    signalQualityState
                ) { scene, eq, codec, sig ->
                    SurfaceSyncExtras(scene = scene, eq = eq, codec = codec, signal = sig)
                }
            ) { (conn, batt, mode), extras ->
                com.example.widget.EclipseAppWidgetProvider.syncFromApp(
                    context = getApplication(),
                    isConnected = conn.phase == ConnectionPhase.READY,
                    deviceName = conn.deviceName,
                    leftBattery = batt.left.valueOrNull(),
                    rightBattery = batt.right.valueOrNull(),
                    caseBattery = batt.case.valueOrNull(),
                    activeModeName = mode?.name,
                    isVirtualDemo = conn.deviceId == AndroidBluetoothRepository.VIRTUAL_DEVICE_ID &&
                        conn.phase == ConnectionPhase.READY,
                    activeSceneName = extras.scene?.name,
                    eqName = extras.eq.name,
                    codecLabel = extras.codec.codecName,
                    signalLabel = extras.signal.band.label
                )
            }.collect {}
        }

        // Periodic dose ticking, A2DP codec refresh & automation evaluation (RSSI now polls directly inside AndroidBluetoothRepository)
        viewModelScope.launch {
            while (isActive) {
                val isReady = bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY
                audioTelemetryCoordinator.refreshVolumeNow()
                audioTelemetryCoordinator.tickDailyDose(isConnectedReady = isReady)
                if (isReady) {
                    bluetoothRepository.refreshAudioCodec()
                    evaluateAndApplyAutomationRule()
                }
                delay(4_500L)
            }
        }
    }

    // Navigation API (backed by MainActivity NavController + Predictive Back)
    fun navigateTo(screen: AppScreen) {
        cleanupTransientAudioOnLeave(targetScreen = screen, forceStopTransient = false)
        _navCommands.trySend(NavCommand.Navigate(screen))
    }

    fun navigateTopLevelTab(screen: AppScreen) {
        cleanupTransientAudioOnLeave(targetScreen = screen, forceStopTransient = false)
        _navCommands.trySend(NavCommand.SwitchTopLevelTab(screen))
    }

    fun navigateStudioTab(screen: AppScreen) {
        cleanupTransientAudioOnLeave(targetScreen = screen, forceStopTransient = false)
        _navCommands.trySend(NavCommand.SwitchStudioTab(screen))
    }

    fun navigateBack() {
        cleanupTransientAudioOnLeave(targetScreen = AppScreen.HOME, forceStopTransient = true)
        _navCommands.trySend(NavCommand.PopBack)
    }

    fun onScreenEntered(screen: AppScreen) {
        cleanupTransientAudioOnLeave(targetScreen = screen, forceStopTransient = false)
        if (_currentScreen.value != screen) {
            errorLogCoordinator.recordBreadcrumb("Navigated to ${screen.name}")
        }
        _currentScreen.value = screen
    }

    private fun cleanupTransientAudioOnLeave(targetScreen: AppScreen, forceStopTransient: Boolean = false) {
        if ((forceStopTransient && _currentScreen.value == AppScreen.CALL_VOICE_STUDIO) ||
            targetScreen != AppScreen.CALL_VOICE_STUDIO
        ) {
            callMicTestEngine.stop()
        }
        val mode = soundToolsEngine.currentMode.value
        val shouldStopSound = when (mode) {
            ToolMode.IDLE, ToolMode.RELAXATION -> false
            ToolMode.CLEAN_DUST, ToolMode.DRAIN_MOISTURE -> forceStopTransient || targetScreen != AppScreen.SOUND_TOOLS
            ToolMode.FREQUENCY_SWEEP, ToolMode.CHANNEL_CHECK -> forceStopTransient || targetScreen != AppScreen.CHANNEL_LATENCY
            ToolMode.FIT_TEST -> forceStopTransient || targetScreen != AppScreen.FIT_TEST
            ToolMode.FIND_MY_EARBUDS -> forceStopTransient || targetScreen != AppScreen.FIND_MY_EARBUDS
            ToolMode.HEARING_CALIBRATION -> forceStopTransient || targetScreen != AppScreen.EQUALIZER
        }
        if (shouldStopSound) {
            soundToolsEngine.stop()
        }
    }

    fun refreshSystemVolume() {
        audioTelemetryCoordinator.refreshVolumeNow()
    }

    fun capMediaVolumeToSafeLevel() {
        val result = audioTelemetryCoordinator.capVolumeToSafeLevelWithStatus(70)
        if (result.applied) {
            showNotification("Media volume capped safely at ${result.volumePercent}% (WHO comfort threshold)")
        } else {
            showNotification(
                message = result.failureReason ?: "Unable to adjust system media volume",
                isError = true,
                recordErrorLog = false
            )
        }
    }

    fun dismissLoudVolumeWarning() {
        audioTelemetryCoordinator.dismissLoudVolumeBanner()
    }

    fun syncListeningModeFromSystem() {
        audioTelemetryCoordinator.refreshVolumeNow()
        val ctx = getApplication<Application>()
        if (CompanionSyncBridge.hasPendingSurfaceSync(ctx)) {
            val snap = CompanionSyncBridge.readSnapshot(ctx)
            CompanionSyncBridge.clearPendingSurfaceSync(ctx)
            val isReady = bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY
            if (isReady) {
                val currentMode = bluetoothRepository.currentListeningMode.value
                if (snap.activeScene != null && snap.activeScene != _activeAudioScene.value) {
                    applyAudioScene(snap.activeScene)
                } else if (currentMode != snap.activeMode) {
                    selectListeningMode(snap.activeMode)
                }
            }
        }
        if (bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY) {
            viewModelScope.launch {
                bluetoothRepository.refreshAudioCodec()
                evaluateAndApplyAutomationRule()
            }
        }
    }

    fun stopForegroundAudioMonitors() {
        if (soundToolsEngine.currentMode.value != ToolMode.RELAXATION) {
            soundToolsEngine.stop()
        }
        callMicTestEngine.stop()
    }

    fun showNotification(
        message: String,
        isError: Boolean = false,
        recordErrorLog: Boolean = true,
        actionLabel: String? = null,
        actionScreen: AppScreen? = null
    ) {
        _notification.value = UserNotification(
            message = message,
            isError = isError,
            actionLabel = actionLabel,
            actionScreen = actionScreen
        )
        if (isError && recordErrorLog) {
            val inferredSeverity = if (
                message.contains("fail", ignoreCase = true) ||
                message.contains("reject", ignoreCase = true) ||
                message.contains("error", ignoreCase = true)
            ) {
                ErrorLogSeverity.ERROR
            } else {
                ErrorLogSeverity.WARNING
            }
            errorLogCoordinator.captureNonFatal(
                title = if (inferredSeverity == ErrorLogSeverity.ERROR) "Operation Failed" else "Action Warning",
                message = message,
                severity = inferredSeverity,
                scopeName = _currentScreen.value.name,
                contextAttributes = currentRuntimeContextMap(),
                isBluetoothEnabled = runCatching { bluetoothRepository.isBluetoothEnabled() }.getOrNull()
            )
        }
    }

    fun dismissNotification() {
        _notification.value = null
    }

    fun reportError(error: AppError, recordToErrorLog: Boolean = true) {
        _activeError.value = error
        if (recordToErrorLog) {
            errorLogCoordinator.captureAppError(
                error = error,
                contextAttributes = currentRuntimeContextMap(),
                isBluetoothEnabled = runCatching { bluetoothRepository.isBluetoothEnabled() }.getOrNull()
            )
        }
    }

    fun markErrorLogStatus(entryId: String, status: ErrorLogStatus) {
        errorLogCoordinator.markStatus(entryId, status)
        showNotification(if (status == ErrorLogStatus.RESOLVED) "Marked log entry resolved" else "Reopened log entry")
    }

    fun clearResolvedErrorLogs() {
        errorLogCoordinator.clearResolved()
        showNotification("Cleared resolved error logs")
    }

    fun clearAllErrorLogs() {
        errorLogCoordinator.clearAll()
        showNotification("Cleared all local error logs")
    }

    fun acknowledgeCrashLogs() {
        errorLogCoordinator.acknowledgeCrashes()
    }

    fun exportErrorLogsJson(entries: List<ErrorLogEntry> = errorLogs.value): String =
        errorLogCoordinator.exportAsJson(entries)

    fun exportErrorLogsText(entries: List<ErrorLogEntry> = errorLogs.value): String =
        errorLogCoordinator.exportAsText(entries)

    private fun currentRuntimeContextMap(): Map<String, String> {
        val conn = bluetoothRepository.connectionState.value
        val route = audioRouteMonitor.routeState.value
        return linkedMapOf(
            "screen" to _currentScreen.value.name,
            "connectionPhase" to conn.phase.name,
            "audioRoute" to route.currentRouteName,
            "soundToolMode" to soundToolsEngine.currentMode.value.name,
            "hearingAssist" to hearingAssistEngine.phase.value.name,
            "isVirtualDemo" to isVirtualDemoActive.value.toString()
        )
    }

    fun clearError(scope: ErrorScope? = null) {
        val current = _activeError.value ?: return
        if (scope == null || current.scope == scope || current.scope == ErrorScope.GLOBAL) {
            _activeError.value = null
        }
        soundToolsEngine.clearError()
        callMicTestEngine.clearError()
    }

    fun clearEqImportError() = eqStudioCoordinator.clearEqImportError()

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

    // Scanning & Pairing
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
        viewModelScope.launch { bluetoothRepository.startScan() }
    }

    fun stopBleScan() {
        viewModelScope.launch { bluetoothRepository.stopScan() }
    }

    fun connectDevice(deviceId: String) {
        val cleaned = deviceId.trim()
        errorLogCoordinator.recordBreadcrumb("Initiated Bluetooth device connection")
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
                if (state.phase == ConnectionPhase.READY) {
                    settingsRepository.setLastConnectedDevice(cleaned, state.deviceName ?: "Ronin Eclipse")
                }
                navigateTopLevelTab(AppScreen.HOME)
            } else {
                // ConnectionPhase.ERROR collector already reports & logs repository errors
                val shouldLogHere = state.phase == ConnectionPhase.DISCONNECTED &&
                    (System.currentTimeMillis() - lastRepoErrorAtMs >= 1500L)
                reportError(
                    AppError(
                        title = "Connection Failed",
                        message = state.message ?: "Could not establish a GATT connection with that device.",
                        severity = ErrorSeverity.ERROR,
                        recoveryLabel = "Retry",
                        recoveryAction = RecoveryActionType.RETRY_CONNECT,
                        scope = ErrorScope.SCAN
                    ),
                    recordToErrorLog = shouldLogHere
                )
            }
        }
    }

    fun connectVirtualDemoDevice() {
        clearError(ErrorScope.SCAN)
        errorLogCoordinator.recordBreadcrumb("Launched Virtual Emulator Mode")
        lastAttemptedDeviceId = AndroidBluetoothRepository.VIRTUAL_DEVICE_ID
        viewModelScope.launch {
            bluetoothRepository.connect(AndroidBluetoothRepository.VIRTUAL_DEVICE_ID)
            settingsRepository.setLastConnectedDevice(
                AndroidBluetoothRepository.VIRTUAL_DEVICE_ID,
                AndroidBluetoothRepository.VIRTUAL_DEVICE_NAME
            )
            showNotification("Connected to Virtual Ronin Eclipse (Emulator Test Mode)")
            navigateTopLevelTab(AppScreen.HOME)
        }
    }

    fun disconnectDevice() {
        manualDisconnectRequested = true
        viewModelScope.launch {
            bluetoothRepository.disconnect()
            showNotification("Disconnected from earbuds")
        }
    }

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
        errorLogCoordinator.recordBreadcrumb("Selected listening mode: ${mode.displayName}")
        automationLinkCoordinator.manualRuleOverrideUntilMs = System.currentTimeMillis() + 30 * 60 * 1000L
        lastRetryCommand = { selectListeningMode(mode) }
        viewModelScope.launch {
            _isModePending.value = true
            _pendingListeningMode.value = mode
            when (val res = bluetoothRepository.setListeningMode(mode)) {
                is DeviceCommandResult.Confirmed -> {
                    clearError(ErrorScope.HOME)
                    settingsRepository.setPreferredListeningMode(mode)
                    snapshotActiveDeviceProfile()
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
                    showNotification(res.reason, isError = true, recordErrorLog = false)
                }
                is DeviceCommandResult.Unsupported -> showNotification(res.reason, isError = true)
                is DeviceCommandResult.SentButUnconfirmed -> showNotification(res.description)
            }
            _isModePending.value = false
            _pendingListeningMode.value = null
        }
    }

    fun setAncTuning(strengthPercent: Int, windReduction: Boolean) {
        val clamped = strengthPercent.coerceIn(25, 100)
        _ancStrengthPercent.value = clamped
        _windNoiseReductionEnabled.value = windReduction
        lastRetryCommand = { setAncTuning(clamped, windReduction) }
        viewModelScope.launch {
            settingsRepository.setAncStrengthPercent(clamped)
            settingsRepository.setWindNoiseReductionEnabled(windReduction)
            snapshotActiveDeviceProfile()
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

    // EQ Delegates
    fun updateActiveEqBand(centerHz: Int, gainDb: Float) = eqStudioCoordinator.updateActiveEqBand(centerHz, gainDb)
    fun selectEqProfile(profile: EqProfile) = eqStudioCoordinator.selectEqProfile(profile)
    fun resetActiveEqProfile() = eqStudioCoordinator.resetActiveEqProfile()
    fun saveCustomEqProfile(name: String) = eqStudioCoordinator.saveCustomEqProfile(name)
    fun deleteCustomEqProfile(profileId: String) = eqStudioCoordinator.deleteCustomEqProfile(profileId)
    fun duplicateEqProfile(profile: EqProfile) = eqStudioCoordinator.duplicateEqProfile(profile)
    fun renameCustomEqProfile(profileId: String, newName: String) = eqStudioCoordinator.renameCustomEqProfile(profileId, newName)
    fun toggleAbBypass() = eqStudioCoordinator.toggleAbBypass()
    fun applyHearingTestCompensation(testResults: Map<Int, Float>) = eqStudioCoordinator.applyHearingTestCompensation(testResults)

    fun setBassBoost(enabled: Boolean, level: Int = _bassBoostLevel.value) {
        val clamped = level.coerceIn(0, 100)
        _bassBoostEnabled.value = enabled
        _bassBoostLevel.value = clamped
        viewModelScope.launch {
            settingsRepository.setBassBoostSettings(enabled, clamped)
            snapshotActiveDeviceProfile()
        }
        showNotification(if (enabled) "Bass Boost active ($clamped%)" else "Bass Boost disabled")
    }

    fun setVirtualizer(enabled: Boolean, level: Int = _virtualizerLevel.value) {
        val clamped = level.coerceIn(0, 100)
        _virtualizerEnabled.value = enabled
        _virtualizerLevel.value = clamped
        viewModelScope.launch {
            settingsRepository.setVirtualizerSettings(enabled, clamped)
            snapshotActiveDeviceProfile()
        }
        showNotification(if (enabled) "Spatial Virtualizer active ($clamped%)" else "Virtualizer disabled")
    }

    private fun stopConflictingAudioTools(
        requestedTool: String,
        stopSoundTools: Boolean,
        stopHearingAssist: Boolean,
        stopCallMic: Boolean
    ): String? {
        val stopped = mutableListOf<String>()
        if (stopHearingAssist && hearingAssistEngine.phase.value != HearingAssistPhase.STOPPED) {
            hearingAssistEngine.stop()
            HearingAssistService.stopService(getApplication())
            stopped.add("Hearing Assist")
        }
        if (stopCallMic && callMicTestEngine.phase.value != HearingAssistPhase.STOPPED) {
            callMicTestEngine.stop()
            stopped.add("Call Mic Test")
        }
        val activeSoundMode = soundToolsEngine.currentMode.value
        if (activeSoundMode != ToolMode.IDLE) {
            if (stopSoundTools) {
                soundToolsEngine.stop()
                stopped.add(if (activeSoundMode == ToolMode.RELAXATION) "Sleep Soundscape" else "Active Sound Tool")
            } else if (activeSoundMode == ToolMode.RELAXATION) {
                stopped.add("Sleep Soundscape")
            }
        }
        return if (stopped.isEmpty()) null else "Paused ${stopped.joinToString(" & ")} for $requestedTool"
    }

    fun playHearingTone(freqHz: Double, amp: Float) {
        val conflict = stopConflictingAudioTools(
            requestedTool = "Calibration Tone",
            stopSoundTools = false,
            stopHearingAssist = true,
            stopCallMic = true
        )
        soundToolsEngine.playHearingTestTone(freqHz = freqHz, amplitude = amp, durationMs = 0L, loop = true)
        if (conflict != null && soundToolsEngine.errorMessage.value == null) {
            showNotification(conflict)
        }
    }

    fun updateHearingToneAmplitude(amp: Float) {
        soundToolsEngine.updateHearingToneAmplitude(amp)
    }

    fun stopHearingTone() {
        soundToolsEngine.stop()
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
            settingsRepository.markOnboardingStepCompleted(OnboardingStep.TOUCH_OR_GUARD)
            when (val res = bluetoothRepository.applyTouchSettings(toSave)) {
                is DeviceCommandResult.Confirmed -> showNotification("Touch settings applied to Ronin Eclipse")
                is DeviceCommandResult.Rejected -> showNotification("Device rejected touch settings: ${res.reason}", isError = true)
                else -> showNotification("Touch settings saved locally")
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
        errorLogCoordinator.recordBreadcrumb("Started Hearing Assist")
        val conflict = stopConflictingAudioTools(
            requestedTool = "Hearing Assist",
            stopSoundTools = true,
            stopHearingAssist = false,
            stopCallMic = true
        )
        val started = hearingAssistEngine.start()
        if (started) {
            HearingAssistService.startService(getApplication())
            showNotification(conflict ?: "Hearing Assist started")
        } else {
            showNotification(
                hearingAssistEngine.errorMessage.value ?: "Could not start audio stream",
                isError = true,
                recordErrorLog = false
            )
        }
        return started
    }

    fun stopHearingAssist() {
        hearingAssistEngine.stop()
        HearingAssistService.stopService(getApplication())
        showNotification("Hearing Assist stopped")
    }

    fun updateHearingAssistSettings(settings: HearingAssistSettings) {
        val presence = if (_hearingAssistEqSyncEnabled.value) {
            AudioProcessor.computeEqPresenceBoostDb(activeEqProfile.value.bands)
        } else {
            0.0f
        }
        hearingAssistEngine.updateSettings(
            settings.copy(
                channelBalance = _channelBalance.value,
                presenceBoostDb = presence
            )
        )
    }

    fun setHearingAssistEqSyncEnabled(enabled: Boolean) {
        _hearingAssistEqSyncEnabled.value = enabled
        viewModelScope.launch { settingsRepository.setHearingAssistEqSyncEnabled(enabled) }
        val presence = if (enabled) AudioProcessor.computeEqPresenceBoostDb(activeEqProfile.value.bands) else 0.0f
        showNotification(
            if (enabled) "Synced Hearing Assist presence with EQ (${String.format(Locale.US, "%+.1f", presence)} dB)"
            else "Hearing Assist EQ clarity sync paused"
        )
    }

    fun setAutoReconnectOnLaunch(enabled: Boolean) {
        _autoReconnectOnLaunch.value = enabled
        viewModelScope.launch { settingsRepository.setAutoReconnectOnLaunch(enabled) }
        showNotification(
            if (enabled) "Auto-reconnect on launch enabled"
            else "Auto-reconnect on launch disabled"
        )
    }

    private fun hasBleConnectPermissionForAutoReconnect(): Boolean {
        val ctx = getApplication<Application>()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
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
                id = "call_voice_${preset.name.lowercase(Locale.ROOT)}",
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
        val conflict = stopConflictingAudioTools(
            requestedTool = "Call Mic Test",
            stopSoundTools = true,
            stopHearingAssist = true,
            stopCallMic = false
        )
        val started = callMicTestEngine.start()
        if (started) showNotification(conflict ?: "Microphone test running")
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
            if (enabled) settingsRepository.markOnboardingStepCompleted(OnboardingStep.TOUCH_OR_GUARD)
        }
        showNotification(if (enabled) "80% Smart Charge Guard enabled" else "80% Smart Charge Guard paused")
    }

    // Sound tools & Relaxation
    fun startCleanDust() {
        clearError(ErrorScope.AUDIO_TOOLS)
        errorLogCoordinator.recordBreadcrumb("Started Clean Dust tool")
        val conflict = stopConflictingAudioTools(
            requestedTool = "Clean Dust",
            stopSoundTools = false,
            stopHearingAssist = true,
            stopCallMic = true
        )
        soundToolsEngine.startCleanDust(15)
        if (soundToolsEngine.errorMessage.value == null) {
            showNotification(conflict ?: "Dust cleaning vibration pulse started")
        }
    }

    fun startDrainMoisture() {
        clearError(ErrorScope.AUDIO_TOOLS)
        errorLogCoordinator.recordBreadcrumb("Started Drain Moisture tool")
        val conflict = stopConflictingAudioTools(
            requestedTool = "Drain Moisture",
            stopSoundTools = false,
            stopHearingAssist = true,
            stopCallMic = true
        )
        soundToolsEngine.startDrainMoisture(15)
        if (soundToolsEngine.errorMessage.value == null) {
            showNotification(conflict ?: "Moisture drainage pulse started")
        }
    }

    fun setSleepAutoFadeEnabled(enabled: Boolean) {
        _sleepAutoFadeEnabled.value = enabled
        viewModelScope.launch { settingsRepository.setSleepAutoFadeEnabled(enabled) }
        showNotification(if (enabled) "Gentle 30s sleep fade-out enabled" else "Auto fade-out disabled")
    }

    fun setRelaxationDuration(minutes: Int) {
        val clamped = minutes.coerceIn(1, 60)
        _selectedRelaxationMinutes.value = clamped
        if (soundToolsEngine.currentMode.value == ToolMode.RELAXATION) {
            soundToolsEngine.startRelaxation(
                sound = soundToolsEngine.activeRelaxationSound.value,
                durationMinutes = clamped,
                autoFadeOut = _sleepAutoFadeEnabled.value
            )
        }
    }

    fun startRelaxation(sound: RelaxationSound, durationMinutes: Int = _selectedRelaxationMinutes.value) {
        clearError(ErrorScope.AUDIO_TOOLS)
        val conflict = stopConflictingAudioTools(
            requestedTool = sound.displayName,
            stopSoundTools = false,
            stopHearingAssist = true,
            stopCallMic = true
        )
        _selectedRelaxationMinutes.value = durationMinutes
        soundToolsEngine.startRelaxation(
            sound = sound,
            durationMinutes = durationMinutes,
            autoFadeOut = _sleepAutoFadeEnabled.value
        )
        if (soundToolsEngine.errorMessage.value == null) {
            showNotification(conflict ?: "Playing ${sound.displayName} (${durationMinutes}m)")
        }
    }

    fun stopSoundTool(silent: Boolean = false) {
        val wasActive = soundToolsEngine.currentMode.value != ToolMode.IDLE
        soundToolsEngine.stop()
        if (!silent && wasActive) {
            showNotification("Audio stopped")
        }
    }

    // Theme & Appearance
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
        viewModelScope.launch {
            settingsRepository.setEarbudFinish(finish)
            snapshotActiveDeviceProfile()
        }
        showNotification("Hardware colorway: ${finish.label}")
    }

    fun toggleQuickDarkLight(currentlyDark: Boolean) {
        if (_darkScheduleEnabled.value) {
            _darkScheduleEnabled.value = false
            viewModelScope.launch { settingsRepository.setDarkScheduleEnabled(false) }
        }
        setAppearanceMode(if (currentlyDark) AppearanceMode.LIGHT else AppearanceMode.DARK)
    }

    fun setDarkScheduleEnabled(enabled: Boolean) {
        _darkScheduleEnabled.value = enabled
        viewModelScope.launch { settingsRepository.setDarkScheduleEnabled(enabled) }
        showNotification(if (enabled) "Evening Dark Mode schedule enabled" else "Evening Dark Mode schedule disabled")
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
        navigateTopLevelTab(AppScreen.HOME)
        showNotification("Quick-Start Guide restored on Home")
    }

    fun applyAudioScene(scene: AudioScene) {
        automationLinkCoordinator.manualRuleOverrideUntilMs = System.currentTimeMillis() + 30 * 60 * 1000L
        _activeAudioScene.value = scene
        _activeActivityContext.value = null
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
                eqStudioCoordinator.selectEqProfile(matchedEq, announce = false)
            }

            _spatialAudioEnabled.value = scene.spatialEnabled
            _spatialRoomSize.value = scene.spatialRoomSize
            _spatialWidth.value = scene.spatialWidth
            _spatialWarmth.value = scene.spatialWarmth
            settingsRepository.setSpatialSettings(
                enabled = scene.spatialEnabled,
                roomSize = scene.spatialRoomSize,
                width = scene.spatialWidth,
                warmth = scene.spatialWarmth
            )

            val updatedTouch = _draftTouchSettings.value.copy(
                leftConfig = scene.touchBundle.leftConfig,
                rightConfig = scene.touchBundle.rightConfig,
                isAppliedToEarbuds = bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY,
                lastAppliedTimestamp = System.currentTimeMillis()
            )
            _draftTouchSettings.value = updatedTouch
            settingsRepository.saveTouchSettings(updatedTouch)
            snapshotActiveDeviceProfile()
            showNotification("Scene activated: ${scene.displayName}")
        }
    }

    fun playChannelCheck(mode: ChannelCheckMode) {
        clearError(ErrorScope.AUDIO_TOOLS)
        val conflict = stopConflictingAudioTools(
            requestedTool = mode.label,
            stopSoundTools = false,
            stopHearingAssist = true,
            stopCallMic = true
        )
        _lastTestedChannel.value = mode
        soundToolsEngine.playChannelCheckTone(mode, balanceTrim = _channelBalance.value)
        if (soundToolsEngine.errorMessage.value == null) {
            viewModelScope.launch { settingsRepository.markOnboardingStepCompleted(OnboardingStep.CHANNEL_SWEEP) }
            showNotification(conflict ?: "Testing ${mode.label}")
        }
    }

    fun startFrequencySweep(channel: SweepChannel) {
        clearError(ErrorScope.AUDIO_TOOLS)
        val conflict = stopConflictingAudioTools(
            requestedTool = "Frequency Sweep",
            stopSoundTools = false,
            stopHearingAssist = true,
            stopCallMic = true
        )
        soundToolsEngine.startFrequencySweep(channel = channel, balanceTrim = _channelBalance.value)
        if (soundToolsEngine.errorMessage.value == null) {
            viewModelScope.launch { settingsRepository.markOnboardingStepCompleted(OnboardingStep.CHANNEL_SWEEP) }
            showNotification(conflict ?: "Sweeping 20 Hz – 16 kHz (${channel.label})")
        }
    }

    fun stopFrequencySweep() = soundToolsEngine.stop()

    fun setChannelBalance(balance: Float) {
        val clamped = balance.coerceIn(-1.0f, 1.0f)
        _channelBalance.value = clamped
        viewModelScope.launch { settingsRepository.setChannelBalance(clamped) }
    }

    fun triggerLatencyPulse() {
        stopConflictingAudioTools(
            requestedTool = "Latency Pulse",
            stopSoundTools = false,
            stopHearingAssist = true,
            stopCallMic = true
        )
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
        viewModelScope.launch { settingsRepository.setLowBatteryWarningThreshold(threshold.coerceIn(5, 50)) }
    }

    fun startLocatorChirp(side: String = "BOTH") {
        clearError(ErrorScope.AUDIO_TOOLS)
        errorLogCoordinator.recordBreadcrumb("Started Find My Earbuds chirp ($side)")
        val conflict = stopConflictingAudioTools(
            requestedTool = "Earbud Locator",
            stopSoundTools = false,
            stopHearingAssist = true,
            stopCallMic = true
        )
        soundToolsEngine.startLocatorChirp(side, durationSeconds = 15)
        if (soundToolsEngine.errorMessage.value == null) {
            showNotification(conflict ?: "Playing locator alarm on $side earbud(s)")
        }
    }

    fun startFitTest() {
        clearError(ErrorScope.AUDIO_TOOLS)
        errorLogCoordinator.recordBreadcrumb("Started Ear Tip Fit Test")
        val conflict = stopConflictingAudioTools(
            requestedTool = "Ear Tip Fit Test",
            stopSoundTools = false,
            stopHearingAssist = true,
            stopCallMic = true
        )
        _fitTestResult.value = null
        _fitTestProgress.value = 0f
        soundToolsEngine.startFitTestSweep(
            onProgress = { progress -> _fitTestProgress.value = progress },
            onFinished = { leftGood, rightGood ->
                _fitTestProgress.value = 1f
                _fitTestResult.value = Pair(leftGood, rightGood)
                viewModelScope.launch {
                    settingsRepository.markOnboardingStepCompleted(OnboardingStep.FIT_TEST)
                    settingsRepository.recordFitTestTimestamp(System.currentTimeMillis())
                }
                _fitReminderSnoozed.value = false
                val summary = if (leftGood && rightGood) "Great fit on both earbuds!" else "Adjust ear tip placement"
                showNotification("Acoustic seal test complete: $summary")
            }
        )
        if (soundToolsEngine.errorMessage.value == null) {
            showNotification(conflict ?: "Running acoustic seal test...")
        }
    }

    fun reportFitTestObservation(leftSealed: Boolean, rightSealed: Boolean) {
        _fitTestResult.value = Pair(leftSealed, rightSealed)
        errorLogCoordinator.recordBreadcrumb("Confirmed fit test observation (L=$leftSealed, R=$rightSealed)")
        if (leftSealed && rightSealed) {
            viewModelScope.launch {
                settingsRepository.markOnboardingStepCompleted(OnboardingStep.FIT_TEST)
                settingsRepository.recordFitTestTimestamp(System.currentTimeMillis())
            }
            showNotification("Both earbuds confirmed sealed")
        } else {
            val sideText = when {
                !leftSealed && !rightSealed -> "both earbuds"
                !leftSealed -> "left earbud"
                else -> "right earbud"
            }
            showNotification("Try a different ear tip size for $sideText and retest")
        }
    }

    fun setSafeVolumeLimit(enabled: Boolean) {
        audioTelemetryCoordinator.setSafeVolumeLimitEnabled(enabled)
        showNotification(if (enabled) "Safe Volume Limiter active (85 dBA)" else "Volume Limiter disabled")
    }

    fun setSpatialAudio(enabled: Boolean, roomSize: Int = _spatialRoomSize.value, width: Int = _spatialWidth.value, warmth: Int = _spatialWarmth.value) {
        val toggled = _spatialAudioEnabled.value != enabled
        val clampedRoom = roomSize.coerceIn(10, 100)
        val clampedWidth = width.coerceIn(10, 100)
        val clampedWarmth = warmth.coerceIn(0, 100)
        _spatialAudioEnabled.value = enabled
        _spatialRoomSize.value = clampedRoom
        _spatialWidth.value = clampedWidth
        _spatialWarmth.value = clampedWarmth
        viewModelScope.launch {
            settingsRepository.setSpatialSettings(enabled, clampedRoom, clampedWidth, clampedWarmth)
            snapshotActiveDeviceProfile()
        }
        if (toggled) showNotification(if (enabled) "Spatial Soundstage active" else "Spatial Audio disabled")
    }

    fun updateSpatialParameters(roomSize: Int, width: Int, warmth: Int) {
        val clampedRoom = roomSize.coerceIn(10, 100)
        val clampedWidth = width.coerceIn(10, 100)
        val clampedWarmth = warmth.coerceIn(0, 100)
        _spatialRoomSize.value = clampedRoom
        _spatialWidth.value = clampedWidth
        _spatialWarmth.value = clampedWarmth
        viewModelScope.launch {
            settingsRepository.setSpatialSettings(_spatialAudioEnabled.value, clampedRoom, clampedWidth, clampedWarmth)
            snapshotActiveDeviceProfile()
        }
    }

    fun applySpatialRoomPreset(preset: SpatialRoomPreset) {
        _spatialAudioEnabled.value = true
        _spatialRoomSize.value = preset.roomSize
        _spatialWidth.value = preset.stageWidth
        _spatialWarmth.value = preset.warmth
        viewModelScope.launch {
            settingsRepository.setSpatialSettings(true, preset.roomSize, preset.stageWidth, preset.warmth)
            snapshotActiveDeviceProfile()
        }
        showNotification("Spatial preset: ${preset.displayName}")
    }

    fun renameEarbuds(newName: String) {
        val cleaned = newName.trim()
        if (cleaned.isEmpty()) {
            showNotification("Device name cannot be empty", isError = true)
            return
        }
        val safeName = cleaned.take(28)
        errorLogCoordinator.registerSensitiveAlias(safeName)
        errorLogCoordinator.recordBreadcrumb("Renamed earbuds")
        viewModelScope.launch {
            when (val res = bluetoothRepository.setDeviceName(safeName)) {
                is DeviceCommandResult.Confirmed -> {
                    snapshotActiveDeviceProfile(explicitName = safeName)
                    showNotification("Renamed to '$safeName'")
                }
                is DeviceCommandResult.Rejected -> showNotification(res.reason, isError = true)
                else -> {
                    snapshotActiveDeviceProfile(explicitName = safeName)
                    showNotification("Name change saved locally")
                }
            }
        }
    }

    fun openSoundTool(mode: ToolMode) {
        selectedSoundTool.value = mode
        navigateTo(AppScreen.SOUND_TOOLS)
    }

    // Typography Scale, Onboarding Checklist & Fit Reminders
    fun setFontScalePreference(scale: FontScalePreference) {
        _fontScalePreference.value = scale
        viewModelScope.launch { settingsRepository.setFontScalePreference(scale) }
        showNotification("Typography scale: ${scale.label}")
    }

    fun setOnboardingCollapsed(collapsed: Boolean) {
        viewModelScope.launch { settingsRepository.setOnboardingCollapsed(collapsed) }
    }

    fun dismissOnboarding() {
        _quickStartDismissed.value = true
        viewModelScope.launch { settingsRepository.setOnboardingDismissed(true) }
    }

    fun replayOnboardingChecklist() {
        _quickStartDismissed.value = false
        viewModelScope.launch { settingsRepository.resetOnboardingChecklist() }
        navigateTopLevelTab(AppScreen.HOME)
        showNotification("Setup checklist restored on Home")
    }

    fun setFitReminderIntervalDays(days: Int) {
        val clamped = days.coerceIn(0, 90)
        viewModelScope.launch { settingsRepository.setFitReminderIntervalDays(clamped) }
        showNotification(if (clamped == 0) "Fit reminders paused" else "Ear-tip seal reminder every $clamped days")
    }

    fun snoozeFitReminder() {
        _fitReminderSnoozed.value = true
        showNotification("Fit check reminder snoozed until next session")
    }

    // Automation Rules & Link Guard
    fun toggleAutomationRule(ruleId: String, enabled: Boolean) {
        val updated = automationRules.value.map { r -> if (r.id == ruleId) r.copy(enabled = enabled) else r }
        automationLinkCoordinator.updateStoredRules(updated)
        viewModelScope.launch {
            settingsRepository.saveAutomationRules(updated)
            if (enabled) {
                evaluateAndApplyAutomationRule(forceApply = true)
            } else if (activeAutomationRule.value?.id == ruleId) {
                automationLinkCoordinator.clearActiveRule()
            }
        }
        updated.firstOrNull { it.id == ruleId }?.let { target ->
            showNotification(if (enabled) "Automation enabled: ${target.name}" else "Automation paused: ${target.name}")
        }
    }

    fun updateAutomationRuleWindow(ruleId: String, startHour: Int, endHour: Int) {
        val s = startHour.coerceIn(0, 23)
        val e = endHour.coerceIn(0, 23)
        val updated = automationRules.value.map { r -> if (r.id == ruleId) r.copy(startHour = s, endHour = e) else r }
        automationLinkCoordinator.updateStoredRules(updated)
        viewModelScope.launch {
            settingsRepository.saveAutomationRules(updated)
            evaluateAndApplyAutomationRule(forceApply = true)
        }
    }

    fun testApplyAutomationRule(rule: ProfileAutomationRule) {
        automationLinkCoordinator.manualRuleOverrideUntilMs = 0L
        viewModelScope.launch { applyAutomationRuleInternal(rule, announce = true) }
    }

    private suspend fun evaluateAndApplyAutomationRule(forceApply: Boolean = false) {
        automationLinkCoordinator.evaluateAndApplyRule(
            inCall = audioTelemetryCoordinator.isInVoiceCall(),
            mediaActive = audioTelemetryCoordinator.isActivelyPlayingMedia(),
            availableEqProfiles = savedEqProfiles.value,
            forceApply = forceApply,
            onApplyRule = { rule, _ -> applyAutomationRuleInternal(rule, announce = false) }
        )
    }

    private suspend fun applyAutomationRuleInternal(rule: ProfileAutomationRule, announce: Boolean) {
        automationLinkCoordinator.lastAppliedAutomationRuleId = rule.id
        _activeAudioScene.value = rule.targetScene
        settingsRepository.setActiveAudioSceneId(rule.targetScene.name)
        settingsRepository.setPreferredListeningMode(rule.targetMode)
        settingsRepository.setAncStrengthPercent(rule.ancStrengthPercent)
        _ancStrengthPercent.value = rule.ancStrengthPercent

        bluetoothRepository.setListeningMode(rule.targetMode)
        bluetoothRepository.setAncTuning(rule.ancStrengthPercent, _windNoiseReductionEnabled.value)

        val matchedEq = savedEqProfiles.value.firstOrNull { it.id == rule.targetEqId }
            ?: EqProfile.OFFICIAL_MOOD_PRESETS.firstOrNull { it.id == rule.targetEqId }
        if (matchedEq != null) {
            eqStudioCoordinator.selectEqProfile(matchedEq, announce = false)
        }
        snapshotActiveDeviceProfile()
        if (announce) showNotification("Applied rule: ${rule.name}")
    }

    fun applyPinnedActivityContext(contextId: String) {
        automationLinkCoordinator.manualRuleOverrideUntilMs = System.currentTimeMillis() + 30 * 60 * 1000L
        _activeActivityContext.value = contextId
        viewModelScope.launch {
            when (contextId) {
                "music" -> {
                    _activeAudioScene.value = AudioScene.COMMUTE
                    settingsRepository.setActiveAudioSceneId(AudioScene.COMMUTE.name)
                    settingsRepository.setGamingMode(false)
                    if (bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY) {
                        bluetoothRepository.setListeningMode(ListeningMode.ANC)
                        bluetoothRepository.setGamingMode(false)
                    }
                    val eq = savedEqProfiles.value.firstOrNull { it.id == "mood_energetic" }
                        ?: EqProfile.OFFICIAL_MOOD_PRESETS.first()
                    eqStudioCoordinator.selectEqProfile(eq, announce = false)
                    showNotification("Context: Music (ANC • Punchy EQ)")
                }
                "podcasts" -> {
                    _activeAudioScene.value = AudioScene.FOCUS
                    settingsRepository.setActiveAudioSceneId(AudioScene.FOCUS.name)
                    settingsRepository.setGamingMode(false)
                    if (bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY) {
                        bluetoothRepository.setListeningMode(ListeningMode.ANC)
                        bluetoothRepository.setGamingMode(false)
                    }
                    val eq = savedEqProfiles.value.firstOrNull { it.id == "mood_focus" }
                        ?: EqProfile.OFFICIAL_MOOD_PRESETS.first()
                    eqStudioCoordinator.selectEqProfile(eq, announce = false)
                    showNotification("Context: Podcasts (ANC • Vocal Clarity)")
                }
                "calls" -> {
                    _activeAudioScene.value = null
                    settingsRepository.setActiveAudioSceneId(null)
                    settingsRepository.setGamingMode(false)
                    if (bluetoothRepository.connectionState.value.phase == ConnectionPhase.READY) {
                        bluetoothRepository.setListeningMode(ListeningMode.TRANSPARENCY)
                        bluetoothRepository.setGamingMode(false)
                    }
                    selectCallVoicePreset(_activeCallVoicePreset.value)
                    showNotification("Context: Calls (Transparency • Voice EQ)")
                }
                "gaming" -> {
                    applyAudioScene(AudioScene.GAMING)
                    _activeActivityContext.value = "gaming"
                    showNotification("Context: Gaming (Low Latency • Wide Stage)")
                }
            }
        }
    }

    fun setLinkStabilityGuard(enabled: Boolean) {
        automationLinkCoordinator.updateLinkGuardEnabled(enabled)
        viewModelScope.launch { settingsRepository.setLinkStabilityGuardEnabled(enabled) }
        showNotification(if (enabled) "Link Stability Guard armed" else "Link Stability Guard paused")
    }

    fun triggerLinkRefresh() {
        viewModelScope.launch {
            automationLinkCoordinator.triggerLinkRefresh { ready ->
                showNotification(if (ready) "Codec & link telemetry refreshed" else "Link telemetry refreshed")
            }
        }
    }

    fun reconnectLastDevice() {
        val target = lastAttemptedDeviceId
            ?: bluetoothRepository.connectionState.value.deviceId
            ?: AndroidBluetoothRepository.VIRTUAL_DEVICE_ID
        connectDevice(target)
    }

    private suspend fun snapshotActiveDeviceProfile(explicitName: String? = null) {
        deviceProfileCoordinator.snapshotActiveDeviceProfile(
            deviceName = explicitName ?: bluetoothRepository.connectionState.value.deviceName,
            listeningMode = bluetoothRepository.currentListeningMode.value ?: ListeningMode.ANC,
            ancStrengthPercent = _ancStrengthPercent.value,
            windNoiseReduction = _windNoiseReductionEnabled.value,
            eqProfileId = activeEqProfile.value.id,
            earbudFinish = _earbudFinish.value,
            bassBoostEnabled = _bassBoostEnabled.value,
            bassBoostLevel = _bassBoostLevel.value,
            virtualizerEnabled = _virtualizerEnabled.value,
            virtualizerLevel = _virtualizerLevel.value,
            spatialAudioEnabled = _spatialAudioEnabled.value,
            spatialRoomSize = _spatialRoomSize.value,
            spatialWidth = _spatialWidth.value,
            spatialWarmth = _spatialWarmth.value
        )
    }

    // Backup & Portability
    suspend fun exportFullBackupJson(): String = eqStudioCoordinator.exportFullBackupJson()

    fun importFullBackupJson(
        rawJson: String,
        onSuccess: (FullBackupPayload) -> Unit = {},
        onResult: (Boolean) -> Unit = {}
    ) = eqStudioCoordinator.importFullBackupJson(rawJson, onSuccess, onResult)

    fun exportCustomProfilesJson(): String = eqStudioCoordinator.exportCustomProfilesJson()

    fun importCustomProfilesJson(jsonStr: String, onResult: (Boolean) -> Unit = {}) =
        eqStudioCoordinator.importCustomProfilesJson(jsonStr, onResult)

    fun clearLocalData() {
        viewModelScope.launch {
            settingsRepository.clearLocalData()
            eqStudioCoordinator.clearBypassState()
            _activeActivityContext.value = null
            _lastTestedChannel.value = null
            _latencySamplesMs.value = emptyList()
            _lastLatencyPulseAtMs.value = 0L
            _selectedRelaxationMinutes.value = 10
            _fitTestResult.value = null
            _fitTestProgress.value = 0f
            _fitReminderSnoozed.value = false
            lastAttemptedDeviceId = null
            lastRetryCommand = null
            smartGuardAlertedThisSession = false
            automationLinkCoordinator.manualRuleOverrideUntilMs = 0L
            bluetoothRepository.disconnect()
            showNotification("All local app preferences cleared")
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioTelemetryCoordinator.release()
        audioRouteMonitor.release()
        soundToolsEngine.stop()
        hearingAssistEngine.stop()
        callMicTestEngine.stop()
        bluetoothRepository.release()
    }

    companion object {
        fun parseAndValidateEqJson(jsonStr: String): Result<List<EqProfile>> {
            val trimmed = jsonStr.trim()
            if (trimmed.isEmpty()) {
                return Result.failure(IllegalArgumentException("Paste a JSON array of EQ presets first."))
            }
            return try {
                val rawArray = OfflineJsonParser(trimmed).parseRoot() as? List<*>
                    ?: return Result.failure(IllegalArgumentException("Expected a JSON array of EQ presets."))
                if (rawArray.isEmpty()) {
                    return Result.failure(IllegalArgumentException("JSON array is empty — no EQ presets found."))
                }
                val parsed = mutableListOf<EqProfile>()
                val baseTs = System.currentTimeMillis()
                for (i in rawArray.indices) {
                    val obj = rawArray[i] as? Map<*, *>
                        ?: return Result.failure(IllegalArgumentException("Preset #${i + 1} must be a JSON object."))
                    val name = obj["name"]?.toString()?.trim()?.take(32).orEmpty()
                    if (name.isEmpty()) {
                        return Result.failure(IllegalArgumentException("Preset #${i + 1} is missing a non-empty 'name'."))
                    }
                    val bandsArray = obj["bands"] as? List<*>
                        ?: return Result.failure(IllegalArgumentException("Preset '$name' is missing a 'bands' array."))
                    if (bandsArray.isEmpty()) {
                        return Result.failure(IllegalArgumentException("Preset '$name' has an empty 'bands' array."))
                    }
                    val bands = mutableListOf<EqBand>()
                    for (j in bandsArray.indices) {
                        val bObj = bandsArray[j] as? Map<*, *>
                            ?: return Result.failure(IllegalArgumentException("Band #${j + 1} in '$name' must be a JSON object."))
                        val rawHz = bObj["hz"] as? Number
                        val rawGainNum = bObj["gain"] as? Number
                        if (rawHz == null || rawGainNum == null) {
                            return Result.failure(IllegalArgumentException("Band #${j + 1} in '$name' must include 'hz' and 'gain'."))
                        }
                        val hz = rawHz.toInt()
                        val rawGain = rawGainNum.toFloat()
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

    private data class SurfaceSyncExtras(
        val scene: AudioScene?,
        val eq: EqProfile,
        val codec: AudioCodecInfo,
        val signal: SignalQualityState
    )
}
