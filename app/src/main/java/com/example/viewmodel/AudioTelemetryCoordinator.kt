package com.example.viewmodel

import com.example.audio.AudioRouteMonitor
import com.example.audio.SystemVolumeObserver
import com.example.data.SettingsRepository
import com.example.domain.DailyDoseAccumulator
import com.example.domain.DailyDoseLedger
import com.example.domain.VolumeExposureZone
import com.example.domain.VolumeHealthCalculator
import com.example.domain.VolumeHealthSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Coordinates live Android media volume observation, calendar-day safe listening dose accumulation,
 * and the real-time loud-volume safety warning banner.
 */
class AudioTelemetryCoordinator(
    private val scope: CoroutineScope,
    private val settingsRepository: SettingsRepository,
    val volumeObserver: SystemVolumeObserver,
    private val audioRouteMonitor: AudioRouteMonitor
) {
    val systemVolumePercent: StateFlow<Int> = volumeObserver.volumePercent

    private val _dailyDoseLedger = MutableStateFlow(
        DailyDoseLedger(epochDay = DailyDoseAccumulator.currentEpochDay())
    )
    val dailyDoseLedger: StateFlow<DailyDoseLedger> = _dailyDoseLedger.asStateFlow()

    private val _safeVolumeLimitEnabled = MutableStateFlow(true)
    val safeVolumeLimitEnabled: StateFlow<Boolean> = _safeVolumeLimitEnabled.asStateFlow()

    private val _dailyNoiseDosePercent = MutableStateFlow(0)
    val dailyNoiseDosePercent: StateFlow<Int> = _dailyNoiseDosePercent.asStateFlow()

    private val _bannerDismissedAtDba = MutableStateFlow<Int?>(null)

    val volumeHealthSnapshot: StateFlow<VolumeHealthSnapshot> = combine(
        systemVolumePercent,
        _dailyNoiseDosePercent,
        _safeVolumeLimitEnabled
    ) { volumePct, dosePct, limitOn ->
        VolumeHealthCalculator.compute(
            volumePercent = volumePct,
            dailyDosePercent = dosePct,
            safeLimitEnabled = limitOn
        )
    }.stateIn(
        scope,
        SharingStarted.WhileSubscribed(5000),
        VolumeHealthCalculator.compute(volumeObserver.volumePercent.value, 0, true)
    )

    val shouldShowLoudVolumeBanner: StateFlow<Boolean> = combine(
        volumeHealthSnapshot,
        audioRouteMonitor.routeState,
        _bannerDismissedAtDba
    ) { snap, route, dismissedDba ->
        val onPersonalAudio = route.isBluetoothHeadsetConnected || route.isWiredHeadsetConnected
        val inLoudZone = snap.zone == VolumeExposureZone.LOUD
        if (!inLoudZone) {
            false
        } else if (!onPersonalAudio && snap.volumePercent < 85) {
            false
        } else {
            dismissedDba == null || snap.estimatedDba > dismissedDba + 2
        }
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), false)

    private var lastDoseTickAtMs: Long = System.currentTimeMillis()
    private var lastPersistedDoseAtMs: Long = 0L

    init {
        scope.launch {
            settingsRepository.dailyDoseLedger.collect { ledger ->
                val today = DailyDoseAccumulator.currentEpochDay()
                val normalized = if (ledger.epochDay == today) ledger else DailyDoseLedger(epochDay = today)
                _dailyDoseLedger.value = normalized
                _dailyNoiseDosePercent.value = normalized.roundedDosePercent
            }
        }
    }

    fun setSafeVolumeLimitEnabled(enabled: Boolean) {
        _safeVolumeLimitEnabled.value = enabled
    }

    fun refreshVolumeNow(): Int {
        val vol = volumeObserver.refreshNow()
        val snap = VolumeHealthCalculator.compute(vol, _dailyNoiseDosePercent.value, _safeVolumeLimitEnabled.value)
        if (snap.zone != VolumeExposureZone.LOUD) {
            _bannerDismissedAtDba.value = null
        }
        return vol
    }

    fun capVolumeToSafeLevel(targetPercent: Int = 70): Int {
        return capVolumeToSafeLevelWithStatus(targetPercent).volumePercent
    }

    fun capVolumeToSafeLevelWithStatus(targetPercent: Int = 70): SystemVolumeObserver.VolumeCapResult {
        val result = volumeObserver.capMediaVolumeWithStatus(targetPercent)
        if (result.applied) {
            _bannerDismissedAtDba.value = null
        }
        return result
    }

    fun dismissLoudVolumeBanner() {
        _bannerDismissedAtDba.value = volumeHealthSnapshot.value.estimatedDba
    }

    fun isInVoiceCall(): Boolean = volumeObserver.isInVoiceCall()

    fun isActivelyPlayingMedia(): Boolean = volumeObserver.isActivelyPlayingMedia()

    suspend fun tickDailyDose(isConnectedReady: Boolean, nowMs: Long = System.currentTimeMillis()) {
        val elapsed = (nowMs - lastDoseTickAtMs).coerceIn(0L, 60_000L)
        lastDoseTickAtMs = nowMs

        val route = audioRouteMonitor.routeState.value
        val personalAudioActive = isConnectedReady || route.isBluetoothHeadsetConnected || route.isWiredHeadsetConnected
        val activelyStreaming = personalAudioActive && volumeObserver.isActivelyPlayingMedia()
        val currentDba = volumeHealthSnapshot.value.estimatedDba
        val today = DailyDoseAccumulator.currentEpochDay(nowMs)

        val updated = DailyDoseAccumulator.accumulate(
            current = _dailyDoseLedger.value,
            currentEpochDay = today,
            estimatedDba = currentDba,
            elapsedMillis = elapsed,
            isActivelyStreaming = activelyStreaming,
            nowEpochMs = nowMs
        )

        val dayRolledOver = updated.epochDay != _dailyDoseLedger.value.epochDay
        _dailyDoseLedger.value = updated
        _dailyNoiseDosePercent.value = updated.roundedDosePercent

        if (dayRolledOver || (activelyStreaming && nowMs - lastPersistedDoseAtMs >= 15_000L)) {
            lastPersistedDoseAtMs = nowMs
            settingsRepository.updateDailyDoseLedger(updated)
        }
    }

    fun release() {
        volumeObserver.unregister()
    }
}
