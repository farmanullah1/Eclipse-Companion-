package com.example.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

class HearingAssistEngine(
    private val context: Context,
    private val onAutoStopped: (() -> Unit)? = null
) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val processor = AudioProcessor(SAMPLE_RATE)

    private val _phase = MutableStateFlow(HearingAssistPhase.STOPPED)
    val phase: StateFlow<HearingAssistPhase> = _phase.asStateFlow()

    private val _settings = MutableStateFlow(HearingAssistSettings())
    val settings: StateFlow<HearingAssistSettings> = _settings.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _signalLevelDb = MutableStateFlow(-60.0f)
    val signalLevelDb: StateFlow<Float> = _signalLevelDb.asStateFlow()

    private val _normalizedSignalLevel = MutableStateFlow(0.0f)
    val normalizedSignalLevel: StateFlow<Float> = _normalizedSignalLevel.asStateFlow()

    private val _peakLimiterEngaged = MutableStateFlow(false)
    val peakLimiterEngaged: StateFlow<Boolean> = _peakLimiterEngaged.asStateFlow()

    private val isRunning = AtomicBoolean(false)
    private val resourceLock = Any()
    private var workerThread: Thread? = null

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var activeFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (isRunning.get()) {
                    _errorMessage.value = "Hearing Assist paused because another app or call claimed audio focus."
                    stop()
                    onAutoStopped?.invoke()
                }
            }
        }
    }

    fun updateSettings(newSettings: HearingAssistSettings) {
        _settings.value = newSettings
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private fun acquireAudioFocus(): Boolean {
        val am = audioManager ?: return true
        return try {
            val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build()
                activeFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    focusChangeListener,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
                )
            }
            if (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                hasAudioFocus = true
                true
            } else {
                _phase.value = HearingAssistPhase.ERROR
                _errorMessage.value = "Audio focus unavailable — pause active call or media and retry."
                false
            }
        } catch (_: Exception) {
            true
        }
    }

    private fun releaseAudioFocus() {
        val am = audioManager ?: return
        if (!hasAudioFocus && activeFocusRequest == null) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                activeFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusChangeListener)
            }
        } catch (_: Exception) {
        } finally {
            activeFocusRequest = null
            hasAudioFocus = false
        }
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
            _errorMessage.value = "Microphone permission is required for Hearing Assist."
            return false
        }

        _phase.value = HearingAssistPhase.PREPARING_AUDIO
        _errorMessage.value = null

        if (!acquireAudioFocus()) {
            return false
        }

        try {
            val minRecordBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            val minTrackBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minRecordBuf <= 0 || minTrackBuf <= 0) {
                releaseAudioFocus()
                _phase.value = HearingAssistPhase.ERROR
                _errorMessage.value = "Audio hardware buffers are unavailable for Hearing Assist."
                return false
            }

            val bufferSize = maxOf(minRecordBuf * 2, minTrackBuf, BUFFER_FRAMES * 4)

            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val audioFormat = AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .build()

            audioTrack = AudioTrack(
                audioAttributes,
                audioFormat,
                bufferSize * 2,
                AudioTrack.MODE_STREAM,
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED ||
                audioTrack?.state != AudioTrack.STATE_INITIALIZED) {
                releaseResources()
                releaseAudioFocus()
                _phase.value = HearingAssistPhase.ERROR
                _errorMessage.value = "Unable to initialize audio hardware for Hearing Assist"
                return false
            }

            audioRecord?.startRecording()
            audioTrack?.play()
            processor.reset()
            isRunning.set(true)
            _phase.value = HearingAssistPhase.RUNNING

            workerThread = Thread({
                val inputBuffer = ShortArray(BUFFER_FRAMES)
                val outputStereoBuffer = ShortArray(BUFFER_FRAMES * 2)
                var unexpectedError = false

                var frameCounter = 0
                while (isRunning.get()) {
                    val read = try {
                        audioRecord?.read(inputBuffer, 0, BUFFER_FRAMES) ?: -1
                    } catch (_: Exception) {
                        -1
                    }
                    if (read > 0) {
                        processor.processStereoBuffer(inputBuffer, outputStereoBuffer, read, _settings.value)
                        try {
                            audioTrack?.write(outputStereoBuffer, 0, read * 2)
                        } catch (_: Exception) {
                            unexpectedError = true
                            break
                        }
                        frameCounter++
                        if (frameCounter % 3 == 0) {
                            _signalLevelDb.value = processor.lastSignalDb
                            _normalizedSignalLevel.value = processor.lastNormalizedLevel
                            _peakLimiterEngaged.value = processor.lastPeakLimited
                        }
                    } else if (read < 0) {
                        unexpectedError = isRunning.get()
                        break
                    }
                }

                if (unexpectedError && isRunning.getAndSet(false)) {
                    releaseResources()
                    releaseAudioFocus()
                    _signalLevelDb.value = -60.0f
                    _normalizedSignalLevel.value = 0.0f
                    _peakLimiterEngaged.value = false
                    _errorMessage.value = "Hearing Assist stream was interrupted by the system."
                    _phase.value = HearingAssistPhase.ERROR
                    onAutoStopped?.invoke()
                }
            }, "HearingAssist-Worker").apply {
                priority = Thread.MAX_PRIORITY
                start()
            }

            return true
        } catch (se: SecurityException) {
            releaseResources()
            releaseAudioFocus()
            _phase.value = HearingAssistPhase.ERROR
            _errorMessage.value = "Microphone permission is required for Hearing Assist."
            return false
        } catch (e: Exception) {
            releaseResources()
            releaseAudioFocus()
            _phase.value = HearingAssistPhase.ERROR
            _errorMessage.value = "Hearing assist failed to start: ${e.message}"
            return false
        }
    }

    @Synchronized
    fun stop() {
        isRunning.set(false)
        val threadToJoin = workerThread
        workerThread = null
        // Stop/release hardware streams before joining so blocking AudioRecord.read() unblocks promptly
        releaseResources()
        try {
            threadToJoin?.interrupt()
            threadToJoin?.join(500)
        } catch (_: Exception) {}

        releaseAudioFocus()
        _signalLevelDb.value = -60.0f
        _normalizedSignalLevel.value = 0.0f
        _peakLimiterEngaged.value = false
        _phase.value = HearingAssistPhase.STOPPED
    }

    private fun releaseResources() {
        synchronized(resourceLock) {
            try {
                audioRecord?.stop()
            } catch (_: Exception) {}
            try {
                audioRecord?.release()
            } catch (_: Exception) {}
            audioRecord = null

            try {
                audioTrack?.stop()
            } catch (_: Exception) {}
            try {
                audioTrack?.release()
            } catch (_: Exception) {}
            audioTrack = null
        }
    }

    companion object {
        const val SAMPLE_RATE = 16000
        const val BUFFER_FRAMES = 256
    }
}
