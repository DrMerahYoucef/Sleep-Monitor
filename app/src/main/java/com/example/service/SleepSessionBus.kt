package com.example.service

import com.example.data.db.AudioEventEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class LiveSleepState(
    val isTracking: Boolean = false,
    val bedtimeMillis: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val currentDecibels: Int = 28,
    val peakDecibels: Int = 28,
    val micActive: Boolean = false,
    val dndActivatedForSession: Boolean = false,
    val alarmRinging: Boolean = false,
    val waveformSamples: List<Float> = List(28) { 0.08f },
    val events: List<AudioEventEntity> = emptyList(),
)

object SleepSessionBus {
    private val _state = MutableStateFlow(LiveSleepState())
    val state: StateFlow<LiveSleepState> = _state.asStateFlow()

    fun start(bedtimeMillis: Long, dndActivated: Boolean) {
        _state.value = LiveSleepState(
            isTracking = true,
            bedtimeMillis = bedtimeMillis,
            elapsedSeconds = 0L,
            currentDecibels = 30,
            peakDecibels = 30,
            micActive = false,
            dndActivatedForSession = dndActivated,
            alarmRinging = false,
            waveformSamples = List(28) { 0.08f },
            events = emptyList(),
        )
    }

    fun updateTick(elapsedSeconds: Long) {
        _state.update { it.copy(elapsedSeconds = elapsedSeconds) }
    }

    fun updateAudioLevel(decibels: Int, normalizedAmplitude: Float, micActive: Boolean) {
        _state.update { current ->
            val nextWave = (current.waveformSamples.drop(1) + normalizedAmplitude.coerceIn(0.05f, 1f))
            current.copy(
                currentDecibels = decibels,
                peakDecibels = maxOf(current.peakDecibels, decibels),
                micActive = micActive,
                waveformSamples = nextWave,
            )
        }
    }

    fun addAudioEvent(event: AudioEventEntity) {
        _state.update { current ->
            current.copy(events = listOf(event) + current.events)
        }
    }

    fun setAlarmRinging(ringing: Boolean) {
        _state.update { it.copy(alarmRinging = ringing) }
    }

    fun reset(): LiveSleepState {
        val snapshot = _state.value
        _state.value = LiveSleepState()
        return snapshot
    }
}
