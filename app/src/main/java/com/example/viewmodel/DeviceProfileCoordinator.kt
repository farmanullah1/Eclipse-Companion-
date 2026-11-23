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
 * Coordinates per-earbud saved profile memory (EQ, ANC mode/strength, wind reduction, colorway finish)
 * keyed by normalized Bluetooth MAC address or virtual demo ID.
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
        earbudFinish: EarbudFinish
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
            updatedAtEpochMs = System.currentTimeMillis()
        )
        settingsRepository.saveDeviceProfile(profile)
    }
}
