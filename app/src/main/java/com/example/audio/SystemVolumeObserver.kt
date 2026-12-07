package com.example.audio

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Observes live Android media stream volume changes via Settings.System ContentObserver
 * and provides safe volume capping helpers for the hearing-safety banner.
 */
class SystemVolumeObserver(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _volumePercent = MutableStateFlow(readCurrentVolumePercent())
    val volumePercent: StateFlow<Int> = _volumePercent.asStateFlow()

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            super.onChange(selfChange)
            refreshNow()
        }

        override fun onChange(selfChange: Boolean, uri: Uri?) {
            super.onChange(selfChange, uri)
            refreshNow()
        }
    }

    private var registered = false

    init {
        register()
    }

    fun register() {
        if (registered) return
        try {
            appContext.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                observer
            )
            registered = true
        } catch (_: Exception) {
            registered = false
        }
    }

    fun unregister() {
        if (!registered) return
        try {
            appContext.contentResolver.unregisterContentObserver(observer)
        } catch (_: Exception) {
        } finally {
            registered = false
        }
    }

    fun refreshNow(): Int {
        val current = readCurrentVolumePercent()
        _volumePercent.value = current
        return current
    }

    fun isActivelyPlayingMedia(): Boolean {
        return try {
            audioManager?.isMusicActive == true
        } catch (_: Exception) {
            false
        }
    }

    fun isInVoiceCall(): Boolean {
        return try {
            val mode = audioManager?.mode ?: AudioManager.MODE_NORMAL
            mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION
        } catch (_: Exception) {
            false
        }
    }

    data class VolumeCapResult(
        val volumePercent: Int,
        val applied: Boolean,
        val failureReason: String? = null
    )

    /**
     * Lowers STREAM_MUSIC volume down to [targetPercent] (default 70%) without ever raising volume.
     */
    fun capMediaVolume(targetPercent: Int = 70): Int {
        return capMediaVolumeWithStatus(targetPercent).volumePercent
    }

    fun capMediaVolumeWithStatus(targetPercent: Int = 70): VolumeCapResult {
        val am = audioManager ?: return VolumeCapResult(refreshNow(), false, "Audio service unavailable.")
        return try {
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val currentIdx = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val targetIdx = computeTargetVolumeIndex(currentIdx, maxVol, targetPercent)
            if (targetIdx < currentIdx && maxVol > 0) {
                am.setStreamVolume(AudioManager.STREAM_MUSIC, targetIdx, 0)
            }
            VolumeCapResult(volumePercent = refreshNow(), applied = true)
        } catch (se: SecurityException) {
            VolumeCapResult(
                volumePercent = refreshNow(),
                applied = false,
                failureReason = "Volume change blocked by Do Not Disturb or device policy."
            )
        } catch (e: Exception) {
            VolumeCapResult(
                volumePercent = refreshNow(),
                applied = false,
                failureReason = e.message ?: "Unable to adjust system media volume."
            )
        }
    }

    private fun readCurrentVolumePercent(): Int {
        return try {
            val am = audioManager ?: return 55
            val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (maxVol <= 0) return 55
            val current = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            ((current.toFloat() / maxVol.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } catch (_: Exception) {
            55
        }
    }

    companion object {
        fun computeTargetVolumeIndex(
            currentIndex: Int,
            maxIndex: Int,
            targetPercent: Int = 70
        ): Int {
            if (maxIndex <= 0) return 0
            val clampedTargetPct = targetPercent.coerceIn(10, 100)
            val safeIdx = floor(maxIndex * (clampedTargetPct / 100f)).roundToInt().coerceIn(1, maxIndex)
            return minOf(currentIndex.coerceIn(0, maxIndex), safeIdx)
        }
    }
}
