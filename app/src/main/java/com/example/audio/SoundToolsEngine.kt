package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import com.example.domain.ChannelCheckMode
import com.example.domain.FrequencySweepCalculator
import com.example.domain.SleepFadeCalculator
import com.example.domain.SweepChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

enum class ToolMode(val durationSeconds: Int = 0, val amplitude: Float = 0f) {
    IDLE(0, 0f),
    CLEAN_DUST(60, 0.25f),
    DRAIN_MOISTURE(30, 0.5f),
    RELAXATION(600, 0.35f),
    FIND_MY_EARBUDS(15, 0.65f),
    FIT_TEST(5, 0.35f),
    CHANNEL_CHECK(2, 0.30f),
    FREQUENCY_SWEEP(12, 0.25f),
    HEARING_CALIBRATION(0, 0.15f)
}

enum class RelaxationSound(val displayName: String) {
    RAIN("Gentle Rain"),
    OCEAN("Ocean Waves"),
    ZEN_BELL("Zen Bell Meditation"),
    WHITE_NOISE("Soft White Noise")
}

class SoundToolsEngine(
    private val context: Context,
    private val coroutineScope: CoroutineScope
) {

    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _currentMode = MutableStateFlow(ToolMode.IDLE)
    val currentMode: StateFlow<ToolMode> = _currentMode.asStateFlow()

    private val _progressSeconds = MutableStateFlow(0)
    val progressSeconds: StateFlow<Int> = _progressSeconds.asStateFlow()

    private val _totalDurationSeconds = MutableStateFlow(15)
    val totalDurationSeconds: StateFlow<Int> = _totalDurationSeconds.asStateFlow()

    private val _activeRelaxationSound = MutableStateFlow(RelaxationSound.RAIN)
    val activeRelaxationSound: StateFlow<RelaxationSound> = _activeRelaxationSound.asStateFlow()

    private val _isFadingOut = MutableStateFlow(false)
    val isFadingOut: StateFlow<Boolean> = _isFadingOut.asStateFlow()

    private val _sweepHz = MutableStateFlow(0)
    val sweepHz: StateFlow<Int> = _sweepHz.asStateFlow()

    private val _sweepProgress = MutableStateFlow(0f)
    val sweepProgress: StateFlow<Float> = _sweepProgress.asStateFlow()

    private val _sweepChannel = MutableStateFlow(SweepChannel.BOTH)
    val sweepChannel: StateFlow<SweepChannel> = _sweepChannel.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val isPlaying = AtomicBoolean(false)
    private val playbackGeneration = AtomicLong(0L)
    private val trackLock = Any()
    @Volatile
    private var duckMultiplier: Float = 1.0f
    @Volatile
    private var liveToneAmplitude: Float = 0.15f
    private var playbackJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var lastAutoFadeEnabled: Boolean = true
    private var activeFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus: Boolean = false

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (isPlaying.get()) {
                    _errorMessage.value = "Audio paused because another app or call claimed audio focus."
                    stop()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                duckMultiplier = 0.25f
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                duckMultiplier = 1.0f
            }
        }
    }

    private fun acquireTransientAudioFocus(allowDuckFallback: Boolean = false): Boolean {
        val am = audioManager ?: return true
        val mode = try { am.mode } catch (_: Exception) { AudioManager.MODE_NORMAL }
        if (mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION) {
            _errorMessage.value = "Diagnostic audio paused while a phone or voice call is active."
            return false
        }

        val gainType = if (allowDuckFallback) {
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        } else {
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
        }

        return try {
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = AudioFocusRequest.Builder(gainType)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .build()
                activeFocusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(focusChangeListener, AudioManager.STREAM_MUSIC, gainType)
            }
            if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                hasAudioFocus = true
                true
            } else if (!allowDuckFallback) {
                acquireTransientAudioFocus(allowDuckFallback = true)
            } else {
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

    fun clearError() {
        _errorMessage.value = null
    }

    fun selectRelaxationSound(sound: RelaxationSound, autoFadeOut: Boolean = lastAutoFadeEnabled) {
        _activeRelaxationSound.value = sound
        lastAutoFadeEnabled = autoFadeOut
        if (_currentMode.value == ToolMode.RELAXATION && isPlaying.get()) {
            val currentMins = (_totalDurationSeconds.value / 60).coerceAtLeast(1)
            stop()
            startRelaxation(sound, currentMins, autoFadeOut)
        }
    }

    fun startCleanDust(durationSeconds: Int = ToolMode.CLEAN_DUST.durationSeconds) {
        stop()
        _errorMessage.value = null
        if (!acquireTransientAudioFocus()) return
        _currentMode.value = ToolMode.CLEAN_DUST
        _totalDurationSeconds.value = durationSeconds
        _progressSeconds.value = 0
        duckMultiplier = 1.0f
        isPlaying.set(true)
        val gen = playbackGeneration.get()

        playbackJob = coroutineScope.launch(Dispatchers.Default) {
            val track = createTrackOrReportError("Unable to start Clean Dust audio output.") ?: run {
                stopIfGeneration(gen)
                return@launch
            }
            if (!attachTrackIfActive(track, gen)) return@launch
            try {
                track.play()
                val sampleRate = 44100
                val buffer = ShortArray(1024)
                var phase = 0.0
                val startTime = System.currentTimeMillis()

                while (isActive && isPlaying.get() && playbackGeneration.get() == gen) {
                    val elapsedSec = ((System.currentTimeMillis() - startTime) / 1000).toInt()
                    _progressSeconds.value = elapsedSec
                    if (elapsedSec >= durationSeconds) break

                    val progress = (elapsedSec.toDouble() / durationSeconds).coerceIn(0.0, 1.0)
                    val freq = 350.0 + progress * 300.0
                    val amp = ToolMode.CLEAN_DUST.amplitude * duckMultiplier

                    for (i in buffer.indices) {
                        val sample = sin(phase) * amp
                        buffer[i] = (sample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                        phase += 2.0 * PI * freq / sampleRate
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                    }
                    val written = track.write(buffer, 0, buffer.size)
                    if (written < 0) {
                        _errorMessage.value = "Audio stream interrupted during Clean Dust playback."
                        break
                    }
                }
            } catch (e: Exception) {
                if (playbackGeneration.get() == gen) {
                    _errorMessage.value = "Clean Dust playback error: ${e.message ?: "Audio unavailable"}"
                }
            } finally {
                stopIfGeneration(gen)
            }
        }
    }

    fun startDrainMoisture(durationSeconds: Int = ToolMode.DRAIN_MOISTURE.durationSeconds) {
        stop()
        _errorMessage.value = null
        if (!acquireTransientAudioFocus()) return
        _currentMode.value = ToolMode.DRAIN_MOISTURE
        _totalDurationSeconds.value = durationSeconds
        _progressSeconds.value = 0
        duckMultiplier = 1.0f
        isPlaying.set(true)
        val gen = playbackGeneration.get()

        playbackJob = coroutineScope.launch(Dispatchers.Default) {
            val track = createTrackOrReportError("Unable to start Drain Moisture audio output.") ?: run {
                stopIfGeneration(gen)
                return@launch
            }
            if (!attachTrackIfActive(track, gen)) return@launch
            try {
                track.play()
                val sampleRate = 44100
                val buffer = ShortArray(1024)
                var phase = 0.0
                val startTime = System.currentTimeMillis()

                while (isActive && isPlaying.get() && playbackGeneration.get() == gen) {
                    val elapsedSec = ((System.currentTimeMillis() - startTime) / 1000).toInt()
                    _progressSeconds.value = elapsedSec
                    if (elapsedSec >= durationSeconds) break

                    val cycleSec = (System.currentTimeMillis() % 1000) / 1000.0
                    val baseAmp = if (cycleSec < 0.6) ToolMode.DRAIN_MOISTURE.amplitude.toDouble() else 0.05
                    val amp = baseAmp * duckMultiplier
                    val freq = 145.0

                    for (i in buffer.indices) {
                        val sample = sin(phase) * amp
                        buffer[i] = (sample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                        phase += 2.0 * PI * freq / sampleRate
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                    }
                    val written = track.write(buffer, 0, buffer.size)
                    if (written < 0) {
                        _errorMessage.value = "Audio stream interrupted during Drain Moisture playback."
                        break
                    }
                }
            } catch (e: Exception) {
                if (playbackGeneration.get() == gen) {
                    _errorMessage.value = "Drain Moisture playback error: ${e.message ?: "Audio unavailable"}"
                }
            } finally {
                stopIfGeneration(gen)
            }
        }
    }

    fun startRelaxation(
        sound: RelaxationSound,
        durationMinutes: Int = 10,
        autoFadeOut: Boolean = true
    ) {
        stop()
        _errorMessage.value = null
        if (!acquireTransientAudioFocus()) return
        lastAutoFadeEnabled = autoFadeOut
        _currentMode.value = ToolMode.RELAXATION
        _activeRelaxationSound.value = sound
        val safeMinutes = durationMinutes.coerceIn(1, 60)
        val totalSec = safeMinutes * 60
        val totalMillis = totalSec * 1000L
        _totalDurationSeconds.value = totalSec
        _progressSeconds.value = 0
        _isFadingOut.value = false
        duckMultiplier = 1.0f
        isPlaying.set(true)
        val gen = playbackGeneration.get()

        playbackJob = coroutineScope.launch(Dispatchers.Default) {
            val track = createTrackOrReportError("Unable to start Relaxation audio output.") ?: run {
                stopIfGeneration(gen)
                return@launch
            }
            if (!attachTrackIfActive(track, gen)) return@launch
            try {
                track.play()
                val sampleRate = 44100
                val buffer = ShortArray(1024)
                val random = Random()
                var filterState = 0.0
                var wavePhase = 0.0
                val startTime = System.currentTimeMillis()

                while (isActive && isPlaying.get() && playbackGeneration.get() == gen) {
                    val elapsedMillis = System.currentTimeMillis() - startTime
                    val elapsedSec = (elapsedMillis / 1000L).toInt()
                    _progressSeconds.value = elapsedSec
                    if (elapsedSec >= totalSec) break

                    val fadeGain = SleepFadeCalculator.computeFadeGain(
                        elapsedMillis = elapsedMillis,
                        totalMillis = totalMillis,
                        fadeEnabled = autoFadeOut
                    ) * duckMultiplier
                    _isFadingOut.value = SleepFadeCalculator.isFadingOut(
                        elapsedMillis = elapsedMillis,
                        totalMillis = totalMillis,
                        fadeEnabled = autoFadeOut
                    )

                    when (sound) {
                        RelaxationSound.RAIN -> {
                            for (i in buffer.indices) {
                                val white = (random.nextGaussian() * 0.18).coerceIn(-1.0, 1.0)
                                filterState = 0.94 * filterState + 0.06 * white
                                buffer[i] = (filterState * fadeGain * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                            }
                        }
                        RelaxationSound.OCEAN -> {
                            val swell = (sin(wavePhase) + 1.0) * 0.5 * 0.28
                            wavePhase += 2.0 * PI * 0.12 / sampleRate
                            if (wavePhase > 2.0 * PI) wavePhase -= 2.0 * PI

                            for (i in buffer.indices) {
                                val white = (random.nextGaussian() * swell).coerceIn(-1.0, 1.0)
                                filterState = 0.9 * filterState + 0.1 * white
                                buffer[i] = (filterState * fadeGain * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                            }
                        }
                        RelaxationSound.ZEN_BELL -> {
                            val t = (elapsedSec % 10) + ((System.currentTimeMillis() % 1000) / 1000.0)
                            val decay = Math.exp(-t * 0.45) * 0.35
                            for (i in buffer.indices) {
                                val sample = (sin(wavePhase * 432.0) + 0.5 * sin(wavePhase * 864.0)) * decay * fadeGain
                                wavePhase += 2.0 * PI / sampleRate
                                if (wavePhase > 2.0 * PI) wavePhase -= 2.0 * PI
                                buffer[i] = (sample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                            }
                        }
                        RelaxationSound.WHITE_NOISE -> {
                            for (i in buffer.indices) {
                                val sample = (random.nextGaussian() * 0.12).coerceIn(-0.9, 0.9) * fadeGain
                                buffer[i] = (sample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                            }
                        }
                    }
                    val written = track.write(buffer, 0, buffer.size)
                    if (written < 0) {
                        _errorMessage.value = "Soundscape audio interrupted by system route change."
                        break
                    }
                }
            } catch (e: Exception) {
                if (playbackGeneration.get() == gen) {
                    _errorMessage.value = "Soundscape playback error: ${e.message ?: "Audio unavailable"}"
                }
            } finally {
                stopIfGeneration(gen)
            }
        }
    }

    fun updateHearingToneAmplitude(amplitude: Float) {
        liveToneAmplitude = amplitude.coerceIn(0.01f, 0.4f)
    }

    fun playHearingTestTone(
        freqHz: Double,
        amplitude: Float = 0.15f,
        durationMs: Long = 600,
        loop: Boolean = false
    ) {
        stop()
        _errorMessage.value = null
        if (!acquireTransientAudioFocus()) return
        liveToneAmplitude = amplitude.coerceIn(0.01f, 0.4f)
        if (loop || durationMs <= 0L) {
            _currentMode.value = ToolMode.HEARING_CALIBRATION
        }
        duckMultiplier = 1.0f
        isPlaying.set(true)
        val gen = playbackGeneration.get()

        playbackJob = coroutineScope.launch(Dispatchers.Default) {
            val track = createTrackOrReportError("Unable to play test tone on audio device.") ?: run {
                stopIfGeneration(gen)
                return@launch
            }
            if (!attachTrackIfActive(track, gen)) return@launch
            try {
                track.play()
                val sampleRate = 44100
                val continuous = loop || durationMs <= 0L
                val totalSamples = if (continuous) Int.MAX_VALUE else (sampleRate * (durationMs / 1000.0)).toInt().coerceAtLeast(1)
                val buffer = ShortArray(1024)
                var phase = 0.0
                var sampleCount = 0

                val rampSamples = (sampleRate * 0.02).toInt().coerceAtLeast(1)

                while (isActive && isPlaying.get() && playbackGeneration.get() == gen && sampleCount < totalSamples) {
                    val chunkSize = if (continuous) buffer.size else minOf(buffer.size, totalSamples - sampleCount)
                    val safeAmp = liveToneAmplitude * duckMultiplier
                    for (i in 0 until chunkSize) {
                        val currentSample = sampleCount + i
                        val env = when {
                            currentSample < rampSamples -> currentSample.toFloat() / rampSamples
                            !continuous && currentSample > totalSamples - rampSamples -> (totalSamples - currentSample).toFloat() / rampSamples
                            else -> 1.0f
                        }
                        val sample = sin(phase) * safeAmp * env
                        buffer[i] = (sample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                        phase += 2.0 * PI * freqHz / sampleRate
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                    }
                    val written = track.write(buffer, 0, chunkSize)
                    if (written < 0) {
                        _errorMessage.value = "Audio stream failed while playing tone."
                        break
                    }
                    if (!continuous) {
                        sampleCount += chunkSize
                    } else if (sampleCount < rampSamples) {
                        sampleCount += chunkSize
                    }
                }
            } catch (e: Exception) {
                if (playbackGeneration.get() == gen) {
                    _errorMessage.value = "Tone playback error: ${e.message ?: "Audio unavailable"}"
                }
            } finally {
                stopIfGeneration(gen)
            }
        }
    }

    fun playChannelCheckTone(mode: ChannelCheckMode, balanceTrim: Float = 0f, durationMs: Long = 1400L) {
        stop()
        _errorMessage.value = null
        if (!acquireTransientAudioFocus()) return
        _currentMode.value = ToolMode.CHANNEL_CHECK
        duckMultiplier = 1.0f
        isPlaying.set(true)
        val gen = playbackGeneration.get()

        playbackJob = coroutineScope.launch(Dispatchers.Default) {
            val track = createStereoTrackOrReportError("Unable to open stereo audio channel.") ?: run {
                stopIfGeneration(gen)
                return@launch
            }
            if (!attachTrackIfActive(track, gen)) return@launch
            try {
                track.play()
                val sampleRate = 44100
                val totalSamples = (sampleRate * (durationMs / 1000.0)).toInt()
                val buffer = ShortArray(1024)
                var phase = 0.0
                var sampleCount = 0
                val rampSamples = (sampleRate * 0.03).toInt().coerceAtLeast(1)
                val trim = balanceTrim.coerceIn(-1f, 1f)
                val baseLeftGain = (1f - trim.coerceAtLeast(0f))
                val baseRightGain = (1f + trim.coerceAtMost(0f))

                val freq = when (mode) {
                    ChannelCheckMode.LEFT_ONLY -> 440.0
                    ChannelCheckMode.RIGHT_ONLY -> 523.25
                    ChannelCheckMode.STEREO_CENTER -> 440.0
                    ChannelCheckMode.PHASE_CHECK -> 330.0
                }

                while (isActive && isPlaying.get() && playbackGeneration.get() == gen && sampleCount < totalSamples) {
                    val chunkPairs = minOf(buffer.size / 2, totalSamples - sampleCount)
                    val amp = ToolMode.CHANNEL_CHECK.amplitude * duckMultiplier
                    for (i in 0 until chunkPairs) {
                        val idx = sampleCount + i
                        val env = when {
                            idx < rampSamples -> idx.toFloat() / rampSamples
                            idx > totalSamples - rampSamples -> (totalSamples - idx).toFloat() / rampSamples
                            else -> 1.0f
                        }
                        val tone = sin(phase) * amp * env
                        val (lSample, rSample) = when (mode) {
                            ChannelCheckMode.LEFT_ONLY -> (tone * baseLeftGain) to 0.0
                            ChannelCheckMode.RIGHT_ONLY -> 0.0 to (tone * baseRightGain)
                            ChannelCheckMode.STEREO_CENTER -> (tone * baseLeftGain) to (tone * baseRightGain)
                            ChannelCheckMode.PHASE_CHECK -> (tone * baseLeftGain) to (-tone * baseRightGain)
                        }
                        buffer[i * 2] = (lSample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                        buffer[i * 2 + 1] = (rSample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                        phase += 2.0 * PI * freq / sampleRate
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                    }
                    val written = track.write(buffer, 0, chunkPairs * 2)
                    if (written < 0) {
                        _errorMessage.value = "Stereo channel check stream interrupted."
                        break
                    }
                    sampleCount += chunkPairs
                }
            } catch (e: Exception) {
                if (playbackGeneration.get() == gen) {
                    _errorMessage.value = "Channel check error: ${e.message ?: "Audio unavailable"}"
                }
            } finally {
                stopIfGeneration(gen)
            }
        }
    }

    fun startFrequencySweep(
        channel: SweepChannel,
        balanceTrim: Float = 0f,
        durationSeconds: Int = ToolMode.FREQUENCY_SWEEP.durationSeconds
    ) {
        stop()
        _errorMessage.value = null
        if (!acquireTransientAudioFocus()) return
        _currentMode.value = ToolMode.FREQUENCY_SWEEP
        _sweepChannel.value = channel
        _totalDurationSeconds.value = durationSeconds
        _progressSeconds.value = 0
        _sweepProgress.value = 0f
        _sweepHz.value = FrequencySweepCalculator.MIN_HZ
        duckMultiplier = 1.0f
        isPlaying.set(true)
        val gen = playbackGeneration.get()

        playbackJob = coroutineScope.launch(Dispatchers.Default) {
            val track = createStereoTrackOrReportError("Unable to start 20Hz–16kHz frequency sweep.") ?: run {
                stopIfGeneration(gen)
                return@launch
            }
            if (!attachTrackIfActive(track, gen)) return@launch
            try {
                track.play()
                val sampleRate = 44100
                val buffer = ShortArray(1024)
                var phase = 0.0
                val startTime = System.currentTimeMillis()
                val totalMillis = (durationSeconds.coerceAtLeast(3)) * 1000L
                val trim = balanceTrim.coerceIn(-1f, 1f)
                val baseLeft = 1f - trim.coerceAtLeast(0f)
                val baseRight = 1f + trim.coerceAtMost(0f)

                while (isActive && isPlaying.get() && playbackGeneration.get() == gen) {
                    val elapsedMillis = System.currentTimeMillis() - startTime
                    if (elapsedMillis >= totalMillis) break
                    val progress = (elapsedMillis.toFloat() / totalMillis).coerceIn(0f, 1f)
                    val hz = FrequencySweepCalculator.frequencyAtProgress(progress)
                    _sweepProgress.value = progress
                    _sweepHz.value = hz
                    _progressSeconds.value = (elapsedMillis / 1000L).toInt()

                    val fadeIn = (elapsedMillis / 150f).coerceIn(0f, 1f)
                    val fadeOut = ((totalMillis - elapsedMillis) / 250f).coerceIn(0f, 1f)
                    val amp = ToolMode.FREQUENCY_SWEEP.amplitude * minOf(fadeIn, fadeOut) * duckMultiplier

                    val leftMul = when (channel) {
                        SweepChannel.LEFT -> baseLeft
                        SweepChannel.BOTH -> baseLeft
                        SweepChannel.RIGHT -> 0f
                    }
                    val rightMul = when (channel) {
                        SweepChannel.RIGHT -> baseRight
                        SweepChannel.BOTH -> baseRight
                        SweepChannel.LEFT -> 0f
                    }

                    for (i in 0 until buffer.size step 2) {
                        val s = sin(phase) * amp
                        buffer[i] = (s * leftMul * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                        buffer[i + 1] = (s * rightMul * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                        phase += 2.0 * PI * hz.toDouble() / sampleRate
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                    }
                    val written = track.write(buffer, 0, buffer.size)
                    if (written < 0) {
                        _errorMessage.value = "Audio output interrupted during frequency sweep."
                        break
                    }
                }
            } catch (e: Exception) {
                if (playbackGeneration.get() == gen) {
                    _errorMessage.value = "Frequency sweep error: ${e.message ?: "Audio unavailable"}"
                }
            } finally {
                stopIfGeneration(gen)
            }
        }
    }

    fun playLatencyPulseOnce() {
        playHearingTestTone(freqHz = 880.0, amplitude = 0.25f, durationMs = 75L)
    }

    fun stop() {
        stopInternal(incrementGeneration = true)
    }

    private fun stopIfGeneration(expectedGen: Long) {
        if (playbackGeneration.get() == expectedGen) {
            stopInternal(incrementGeneration = false)
        }
    }

    private fun attachTrackIfActive(track: AudioTrack, expectedGen: Long): Boolean {
        synchronized(trackLock) {
            if (!isPlaying.get() || playbackGeneration.get() != expectedGen) {
                try { track.release() } catch (_: Exception) {}
                return false
            }
            audioTrack = track
            return true
        }
    }

    private fun stopInternal(incrementGeneration: Boolean) {
        if (incrementGeneration) {
            playbackGeneration.incrementAndGet()
        }
        isPlaying.set(false)
        duckMultiplier = 1.0f
        if (incrementGeneration) {
            playbackJob?.cancel()
            playbackJob = null
        } else {
            playbackJob = null
        }
        synchronized(trackLock) {
            try {
                audioTrack?.pause()
                audioTrack?.flush()
                audioTrack?.stop()
                audioTrack?.release()
            } catch (_: Exception) {}
            audioTrack = null
        }
        releaseAudioFocus()
        _currentMode.value = ToolMode.IDLE
        _progressSeconds.value = 0
        _isFadingOut.value = false
        _sweepProgress.value = 0f
        _sweepHz.value = 0
    }

    fun startLocatorChirp(side: String = "BOTH", durationSeconds: Int = 15) {
        stop()
        _errorMessage.value = null
        if (!acquireTransientAudioFocus()) return
        _currentMode.value = ToolMode.FIND_MY_EARBUDS
        _totalDurationSeconds.value = durationSeconds
        _progressSeconds.value = 0
        duckMultiplier = 1.0f
        isPlaying.set(true)
        val gen = playbackGeneration.get()

        playbackJob = coroutineScope.launch(Dispatchers.Default) {
            val track = createStereoTrackOrReportError("Unable to start Find My Earbuds alarm.") ?: run {
                stopIfGeneration(gen)
                return@launch
            }
            if (!attachTrackIfActive(track, gen)) return@launch
            try {
                track.play()
                val sampleRate = 44100
                val buffer = ShortArray(1024)
                var phase = 0.0
                val startTime = System.currentTimeMillis()

                val playLeft = side == "LEFT" || side == "BOTH"
                val playRight = side == "RIGHT" || side == "BOTH"

                while (isActive && isPlaying.get() && playbackGeneration.get() == gen) {
                    val elapsedSec = ((System.currentTimeMillis() - startTime) / 1000).toInt()
                    _progressSeconds.value = elapsedSec
                    if (elapsedSec >= durationSeconds) break

                    val ramp = (elapsedSec.toFloat() / 3f).coerceIn(0.2f, 1.0f)
                    val targetAmp = ToolMode.FIND_MY_EARBUDS.amplitude * ramp * duckMultiplier

                    val cycleTime = (System.currentTimeMillis() % 500) / 500.0
                    val freq = 2400.0 + cycleTime * 2000.0
                    val chirpActive = cycleTime < 0.75

                    for (i in 0 until buffer.size step 2) {
                        val rawSample = if (chirpActive) sin(phase) * targetAmp else 0.0
                        val sampleShort = (rawSample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                        buffer[i] = if (playLeft) sampleShort else 0
                        buffer[i + 1] = if (playRight) sampleShort else 0

                        phase += 2.0 * PI * freq / sampleRate
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                    }
                    val written = track.write(buffer, 0, buffer.size)
                    if (written < 0) {
                        _errorMessage.value = "Locator chime interrupted by system audio change."
                        break
                    }
                }
            } catch (e: Exception) {
                if (playbackGeneration.get() == gen) {
                    _errorMessage.value = "Locator alarm error: ${e.message ?: "Audio unavailable"}"
                }
            } finally {
                stopIfGeneration(gen)
            }
        }
    }

    fun startFitTestSweep(onProgress: (Float) -> Unit, onFinished: (leftGood: Boolean, rightGood: Boolean) -> Unit) {
        stop()
        _errorMessage.value = null
        if (!acquireTransientAudioFocus()) return
        _currentMode.value = ToolMode.FIT_TEST
        val durationSeconds = 5
        _totalDurationSeconds.value = durationSeconds
        _progressSeconds.value = 0
        duckMultiplier = 1.0f
        isPlaying.set(true)
        val gen = playbackGeneration.get()

        playbackJob = coroutineScope.launch(Dispatchers.Default) {
            val track = createStereoTrackOrReportError("Unable to start Fit Test sweep.") ?: run {
                stopIfGeneration(gen)
                return@launch
            }
            if (!attachTrackIfActive(track, gen)) return@launch
            var completedNormally = false
            try {
                track.play()
                val sampleRate = 44100
                val buffer = ShortArray(1024)
                var phase = 0.0
                val startTime = System.currentTimeMillis()
                val totalMillis = durationSeconds * 1000L

                while (isActive && isPlaying.get() && playbackGeneration.get() == gen) {
                    val elapsedMillis = System.currentTimeMillis() - startTime
                    val progress = (elapsedMillis.toFloat() / totalMillis).coerceIn(0f, 1f)
                    onProgress(progress)
                    if (elapsedMillis >= totalMillis) {
                        completedNormally = true
                        break
                    }

                    val freq = 50.0 * 160.0.pow(progress.toDouble())
                    val amp = ToolMode.FIT_TEST.amplitude * duckMultiplier
                    for (i in 0 until buffer.size step 2) {
                        val sample = sin(phase) * amp
                        val sShort = (sample * 32767.0).toInt().coerceIn(-32767, 32767).toShort()
                        buffer[i] = sShort
                        buffer[i + 1] = sShort
                        phase += 2.0 * PI * freq / sampleRate
                        if (phase > 2.0 * PI) phase -= 2.0 * PI
                    }
                    val written = track.write(buffer, 0, buffer.size)
                    if (written < 0) {
                        _errorMessage.value = "Fit test audio stream failed."
                        break
                    }
                }
            } catch (e: Exception) {
                if (playbackGeneration.get() == gen) {
                    _errorMessage.value = "Fit test error: ${e.message ?: "Audio unavailable"}"
                }
            } finally {
                stopIfGeneration(gen)
                if (completedNormally && playbackGeneration.get() == gen) {
                    onFinished(true, true)
                }
            }
        }
    }

    private fun createStereoTrackOrReportError(errorLabel: String): AudioTrack? {
        return try {
            val sampleRate = 44100
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                _errorMessage.value = "$errorLabel (Audio buffer unavailable)"
                return null
            }
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val audioFormat = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .build()

            val track = AudioTrack(
                audioAttributes,
                audioFormat,
                minBuf * 2,
                AudioTrack.MODE_STREAM,
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                track.release()
                _errorMessage.value = "$errorLabel (Track initialization failed)"
                null
            } else {
                track
            }
        } catch (e: Exception) {
            _errorMessage.value = "$errorLabel (${e.message ?: "Hardware error"})"
            null
        }
    }

    private fun createTrackOrReportError(errorLabel: String): AudioTrack? {
        return try {
            val sampleRate = 44100
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                _errorMessage.value = "$errorLabel (Audio buffer unavailable)"
                return null
            }
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val audioFormat = AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .build()

            val track = AudioTrack(
                audioAttributes,
                audioFormat,
                minBuf * 2,
                AudioTrack.MODE_STREAM,
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )
            if (track.state != AudioTrack.STATE_INITIALIZED) {
                track.release()
                _errorMessage.value = "$errorLabel (Track initialization failed)"
                null
            } else {
                track
            }
        } catch (e: Exception) {
            _errorMessage.value = "$errorLabel (${e.message ?: "Hardware error"})"
            null
        }
    }
}
