package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class AmbientSoundType(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    RAIN("rain", "Gentle Rain", "Warm filtered rainfall & soft droplets"),
    OCEAN("ocean", "Ocean Waves", "Slow rolling tide on midnight sand"),
    WHITE_NOISE("white_noise", "Velvet Noise", "Smooth low-pass noise to mask spikes"),
    SOFT_WIND("soft_wind", "Soft Wind", "Sweeping alpine breeze through pines"),
    ;

    companion object {
        fun fromId(id: String): AmbientSoundType =
            entries.firstOrNull { it.id == id } ?: RAIN
    }
}

data class AmbientPlaybackState(
    val activeSound: AmbientSoundType? = null,
    val isPlaying: Boolean = false,
    val volume: Float = 0.55f,
    val timerTotalMinutes: Int = 30,
    val timerRemainingSeconds: Int = 0,
)

/**
 * Offline procedural synthesizer generating seamless, loop-free ambient sleep
 * soundscapes via AudioTrack with dynamic volume and countdown fade-out.
 */
class AmbientSoundEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var synthJob: Job? = null
    private var timerJob: Job? = null

    @Volatile
    private var targetGain: Float = 0.55f

    @Volatile
    private var fadeMultiplier: Float = 1.0f

    private val _state = MutableStateFlow(AmbientPlaybackState())
    val state: StateFlow<AmbientPlaybackState> = _state.asStateFlow()

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        targetGain = clamped
        _state.update { it.copy(volume = clamped) }
    }

    fun toggleSound(sound: AmbientSoundType, timerMinutes: Int) {
        val current = _state.value
        if (current.isPlaying && current.activeSound == sound) {
            stop()
        } else {
            play(sound, timerMinutes)
        }
    }

    fun setTimerMinutes(minutes: Int) {
        val safe = minutes.coerceAtLeast(0)
        _state.update {
            it.copy(
                timerTotalMinutes = safe,
                timerRemainingSeconds = if (it.isPlaying && safe > 0) safe * 60 else 0,
            )
        }
        if (_state.value.isPlaying) {
            restartCountdown(safe)
        }
    }

    fun play(sound: AmbientSoundType, timerMinutes: Int = _state.value.timerTotalMinutes) {
        stopAudioTrackOnly()
        fadeMultiplier = 1.0f
        _state.update {
            it.copy(
                activeSound = sound,
                isPlaying = true,
                timerTotalMinutes = timerMinutes,
                timerRemainingSeconds = if (timerMinutes > 0) timerMinutes * 60 else 0,
            )
        }

        synthJob = scope.launch {
            val sampleRate = SAMPLE_RATE
            val chunkSize = 2048
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuf <= 0) return@launch

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(maxOf(minBuf * 2, chunkSize * 4))
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@launch

            val pcm = ShortArray(chunkSize)
            val rng = Random(System.nanoTime())
            var b0 = 0.0; var b1 = 0.0; var b2 = 0.0; var b3 = 0.0; var b4 = 0.0; var b5 = 0.0; var b6 = 0.0
            var brown = 0.0
            var lp = 0.0
            var lp2 = 0.0
            var phase = 0.0
            var smoothedGain = targetGain * fadeMultiplier

            try {
                track.play()
                while (isActive) {
                    val desiredGain = (targetGain * fadeMultiplier).coerceIn(0f, 1f)
                    for (i in 0 until chunkSize) {
                        smoothedGain += (desiredGain - smoothedGain) * 0.002f
                        val white = rng.nextDouble(-1.0, 1.0)
                        val sample = when (sound) {
                            AmbientSoundType.RAIN -> {
                                // Pink noise rain bed + gentle low-pass warmth
                                b0 = 0.99886 * b0 + white * 0.0555179
                                b1 = 0.99332 * b1 + white * 0.0750759
                                b2 = 0.96900 * b2 + white * 0.1538520
                                b3 = 0.86650 * b3 + white * 0.3104856
                                b4 = 0.55000 * b4 + white * 0.5329522
                                b5 = -0.7616 * b5 - white * 0.0168980
                                val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.10
                                b6 = white * 0.115926
                                val droplet = if (rng.nextInt(1800) == 0) white * 0.35 else 0.0
                                lp += 0.28 * ((pink + droplet) - lp)
                                lp
                            }
                            AmbientSoundType.OCEAN -> {
                                brown = (brown + 0.025 * white) / 1.025
                                val lfo = 0.5 + 0.5 * sin(phase)
                                phase += (2.0 * PI * 0.105) / sampleRate
                                val waveEnv = 0.22 + 0.78 * (lfo * lfo)
                                val crestFoam = white * 0.045 * (lfo * lfo * lfo)
                                lp += 0.14 * ((brown * 3.1 * waveEnv + crestFoam) - lp)
                                lp
                            }
                            AmbientSoundType.WHITE_NOISE -> {
                                // Velvet low-pass white noise (never harsh)
                                lp += 0.19 * (white * 0.42 - lp)
                                lp
                            }
                            AmbientSoundType.SOFT_WIND -> {
                                brown = (brown + 0.018 * white) / 1.018
                                val swell = 0.5 + 0.5 * sin(phase)
                                phase += (2.0 * PI * 0.075) / sampleRate
                                val alpha = 0.04 + 0.11 * swell
                                lp += alpha * (brown * 2.8 + white * 0.08 - lp)
                                lp2 += alpha * (lp - lp2)
                                lp2 * (0.55 + 0.45 * swell)
                            }
                        }
                        val out = (sample * smoothedGain * 26000.0).coerceIn(-32767.0, 32767.0)
                        pcm[i] = out.toInt().toShort()
                    }
                    track.write(pcm, 0, pcm.size)
                }
            } catch (_: Exception) {
                // Stop quietly if audio device closes
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }

        restartCountdown(timerMinutes)
    }

    private fun restartCountdown(timerMinutes: Int) {
        timerJob?.cancel()
        if (timerMinutes <= 0) {
            fadeMultiplier = 1.0f
            _state.update { it.copy(timerRemainingSeconds = 0) }
            return
        }
        timerJob = scope.launch {
            var remaining = timerMinutes * 60
            while (isActive && remaining > 0) {
                _state.update { it.copy(timerRemainingSeconds = remaining) }
                // Gentle 30-second fade-out before stopping
                fadeMultiplier = if (remaining <= 30) remaining / 30f else 1.0f
                delay(1000L)
                remaining--
            }
            if (isActive) {
                stop()
            }
        }
    }

    private fun stopAudioTrackOnly() {
        synthJob?.cancel()
        synthJob = null
        timerJob?.cancel()
        timerJob = null
    }

    fun stop() {
        stopAudioTrackOnly()
        fadeMultiplier = 1.0f
        _state.update {
            it.copy(
                isPlaying = false,
                timerRemainingSeconds = 0,
            )
        }
    }

    companion object {
        private const val SAMPLE_RATE = 22050
    }
}
