package com.example

import com.example.audio.SystemVolumeObserver
import com.example.bluetooth.BluetoothRepository
import com.example.bluetooth.ConnectionState
import com.example.bluetooth.DeviceCommandResult
import com.example.bluetooth.DiscoveredGattService
import com.example.bluetooth.NearbyDevice
import com.example.bluetooth.protocol.VerifiedEclipseProtocol
import com.example.bluetooth.protocol.VerifiedEclipseProtocol.toHexString
import com.example.data.BreadcrumbTracker
import com.example.data.DeviceEnvironmentSnapshot
import com.example.data.LocalFileErrorLogRepository
import com.example.data.SettingsRepository
import com.example.domain.AppError
import com.example.domain.AudioCodecInfo
import com.example.domain.BatteryState
import com.example.domain.DailyDoseLedger
import com.example.domain.DeviceAcousticProfile
import com.example.domain.DeviceTouchSettings
import com.example.domain.EqBand
import com.example.domain.EqPresetCategory
import com.example.domain.EqProfile
import com.example.domain.ErrorLogCodec
import com.example.domain.ErrorLogSeverity
import com.example.domain.FontScalePreference
import com.example.domain.FullBackupPayload
import com.example.domain.ListeningMode
import com.example.domain.NavigationDeepLinkContract
import com.example.domain.OnboardingChecklistState
import com.example.domain.OnboardingStep
import com.example.domain.ProfileAutomationRule
import com.example.domain.ProtocolCapabilities
import com.example.ui.theme.AppThemeOption
import com.example.ui.theme.AppearanceMode
import com.example.ui.theme.EarbudFinish
import com.example.viewmodel.EqStudioCoordinator
import com.example.viewmodel.ErrorLogCoordinator
import com.example.viewmodel.UserNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors

class AuditRegressionTest {

    @Before
    fun setUp() {
        BreadcrumbTracker.clear()
    }

    @Test
    fun parseListeningModeResponse_ignoresAncTuningSubOpcodeFrames() {
        val jieliTuning = VerifiedEclipseProtocol.buildJieLiRcspAncTuningCommand(
            strengthPercent = 85,
            windNoiseReduction = true
        )
        assertNull(
            "JieLi sub-opcode 0x02 tuning frame must not be parsed as ListeningMode",
            VerifiedEclipseProtocol.parseListeningModeResponse(jieliTuning)
        )

        val vendorTuning = VerifiedEclipseProtocol.buildVendorFramedAncTuningCommand(
            strengthPercent = 75,
            windNoiseReduction = false
        )
        assertNull(
            "Vendor 0xAA tuning frame must not be parsed as ListeningMode",
            VerifiedEclipseProtocol.parseListeningModeResponse(vendorTuning)
        )

        val validVendorMode = VerifiedEclipseProtocol.buildVendorFramedAncCommand(ListeningMode.TRANSPARENCY)
        assertEquals(
            ListeningMode.TRANSPARENCY,
            VerifiedEclipseProtocol.parseListeningModeResponse(validVendorMode)
        )
    }

    @Test
    fun toHexString_formatsUppercaseUnderNonUsLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            val bytes = byteArrayOf(0xAA.toByte(), 0x0f, 0xFE.toByte())
            assertEquals("AA 0F FE", bytes.toHexString())
        } finally {
            Locale.setDefault(previous)
        }
    }

    @Test
    fun appErrorAndUserNotification_generateDistinctMonotonicIds() {
        val errors = (1..100).map { AppError(title = "T$it", message = "M$it") }
        val errorIds = errors.map { it.id }
        assertEquals(100, errorIds.toSet().size)
        assertEquals(errorIds.sorted(), errorIds)

        val notes = (1..100).map { UserNotification(message = "N$it") }
        val noteIds = notes.map { it.id }
        assertEquals(100, noteIds.toSet().size)
        assertEquals(noteIds.sorted(), noteIds)
    }

    @Test
    fun eqStudioCoordinator_clearsAbBypassOnProfileSelectResetAndBandEdit() = runBlocking {
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val settingsRepo = FakeSettingsRepository()
            val btRepo = FakeBluetoothRepository()
            val coordinator = EqStudioCoordinator(
                scope = testScope,
                settingsRepository = settingsRepo,
                bluetoothRepository = btRepo,
                onProfileActivated = {},
                onNotify = { _, _ -> }
            )
            delay(20)

            val initialProfile = EqProfile.createWithGains(
                id = "custom_warm",
                name = "Warm",
                category = EqPresetCategory.CUSTOM,
                gains = List(EqProfile.FREQUENCIES.size) { 4.0f },
                isEditable = true
            )
            coordinator.setActiveProfileDirect(initialProfile)
            assertFalse(coordinator.isAbBypassActive.value)

            // Enter A/B bypass -> active profile becomes flat 0 dB
            coordinator.toggleAbBypass()
            assertTrue(coordinator.isAbBypassActive.value)
            assertTrue(coordinator.activeEqProfile.value.bands.all { it.gainDb == 0.0f })

            // Selecting a different profile clears A/B bypass
            val moodProfile = EqProfile.OFFICIAL_MOOD_PRESETS.last()
            coordinator.selectEqProfile(moodProfile, announce = false)
            assertFalse(coordinator.isAbBypassActive.value)
            assertEquals(moodProfile.id, coordinator.activeEqProfile.value.id)

            // Toggling A/B bypass now enters bypass for the newly selected profile (does not restore stale preBypassProfile)
            coordinator.toggleAbBypass()
            assertTrue(coordinator.isAbBypassActive.value)
            coordinator.toggleAbBypass()
            assertFalse(coordinator.isAbBypassActive.value)
            assertEquals(moodProfile.id, coordinator.activeEqProfile.value.id)

            // Editing a band while bypassed clears A/B bypass
            coordinator.toggleAbBypass()
            assertTrue(coordinator.isAbBypassActive.value)
            coordinator.updateActiveEqBand(1000, 3.5f)
            assertFalse(coordinator.isAbBypassActive.value)
            assertEquals(3.5f, coordinator.activeEqProfile.value.bands.first { it.centerHz == 1000 }.gainDb, 0.01f)

            // Resetting to flat while bypassed clears A/B bypass
            coordinator.toggleAbBypass()
            assertTrue(coordinator.isAbBypassActive.value)
            coordinator.resetActiveEqProfile()
            assertFalse(coordinator.isAbBypassActive.value)
        } finally {
            testScope.cancel()
        }
    }

    @Test
    fun errorLogCoordinator_deduplicatesRapidDuplicatesAndFormatsConcurrently() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "eclipse_audit_test_${System.nanoTime()}")
        tempDir.mkdirs()
        val testScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val repo = LocalFileErrorLogRepository(
                storageFile = File(tempDir, "logs.json"),
                environmentProvider = {
                    DeviceEnvironmentSnapshot("1.0 (1)", "Test Phone", "Android 15 (SDK 35)")
                }
            )
            val coordinator = ErrorLogCoordinator(testScope, repo)
            coordinator.registerSensitiveAlias("PrivateBuds")

            // Identical rapid non-fatals within 2.5s should deduplicate to 1 entry
            coordinator.captureNonFatal(
                title = "GATT Write Timeout",
                message = "Failed writing to PrivateBuds at AA:BB:CC:DD:EE:FF",
                severity = ErrorLogSeverity.ERROR,
                scopeName = "HOME"
            )
            coordinator.captureNonFatal(
                title = "GATT Write Timeout",
                message = "Failed writing to PrivateBuds at AA:BB:CC:DD:EE:FF",
                severity = ErrorLogSeverity.ERROR,
                scopeName = "HOME"
            )
            assertEquals(1, coordinator.logs.value.size)
            val entry = coordinator.logs.value.first()
            assertFalse(entry.message.contains("PrivateBuds"))
            assertFalse(entry.message.contains("AA:BB:CC:DD:EE:FF"))

            // Concurrent timestamp formatting & breadcrumb recording must stay thread-safe
            val pool = Executors.newFixedThreadPool(4)
            try {
                val tasks = (1..40).map { i ->
                    Callable {
                        BreadcrumbTracker.record("Step $i", listOf("PrivateBuds"))
                        val ts = 1_700_000_000_000L + i * 1_000L
                        val iso = ErrorLogCodec.formatIsoTimestamp(ts)
                        val readable = ErrorLogCodec.formatReadableTimestamp(ts)
                        assertTrue(iso.endsWith("Z"))
                        assertTrue(readable.length == 19)
                    }
                }
                pool.invokeAll(tasks).forEach { it.get() }
            } finally {
                pool.shutdownNow()
            }
        } finally {
            testScope.cancel()
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun systemVolumeObserver_computeTargetVolumeIndex_onlyLowersOrCapsSafely() {
        // Max 15, target 70% -> floor(10.5) = 10
        assertEquals(10, SystemVolumeObserver.computeTargetVolumeIndex(currentIndex = 14, maxIndex = 15, targetPercent = 70))
        // Current already below safe cap -> never increases volume
        assertEquals(5, SystemVolumeObserver.computeTargetVolumeIndex(currentIndex = 5, maxIndex = 15, targetPercent = 70))
        // Zero maxIndex handled cleanly
        assertEquals(0, SystemVolumeObserver.computeTargetVolumeIndex(currentIndex = 0, maxIndex = 0, targetPercent = 70))
    }

    @Test
    fun domainNormalization_isLocaleInvariantUnderTurkishLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("AA:BB:CC:11:22:FF", DeviceAcousticProfile.normalizeAddress("  aa:bb:cc:11:22:ff  "))
            assertEquals("DIAGNOSTICS", NavigationDeepLinkContract.resolveDestinationName("diagnostics", null))
            assertEquals(ListeningMode.ANC, ListeningMode.fromId("anc"))
            assertEquals(ListeningMode.TRANSPARENCY, ListeningMode.fromId("ambient"))
        } finally {
            Locale.setDefault(previous)
        }
    }

    private class FakeSettingsRepository : SettingsRepository {
        private val _preferredListeningMode = MutableStateFlow<ListeningMode?>(ListeningMode.ANC)
        private val _darkThemeEnabled = MutableStateFlow<Boolean?>(null)
        private val _appearanceMode = MutableStateFlow(AppearanceMode.SYSTEM)
        private val _appTheme = MutableStateFlow(AppThemeOption.OBSIDIAN)
        private val _amoledDarkEnabled = MutableStateFlow(false)
        private val _dynamicColorEnabled = MutableStateFlow(false)
        private val _earbudFinish = MutableStateFlow(EarbudFinish.AUTO)
        private val _darkScheduleEnabled = MutableStateFlow(false)
        private val _darkScheduleStartHour = MutableStateFlow(21)
        private val _darkScheduleEndHour = MutableStateFlow(7)
        private val _highContrastEnabled = MutableStateFlow(false)
        private val _fontScalePreference = MutableStateFlow(FontScalePreference.STANDARD)
        private val _quickStartDismissed = MutableStateFlow(false)
        private val _onboardingState = MutableStateFlow(OnboardingChecklistState())
        private val _automationRules = MutableStateFlow(ProfileAutomationRule.DEFAULTS)
        private val _linkStabilityGuardEnabled = MutableStateFlow(true)
        private val _channelBalance = MutableStateFlow(0f)
        private val _careTaskTimestamps = MutableStateFlow<Map<String, Long>>(emptyMap())
        private val _activeAudioSceneId = MutableStateFlow<String?>(null)
        private val _lowBatteryWarningThreshold = MutableStateFlow(20)
        private val _lastConnectedDeviceAddress = MutableStateFlow<String?>(null)
        private val _lastConnectedDeviceName = MutableStateFlow<String?>(null)
        private val _savedEqProfiles = MutableStateFlow(
            EqProfile.OFFICIAL_MOOD_PRESETS + EqProfile.OFFICIAL_ARTIST_PRESETS + EqProfile.DEFAULT_CUSTOM_PRESETS
        )
        private val _activeEqProfileId = MutableStateFlow(EqProfile.OFFICIAL_MOOD_PRESETS.first().id)
        private val _savedTouchSettings = MutableStateFlow(DeviceTouchSettings())
        private val _gamingModeEnabled = MutableStateFlow(false)
        private val _ancStrengthPercent = MutableStateFlow(85)
        private val _windNoiseReductionEnabled = MutableStateFlow(false)
        private val _chargeCycleCount = MutableStateFlow(14)
        private val _smartChargeGuardEnabled = MutableStateFlow(true)
        private val _sleepAutoFadeEnabled = MutableStateFlow(false)
        private val _callVoicePresetName = MutableStateFlow("Natural")
        private val _deviceProfiles = MutableStateFlow<Map<String, DeviceAcousticProfile>>(emptyMap())
        private val _dailyDoseLedger = MutableStateFlow(DailyDoseLedger())
        private val _bassBoostEnabled = MutableStateFlow(false)
        private val _bassBoostLevel = MutableStateFlow(50)
        private val _virtualizerEnabled = MutableStateFlow(false)
        private val _virtualizerLevel = MutableStateFlow(50)
        private val _spatialAudioEnabled = MutableStateFlow(false)
        private val _spatialRoomSize = MutableStateFlow(50)
        private val _spatialWidth = MutableStateFlow(65)
        private val _spatialWarmth = MutableStateFlow(40)
        private val _autoReconnectOnLaunch = MutableStateFlow(true)
        private val _pendingChargePercent = MutableStateFlow(0)
        private val _hearingAssistEqSyncEnabled = MutableStateFlow(false)

        override val preferredListeningMode: Flow<ListeningMode?> = _preferredListeningMode
        override val darkThemeEnabled: Flow<Boolean?> = _darkThemeEnabled
        override val appearanceMode: Flow<AppearanceMode> = _appearanceMode
        override val appTheme: Flow<AppThemeOption> = _appTheme
        override val amoledDarkEnabled: Flow<Boolean> = _amoledDarkEnabled
        override val dynamicColorEnabled: Flow<Boolean> = _dynamicColorEnabled
        override val earbudFinish: Flow<EarbudFinish> = _earbudFinish
        override val darkScheduleEnabled: Flow<Boolean> = _darkScheduleEnabled
        override val darkScheduleStartHour: Flow<Int> = _darkScheduleStartHour
        override val darkScheduleEndHour: Flow<Int> = _darkScheduleEndHour
        override val highContrastEnabled: Flow<Boolean> = _highContrastEnabled
        override val fontScalePreference: Flow<FontScalePreference> = _fontScalePreference
        override val quickStartDismissed: Flow<Boolean> = _quickStartDismissed
        override val onboardingState: Flow<OnboardingChecklistState> = _onboardingState
        override val automationRules: Flow<List<ProfileAutomationRule>> = _automationRules
        override val linkStabilityGuardEnabled: Flow<Boolean> = _linkStabilityGuardEnabled
        override val channelBalance: Flow<Float> = _channelBalance
        override val careTaskTimestamps: Flow<Map<String, Long>> = _careTaskTimestamps
        override val activeAudioSceneId: Flow<String?> = _activeAudioSceneId
        override val lowBatteryWarningThreshold: Flow<Int> = _lowBatteryWarningThreshold
        override val lastConnectedDeviceAddress: Flow<String?> = _lastConnectedDeviceAddress
        override val lastConnectedDeviceName: Flow<String?> = _lastConnectedDeviceName
        override val savedEqProfiles: Flow<List<EqProfile>> = _savedEqProfiles
        override val activeEqProfileId: Flow<String> = _activeEqProfileId
        override val savedTouchSettings: Flow<DeviceTouchSettings> = _savedTouchSettings
        override val gamingModeEnabled: Flow<Boolean> = _gamingModeEnabled
        override val ancStrengthPercent: Flow<Int> = _ancStrengthPercent
        override val windNoiseReductionEnabled: Flow<Boolean> = _windNoiseReductionEnabled
        override val chargeCycleCount: Flow<Int> = _chargeCycleCount
        override val smartChargeGuardEnabled: Flow<Boolean> = _smartChargeGuardEnabled
        override val sleepAutoFadeEnabled: Flow<Boolean> = _sleepAutoFadeEnabled
        override val callVoicePresetName: Flow<String> = _callVoicePresetName
        override val deviceProfiles: Flow<Map<String, DeviceAcousticProfile>> = _deviceProfiles
        override val dailyDoseLedger: Flow<DailyDoseLedger> = _dailyDoseLedger
        override val bassBoostEnabled: Flow<Boolean> = _bassBoostEnabled
        override val bassBoostLevel: Flow<Int> = _bassBoostLevel
        override val virtualizerEnabled: Flow<Boolean> = _virtualizerEnabled
        override val virtualizerLevel: Flow<Int> = _virtualizerLevel
        override val spatialAudioEnabled: Flow<Boolean> = _spatialAudioEnabled
        override val spatialRoomSize: Flow<Int> = _spatialRoomSize
        override val spatialWidth: Flow<Int> = _spatialWidth
        override val spatialWarmth: Flow<Int> = _spatialWarmth
        override val autoReconnectOnLaunch: Flow<Boolean> = _autoReconnectOnLaunch
        override val pendingChargePercent: Flow<Int> = _pendingChargePercent
        override val hearingAssistEqSyncEnabled: Flow<Boolean> = _hearingAssistEqSyncEnabled

        override suspend fun setPreferredListeningMode(mode: ListeningMode?) { _preferredListeningMode.value = mode }
        override suspend fun setDarkThemeEnabled(enabled: Boolean?) { _darkThemeEnabled.value = enabled }
        override suspend fun setAppearanceMode(mode: AppearanceMode) { _appearanceMode.value = mode }
        override suspend fun setAppTheme(theme: AppThemeOption) { _appTheme.value = theme }
        override suspend fun setAmoledDarkEnabled(enabled: Boolean) { _amoledDarkEnabled.value = enabled }
        override suspend fun setDynamicColorEnabled(enabled: Boolean) { _dynamicColorEnabled.value = enabled }
        override suspend fun setEarbudFinish(finish: EarbudFinish) { _earbudFinish.value = finish }
        override suspend fun setDarkScheduleEnabled(enabled: Boolean) { _darkScheduleEnabled.value = enabled }
        override suspend fun setDarkScheduleHours(startHour: Int, endHour: Int) {
            _darkScheduleStartHour.value = startHour
            _darkScheduleEndHour.value = endHour
        }
        override suspend fun setHighContrastEnabled(enabled: Boolean) { _highContrastEnabled.value = enabled }
        override suspend fun setFontScalePreference(scale: FontScalePreference) { _fontScalePreference.value = scale }
        override suspend fun setQuickStartDismissed(dismissed: Boolean) { _quickStartDismissed.value = dismissed }
        override suspend fun markOnboardingStepCompleted(step: OnboardingStep) {}
        override suspend fun setOnboardingCollapsed(collapsed: Boolean) {}
        override suspend fun setOnboardingDismissed(dismissed: Boolean) {}
        override suspend fun resetOnboardingChecklist() {}
        override suspend fun setFitReminderIntervalDays(days: Int) {}
        override suspend fun recordFitTestTimestamp(epochMs: Long) {}
        override suspend fun saveAutomationRules(rules: List<ProfileAutomationRule>) { _automationRules.value = rules }
        override suspend fun setLinkStabilityGuardEnabled(enabled: Boolean) { _linkStabilityGuardEnabled.value = enabled }
        override suspend fun setChannelBalance(balance: Float) { _channelBalance.value = balance }
        override suspend fun markCareTaskCompleted(taskId: String, timestampMillis: Long) {}
        override suspend fun setActiveAudioSceneId(sceneId: String?) { _activeAudioSceneId.value = sceneId }
        override suspend fun setLowBatteryWarningThreshold(threshold: Int) { _lowBatteryWarningThreshold.value = threshold }
        override suspend fun setLastConnectedDevice(address: String?, name: String?) {
            _lastConnectedDeviceAddress.value = address
            _lastConnectedDeviceName.value = name
        }
        override suspend fun saveEqProfile(profile: EqProfile) {
            val current = _savedEqProfiles.value.toMutableList()
            val idx = current.indexOfFirst { it.id == profile.id }
            if (idx >= 0) current[idx] = profile else current.add(profile)
            _savedEqProfiles.value = current
        }
        override suspend fun renameEqProfile(id: String, newName: String) {
            _savedEqProfiles.value = _savedEqProfiles.value.map { if (it.id == id) it.copy(name = newName) else it }
        }
        override suspend fun setActiveEqProfileId(id: String) { _activeEqProfileId.value = id }
        override suspend fun deleteEqProfile(id: String) {
            _savedEqProfiles.value = _savedEqProfiles.value.filterNot { it.id == id }
        }
        override suspend fun saveTouchSettings(settings: DeviceTouchSettings) { _savedTouchSettings.value = settings }
        override suspend fun setGamingMode(enabled: Boolean) { _gamingModeEnabled.value = enabled }
        override suspend fun setAncStrengthPercent(strength: Int) { _ancStrengthPercent.value = strength }
        override suspend fun setWindNoiseReductionEnabled(enabled: Boolean) { _windNoiseReductionEnabled.value = enabled }
        override suspend fun incrementChargeCycleCount(delta: Int) { _chargeCycleCount.value += delta }
        override suspend fun setSmartChargeGuardEnabled(enabled: Boolean) { _smartChargeGuardEnabled.value = enabled }
        override suspend fun setSleepAutoFadeEnabled(enabled: Boolean) { _sleepAutoFadeEnabled.value = enabled }
        override suspend fun setCallVoicePresetName(presetName: String) { _callVoicePresetName.value = presetName }
        override suspend fun saveDeviceProfile(profile: DeviceAcousticProfile) {}
        override suspend fun getDeviceProfile(address: String): DeviceAcousticProfile? = null
        override suspend fun updateDailyDoseLedger(ledger: DailyDoseLedger) { _dailyDoseLedger.value = ledger }
        override suspend fun exportFullBackupSnapshot(): FullBackupPayload = FullBackupPayload()
        override suspend fun applyFullBackup(payload: FullBackupPayload) {}
        override suspend fun setBassBoostSettings(enabled: Boolean, level: Int) {
            _bassBoostEnabled.value = enabled
            _bassBoostLevel.value = level
        }
        override suspend fun setVirtualizerSettings(enabled: Boolean, level: Int) {
            _virtualizerEnabled.value = enabled
            _virtualizerLevel.value = level
        }
        override suspend fun setSpatialSettings(enabled: Boolean, roomSize: Int, width: Int, warmth: Int) {
            _spatialAudioEnabled.value = enabled
            _spatialRoomSize.value = roomSize
            _spatialWidth.value = width
            _spatialWarmth.value = warmth
        }
        override suspend fun setAutoReconnectOnLaunch(enabled: Boolean) { _autoReconnectOnLaunch.value = enabled }
        override suspend fun setPendingChargePercent(percent: Int) { _pendingChargePercent.value = percent }
        override suspend fun setHearingAssistEqSyncEnabled(enabled: Boolean) { _hearingAssistEqSyncEnabled.value = enabled }
        override suspend fun clearLocalData() {}
    }

    private class FakeBluetoothRepository : BluetoothRepository {
        override val connectionState: StateFlow<ConnectionState> = MutableStateFlow(ConnectionState())
        override val nearbyDevices: StateFlow<List<NearbyDevice>> = MutableStateFlow(emptyList())
        override val batteryState: StateFlow<BatteryState> = MutableStateFlow(BatteryState.unavailable())
        override val currentListeningMode: StateFlow<ListeningMode?> = MutableStateFlow(null)
        override val capabilities: StateFlow<ProtocolCapabilities> = MutableStateFlow(ProtocolCapabilities.DEFAULT_UNVERIFIED)
        override val diagnosticsLogs: StateFlow<List<String>> = MutableStateFlow(emptyList())
        override val discoveredServices: StateFlow<List<DiscoveredGattService>> = MutableStateFlow(emptyList())
        override val signalRssiDbm: StateFlow<Int?> = MutableStateFlow(null)
        override val audioCodecInfo: StateFlow<AudioCodecInfo> = MutableStateFlow(AudioCodecInfo())
        override val linkDropoutsCount: StateFlow<Int> = MutableStateFlow(0)

        override suspend fun startScan(timeoutMillis: Long) {}
        override suspend fun stopScan() {}
        override suspend fun connect(deviceId: String) {}
        override suspend fun disconnect() {}
        override suspend fun refreshBattery(): BatteryState = batteryState.value
        override suspend fun refreshSignalStrength() {}
        override suspend fun refreshAudioCodec() {}
        override suspend fun refreshLinkTelemetry() {}
        override suspend fun setListeningMode(mode: ListeningMode): DeviceCommandResult =
            DeviceCommandResult.Confirmed("OK")
        override suspend fun setAncTuning(strengthPercent: Int, windReduction: Boolean): DeviceCommandResult =
            DeviceCommandResult.Confirmed("OK")
        override suspend fun applyEqProfile(profile: EqProfile): DeviceCommandResult =
            DeviceCommandResult.Confirmed("OK")
        override suspend fun applyTouchSettings(settings: DeviceTouchSettings): DeviceCommandResult =
            DeviceCommandResult.Confirmed("OK")
        override suspend fun setGamingMode(enabled: Boolean): DeviceCommandResult =
            DeviceCommandResult.Confirmed("OK")
        override suspend fun setDeviceName(newName: String): DeviceCommandResult =
            DeviceCommandResult.Confirmed("OK")
        override suspend fun readFirmwareVersion(): String? = null
        override suspend fun sendRawCommand(payload: ByteArray): DeviceCommandResult =
            DeviceCommandResult.Confirmed("OK")
        override fun isBluetoothEnabled(): Boolean = true
        override fun clearDiagnosticsLogs() {}
    }
}
