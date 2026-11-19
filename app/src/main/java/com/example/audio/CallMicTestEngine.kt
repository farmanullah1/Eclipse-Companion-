package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Lightweight microphone level meter and optional headphone-only loopback monitor
 * for testing earbud call voice pickup cleanly without saving audio.
 */
class CallMicTestEngine(private val context: Context) {

    private val _phase = MutableStateFlow(HearingAssistPhase.STOPPED)
    val phase: StateFlow<HearingAssistPhase> = _phase.asStateFlow()

    private val _signalLevelDb = MutableStateFlow(-60.0f)
    val signalLevelDb: StateFlow<Float> = _signalLevelDb.asStateFlow()

    private val _normalizedLevel = MutableStateFlow(0.0f)
    val normalizedLevel: StateFlow<Float> = _normalizedLevel.asStateFlow()

    private val _isClipping = MutableStateFlow(false)
    val isClipping: StateFlow<Boolean> = _isClipping.asStateFlow()

    private val _monitorEnabled = MutableStateFlow(false)
    val monitorEnabled: StateFlow<Boolean> = _monitorEnabled.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val isRunning = AtomicBoolean(false)
    private var workerThread: Thread? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null

    fun setMonitorEnabled(enabled: Boolean) {
        _monitorEnabled.value = enabled
    }

    fun clearError() {
        _errorMessage.value = null
    }

    @SuppressLint("MissingPermission")
    @Synchronized
    fun start(): Boolean {
        if (isRunning.get()) return true

        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            _phase.value = HearingAssistPhase.ERROR
            _errorMessage.value = "Microphone permission is required to test call voice pickup."
            return false
        }

        _phase.value = HearingAssistPhase.PREPARING_AUDIO
        _errorMessage.value = null

        return try {
            val minRec = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val minPlay = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minRec <= 0 || minPlay <= 0) {
                _phase.value = HearingAssistPhase.ERROR
                _errorMessage.value = "Device microphone or audio buffer is unavailable."
                return false
            }

            val bufBytes = maxOf(minRec, minPlay, BUFFER_FRAMES * 2) * 2
            val record = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufBytes
            )

            val track = AudioTrack(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
                AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build(),
                bufBytes,
                AudioTrack.MODE_STREAM,
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )

            if (record.state != AudioRecord.STATE_INITIALIZED || track.state != AudioTrack.STATE_INITIALIZED) {
                try { record.release() } catch (_: Exception) {}
                try { track.release() } catch (_: Exception) {}
                _phase.value = HearingAssistPhase.ERROR
                _errorMessage.value = "Could not open microphone stream for Call Voice Test."
                return false
            }

            audioRecord = record
            audioTrack = track
            record.startRecording()
            track.play()

            isRunning.set(true)
            _phase.value = HearingAssistPhase.RUNNING

            workerThread = Thread({
                val buf = ShortArray(BUFFER_FRAMES)
                val attenuated = ShortArray(BUFFER_FRAMES)
                while (isRunning.get()) {
                    val read = try {
                        audioRecord?.read(buf, 0, BUFFER_FRAMES) ?: -1
                    } catch (_: Exception) {
                        -1
                    }
                    if (read <= 0) break

                    var sumSq = 0.0
                    var maxAbs = 0
                    for (i in 0 until read) {
                        val s = buf[i].toInt()
                        val a = abs(s)
                        if (a > maxAbs) maxAbs = a
                        sumSq += (s.toDouble() * s.toDouble())
                        // Safe -6 dB monitor loopback only when user opted in
                        attenuated[i] = (s * 0.45f).toInt().toShort()
                    }
                    val rms = sqrt(sumSq / read.coerceAtLeast(1)) / 32768.0
                    val db = if (rms > 1e-6) (20.0 * log10(rms)).toFloat().coerceIn(-60f, 0f) else -60f
                    val norm = ((db + 60f) / 60f).coerceIn(0f, 1f)

                    _signalLevelDb.value = db
                    _normalizedLevel.value = norm
                    _isClipping.value = maxAbs > (32767 * 0.85f)

                    if (_monitorEnabled.value) {
                        try {
                            audioTrack?.write(attenuated, 0, read)
                        } catch (_: Exception) {}
                    }
                }
            }, "CallMicTest-Worker").apply {
                priority = Thread.NORM_PRIORITY + 1
                start()
            }
            true
        } catch (se: SecurityException) {
            releaseResources()
            _phase.value = HearingAssistPhase.ERROR
            _errorMessage.value = "Microphone access denied. Grant permission to test your mic."
            false
        } catch (e: Exception) {
            releaseResources()
            _phase.value = HearingAssistPhase.ERROR
            _errorMessage.value = "Mic test failed: ${e.message ?: "Audio device busy"}"
            false
        }
    }

    @Synchronized
    fun stop() {
        val wasRunning = isRunning.getAndSet(false)
        try {
            workerThread?.interrupt()
            workerThread?.join(400)
        } catch (_: Exception) {}
        workerThread = null
        releaseResources()
        _signalLevelDb.value = -60.0f
        _normalizedLevel.value = 0.0f
        _isClipping.value = false
        _phase.value = HearingAssistPhase.STOPPED
        if (!wasRunning) return
    }

    private fun releaseResources() {
        try { audioRecord?.stop() } catch (_: Exception) {}
        try { audioRecord?.release() } catch (_: Exception) {}
        audioRecord = null
        try { audioTrack?.stop() } catch (_: Exception) {}
        try { audioTrack?.release() } catch (_: Exception) {}
        audioTrack = null
    }

    companion object {
        const val SAMPLE_RATE = 16000
        const val BUFFER_FRAMES = 256
    }
}
