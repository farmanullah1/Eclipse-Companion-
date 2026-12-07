package com.example.viewmodel

import com.example.bluetooth.BluetoothRepository
import com.example.data.SettingsRepository
import com.example.domain.EqBand
import com.example.domain.EqPresetCategory
import com.example.domain.EqProfile
import com.example.domain.FullBackupCodec
import com.example.domain.FullBackupPayload
import com.example.domain.OfflineJsonWriter
import com.example.domain.OnboardingStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Coordinates 10-band EQ profile selection, band tuning, A/B bypass,
 * hearing calibration curves, and v1/v2 backup import/export.
 */
class EqStudioCoordinator(
    private val scope: CoroutineScope,
    private val settingsRepository: SettingsRepository,
    private val bluetoothRepository: BluetoothRepository,
    private val onProfileActivated: suspend (EqProfile) -> Unit,
    private val onNotify: (String, Boolean) -> Unit
) {
    val savedEqProfiles: StateFlow<List<EqProfile>> = settingsRepository.savedEqProfiles.stateIn(
        scope,
        SharingStarted.WhileSubscribed(5000),
        EqProfile.OFFICIAL_MOOD_PRESETS + EqProfile.OFFICIAL_ARTIST_PRESETS + EqProfile.DEFAULT_CUSTOM_PRESETS
    )

    private val _activeEqProfile = MutableStateFlow<EqProfile>(EqProfile.OFFICIAL_MOOD_PRESETS.first())
    val activeEqProfile: StateFlow<EqProfile> = _activeEqProfile.asStateFlow()

    private val _eqImportError = MutableStateFlow<String?>(null)
    val eqImportError: StateFlow<String?> = _eqImportError.asStateFlow()

    private val _isAbBypassActive = MutableStateFlow(false)
    val isAbBypassActive: StateFlow<Boolean> = _isAbBypassActive.asStateFlow()
    private var preBypassProfile: EqProfile? = null

    init {
        scope.launch {
            combine(settingsRepository.activeEqProfileId, savedEqProfiles) { activeId, profiles ->
                profiles.find { it.id == activeId } ?: profiles.firstOrNull()
            }.collect { matched ->
                if (matched != null) {
                    _activeEqProfile.value = matched
                }
            }
        }
    }

    fun clearEqImportError() {
        _eqImportError.value = null
    }

    fun clearBypassState() {
        _isAbBypassActive.value = false
        preBypassProfile = null
    }

    fun setActiveProfileDirect(profile: EqProfile) {
        clearBypassState()
        _activeEqProfile.value = profile
    }

    fun updateActiveEqBand(centerHz: Int, gainDb: Float) {
        if (_isAbBypassActive.value) {
            clearBypassState()
        }
        val updated = _activeEqProfile.value.updateBand(centerHz, gainDb)
        _activeEqProfile.value = updated
        scope.launch {
            if (updated.isUserEditable) {
                settingsRepository.saveEqProfile(updated)
            }
            bluetoothRepository.applyEqProfile(updated)
            settingsRepository.markOnboardingStepCompleted(OnboardingStep.EQ_CONFIGURED)
            onProfileActivated(updated)
        }
    }

    fun selectEqProfile(profile: EqProfile, announce: Boolean = true) {
        clearBypassState()
        _activeEqProfile.value = profile
        scope.launch {
            settingsRepository.setActiveEqProfileId(profile.id)
            bluetoothRepository.applyEqProfile(profile)
            settingsRepository.markOnboardingStepCompleted(OnboardingStep.EQ_CONFIGURED)
            onProfileActivated(profile)
            if (announce) {
                onNotify("EQ '${profile.name}' selected", false)
            }
        }
    }

    fun resetActiveEqProfile() {
        clearBypassState()
        val flat = _activeEqProfile.value.copy(bands = EqProfile.FREQUENCIES.map { EqBand(it, 0.0f) })
        _activeEqProfile.value = flat
        scope.launch {
            if (flat.isUserEditable) {
                settingsRepository.saveEqProfile(flat)
            }
            bluetoothRepository.applyEqProfile(flat)
            onNotify("EQ profile reset to flat", false)
        }
    }

    fun saveCustomEqProfile(name: String) {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) {
            onNotify("Please enter a preset name", true)
            return
        }
        val newProfile = EqProfile(
            id = "custom_${System.currentTimeMillis()}",
            name = cleaned.take(32),
            category = EqPresetCategory.CUSTOM,
            bands = _activeEqProfile.value.bands,
            isUserEditable = true
        )
        scope.launch {
            clearBypassState()
            settingsRepository.saveEqProfile(newProfile)
            settingsRepository.setActiveEqProfileId(newProfile.id)
            _activeEqProfile.value = newProfile
            bluetoothRepository.applyEqProfile(newProfile)
            settingsRepository.markOnboardingStepCompleted(OnboardingStep.EQ_CONFIGURED)
            onProfileActivated(newProfile)
            onNotify("Saved '${newProfile.name}' as custom preset", false)
        }
    }

    fun deleteCustomEqProfile(profileId: String) {
        scope.launch {
            settingsRepository.deleteEqProfile(profileId)
            if (_activeEqProfile.value.id == profileId) {
                clearBypassState()
                val fallback = EqProfile.DEFAULT_PROFILE
                _activeEqProfile.value = fallback
                settingsRepository.setActiveEqProfileId(fallback.id)
                bluetoothRepository.applyEqProfile(fallback)
                onProfileActivated(fallback)
            }
            onNotify("Custom preset deleted", false)
        }
    }

    fun duplicateEqProfile(profile: EqProfile) {
        val duplicated = EqProfile(
            id = "custom_copy_${System.currentTimeMillis()}",
            name = "${profile.name} Copy".take(32),
            category = EqPresetCategory.CUSTOM,
            bands = profile.bands.map { it.copy() },
            isUserEditable = true
        )
        scope.launch {
            clearBypassState()
            settingsRepository.saveEqProfile(duplicated)
            settingsRepository.setActiveEqProfileId(duplicated.id)
            _activeEqProfile.value = duplicated
            bluetoothRepository.applyEqProfile(duplicated)
            onProfileActivated(duplicated)
            onNotify("Duplicated '${profile.name}' to Custom presets", false)
        }
    }

    fun renameCustomEqProfile(profileId: String, newName: String) {
        val cleaned = newName.trim().take(32)
        if (cleaned.isEmpty()) {
            onNotify("Preset name cannot be blank", true)
            return
        }
        scope.launch {
            settingsRepository.renameEqProfile(profileId, cleaned)
            if (_activeEqProfile.value.id == profileId) {
                _activeEqProfile.value = _activeEqProfile.value.copy(name = cleaned)
            }
            onNotify("Renamed preset to '$cleaned'", false)
        }
    }

    fun toggleAbBypass() {
        if (_isAbBypassActive.value) {
            preBypassProfile?.let { saved ->
                _activeEqProfile.value = saved
                scope.launch { bluetoothRepository.applyEqProfile(saved) }
            }
            _isAbBypassActive.value = false
            onNotify("A/B: Restored custom EQ curve", false)
        } else {
            val current = _activeEqProfile.value
            preBypassProfile = current
            val flat = current.copy(bands = EqProfile.FREQUENCIES.map { EqBand(it, 0.0f) })
            _activeEqProfile.value = flat
            _isAbBypassActive.value = true
            scope.launch { bluetoothRepository.applyEqProfile(flat) }
            onNotify("A/B: Comparing against Flat (0 dB)", false)
        }
    }

    fun applyHearingTestCompensation(testResults: Map<Int, Float>) {
        val compensatedBands = EqProfile.FREQUENCIES.map { hz ->
            val closestTestedHz = testResults.keys.minByOrNull { kotlin.math.abs(it - hz) } ?: 1000
            val thresholdFraction = testResults[closestTestedHz] ?: 0.5f
            val delta = (thresholdFraction - 0.15f) / 0.35f
            val gain = (delta * 6.0f).coerceIn(-3.0f, 7.5f)
            val roundedGain = kotlin.math.round(gain * 2) / 2.0f
            EqBand(hz, roundedGain)
        }
        val customProfile = EqProfile(
            id = "hearing_calibrated_${System.currentTimeMillis()}",
            name = "Personal Hearing Curve",
            category = EqPresetCategory.CUSTOM,
            bands = compensatedBands,
            isUserEditable = true
        )
        scope.launch {
            clearBypassState()
            settingsRepository.saveEqProfile(customProfile)
            settingsRepository.setActiveEqProfileId(customProfile.id)
            _activeEqProfile.value = customProfile
            bluetoothRepository.applyEqProfile(customProfile)
            onProfileActivated(customProfile)
            onNotify("Calibrated EQ applied & saved to presets!", false)
        }
    }

    suspend fun exportFullBackupJson(): String {
        val snapshot = settingsRepository.exportFullBackupSnapshot()
        return withContext(Dispatchers.Default) {
            FullBackupCodec.encode(snapshot)
        }
    }

    fun importFullBackupJson(
        rawJson: String,
        onSuccess: (FullBackupPayload) -> Unit = {},
        onResult: (Boolean) -> Unit = {}
    ) {
        scope.launch {
            val decoded = withContext(Dispatchers.Default) {
                FullBackupCodec.decode(rawJson)
            }
            if (decoded.isFailure) {
                val errMsg = decoded.exceptionOrNull()?.message ?: "Invalid backup JSON format"
                _eqImportError.value = errMsg
                onNotify(errMsg, true)
                onResult(false)
                return@launch
            }
            val payload = decoded.getOrThrow()
            _eqImportError.value = null
            clearBypassState()
            settingsRepository.applyFullBackup(payload)
            val summary = payload.sectionSummary().joinToString(", ").ifEmpty { "Settings" }
            onNotify("Restored backup: $summary", false)
            onSuccess(payload)
            onResult(true)
        }
    }

    fun exportCustomProfilesJson(): String {
        val customOnly = savedEqProfiles.value.filter { it.category == EqPresetCategory.CUSTOM }
        val list = customOnly.map { p ->
            linkedMapOf<String, Any?>(
                "version" to 1,
                "name" to p.name,
                "bands" to p.bands.map { b ->
                    linkedMapOf<String, Any?>(
                        "hz" to b.centerHz,
                        "gain" to b.gainDb.toDouble()
                    )
                }
            )
        }
        return OfflineJsonWriter.writePretty(list)
    }

    fun importCustomProfilesJson(jsonStr: String, onResult: (Boolean) -> Unit = {}) {
        val trimmed = jsonStr.trim()
        if (trimmed.startsWith("{")) {
            importFullBackupJson(trimmed, onResult = onResult)
            return
        }
        scope.launch {
            val parsedResult = withContext(Dispatchers.Default) {
                MainViewModel.parseAndValidateEqJson(jsonStr)
            }
            if (parsedResult.isFailure) {
                val errMsg = parsedResult.exceptionOrNull()?.message ?: "Invalid EQ profile JSON format"
                _eqImportError.value = errMsg
                onNotify(errMsg, true)
                onResult(false)
                return@launch
            }
            val profiles = parsedResult.getOrNull().orEmpty()
            _eqImportError.value = null
            profiles.forEach { settingsRepository.saveEqProfile(it) }
            onNotify("Successfully imported ${profiles.size} custom EQ preset(s)", false)
            onResult(true)
        }
    }
}
