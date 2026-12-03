package com.example.viewmodel

import com.example.bluetooth.BluetoothRepository
import com.example.data.SettingsRepository
import com.example.domain.ConnectionPhase
import com.example.domain.DeviceAcousticProfile
import com.example.domain.EqProfile
import com.example.domain.ListeningMode
import com.example.ui.theme.EarbudFinish
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates per-earbud saved profile memory (EQ, ANC mode/strength, wind reduction, colorway finish,
 * Bass Boost, Virtualizer, and Spatial Soundstage) keyed by normalized Bluetooth MAC address or virtual demo ID.
 */
class DeviceProfileCoordinator(
    private val settingsRepository: SettingsRepository,
    private val bluetoothRepository: BluetoothRepository
) {
    private val _rememberedDevices = MutableStateFlow<Map<String, DeviceAcousticProfile>>(emptyMap())
    val rememberedDevices: StateFlow<Map<String, DeviceAcousticProfile>> = _rememberedDevices.asStateFlow()

    private val _lastHydratedDeviceKey = MutableStateFlow<String?>(null)

    fun updateStoredProfiles(map: Map<String, DeviceAcousticProfile>) {
        _rememberedDevices.value = map
    }

    suspend fun hydrateForConnectedDevice(
        rawAddress: String?,
        deviceName: String?,
        availableEqProfiles: List<EqProfile>,
        fallbackMode: ListeningMode,
        fallbackAncStrength: Int,
        fallbackWind: Boolean,
        fallbackEqId: String,
        fallbackFinish: EarbudFinish,
        fallbackBassBoostEnabled: Boolean = false,
        fallbackBassBoostLevel: Int = 50,
        fallbackVirtualizerEnabled: Boolean = false,
        fallbackVirtualizerLevel: Int = 50,
        fallbackSpatialAudioEnabled: Boolean = false,
        fallbackSpatialRoomSize: Int = 50,
        fallbackSpatialWidth: Int = 65,
        fallbackSpatialWarmth: Int = 40,
        onApplyHydrated: suspend (DeviceAcousticProfile) -> Unit
    ): DeviceAcousticProfile? {
        val normKey = DeviceAcousticProfile.normalizeAddress(rawAddress) ?: return null
        if (_lastHydratedDeviceKey.value == normKey) return null
        _lastHydratedDeviceKey.value = normKey

        val saved = settingsRepository.getDeviceProfile(normKey)
        if (saved != null) {
            val resolvedEq = availableEqProfiles.firstOrNull { it.id == saved.eqProfileId }
            settingsRepository.setPreferredListeningMode(saved.listeningMode)
            settingsRepository.setAncStrengthPercent(saved.ancStrengthPercent)
            settingsRepository.setWindNoiseReductionEnabled(saved.windNoiseReduction)
            settingsRepository.setEarbudFinish(saved.earbudFinish)
            settingsRepository.setBassBoostSettings(saved.bassBoostEnabled, saved.bassBoostLevel)
            settingsRepository.setVirtualizerSettings(saved.virtualizerEnabled, saved.virtualizerLevel)
            settingsRepository.setSpatialSettings(
                saved.spatialAudioEnabled,
                saved.spatialRoomSize,
                saved.spatialWidth,
                saved.spatialWarmth
            )
            if (resolvedEq != null) {
                settingsRepository.setActiveEqProfileId(resolvedEq.id)
                bluetoothRepository.applyEqProfile(resolvedEq)
            }
            bluetoothRepository.setListeningMode(saved.listeningMode)
            bluetoothRepository.setAncTuning(saved.ancStrengthPercent, saved.windNoiseReduction)
            onApplyHydrated(saved)
            return saved
        } else {
            val initial = DeviceAcousticProfile(
                normalizedAddress = normKey,
                deviceName = deviceName?.takeIf { it.isNotBlank() } ?: "Ronin Eclipse",
                listeningMode = fallbackMode,
                ancStrengthPercent = fallbackAncStrength.coerceIn(25, 100),
                windNoiseReduction = fallbackWind,
                eqProfileId = fallbackEqId,
                earbudFinish = fallbackFinish,
                bassBoostEnabled = fallbackBassBoostEnabled,
                bassBoostLevel = fallbackBassBoostLevel.coerceIn(0, 100),
                virtualizerEnabled = fallbackVirtualizerEnabled,
                virtualizerLevel = fallbackVirtualizerLevel.coerceIn(0, 100),
                spatialAudioEnabled = fallbackSpatialAudioEnabled,
                spatialRoomSize = fallbackSpatialRoomSize.coerceIn(10, 100),
                spatialWidth = fallbackSpatialWidth.coerceIn(10, 100),
                spatialWarmth = fallbackSpatialWarmth.coerceIn(0, 100),
                updatedAtEpochMs = System.currentTimeMillis()
            )
            settingsRepository.saveDeviceProfile(initial)
            return null
        }
    }

    fun clearSessionHydration() {
        _lastHydratedDeviceKey.value = null
    }

    suspend fun snapshotActiveDeviceProfile(
        deviceName: String?,
        listeningMode: ListeningMode,
        ancStrengthPercent: Int,
        windNoiseReduction: Boolean,
        eqProfileId: String,
        earbudFinish: EarbudFinish,
        bassBoostEnabled: Boolean = false,
        bassBoostLevel: Int = 50,
        virtualizerEnabled: Boolean = false,
        virtualizerLevel: Int = 50,
        spatialAudioEnabled: Boolean = false,
        spatialRoomSize: Int = 50,
        spatialWidth: Int = 65,
        spatialWarmth: Int = 40
    ) {
        val conn = bluetoothRepository.connectionState.value
        if (conn.phase != ConnectionPhase.READY) return
        val normKey = DeviceAcousticProfile.normalizeAddress(conn.deviceId) ?: return
        val profile = DeviceAcousticProfile(
            normalizedAddress = normKey,
            deviceName = deviceName?.takeIf { it.isNotBlank() } ?: conn.deviceName ?: "Ronin Eclipse",
            listeningMode = listeningMode,
            ancStrengthPercent = ancStrengthPercent.coerceIn(25, 100),
            windNoiseReduction = windNoiseReduction,
            eqProfileId = eqProfileId,
            earbudFinish = earbudFinish,
            bassBoostEnabled = bassBoostEnabled,
            bassBoostLevel = bassBoostLevel.coerceIn(0, 100),
            virtualizerEnabled = virtualizerEnabled,
            virtualizerLevel = virtualizerLevel.coerceIn(0, 100),
            spatialAudioEnabled = spatialAudioEnabled,
            spatialRoomSize = spatialRoomSize.coerceIn(10, 100),
            spatialWidth = spatialWidth.coerceIn(10, 100),
            spatialWarmth = spatialWarmth.coerceIn(0, 100),
            updatedAtEpochMs = System.currentTimeMillis()
        )
        settingsRepository.saveDeviceProfile(profile)
    }
}
