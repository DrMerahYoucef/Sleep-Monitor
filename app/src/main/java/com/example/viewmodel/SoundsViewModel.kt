package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AmbientPlaybackState
import com.example.audio.AmbientSoundEngine
import com.example.audio.AmbientSoundType
import com.example.data.prefs.AppSettings
import com.example.data.prefs.UserPreferencesRepository
import com.example.service.SmartAlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SoundsViewModel(
    private val appContext: Context,
    private val engine: AmbientSoundEngine,
    private val prefsRepository: UserPreferencesRepository,
) : ViewModel() {

    val playbackState: StateFlow<AmbientPlaybackState> = engine.state
    val settings: StateFlow<AppSettings> = prefsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    private val _selectedTimerMinutes = MutableStateFlow(30)
    val selectedTimerMinutes: StateFlow<Int> = _selectedTimerMinutes.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            settings.collect { prefs ->
                engine.setVolume(prefs.ambientVolume)
            }
        }
    }

    fun toggleSound(sound: AmbientSoundType) {
        engine.toggleSound(sound, _selectedTimerMinutes.value)
        viewModelScope.launch {
            prefsRepository.setLastSoundId(sound.id)
        }
    }

    fun setVolume(volume: Float) {
        engine.setVolume(volume)
        viewModelScope.launch {
            prefsRepository.setAmbientVolume(volume)
        }
    }

    fun selectTimer(minutes: Int) {
        _selectedTimerMinutes.value = minutes
        engine.setTimerMinutes(minutes)
    }

    fun stopAmbientAudio() {
        engine.stop()
    }

    fun updateSmartAlarm(enabled: Boolean, hour: Int, minute: Int, windowMinutes: Int) {
        viewModelScope.launch {
            prefsRepository.updateSmartAlarm(enabled, hour, minute, windowMinutes)
            if (enabled) {
                SmartAlarmScheduler.scheduleSmartAlarm(appContext, hour, minute, windowMinutes)
                _statusMessage.value = String.format(
                    "Smart Alarm set for %02d:%02d (%d-min window)",
                    hour,
                    minute,
                    windowMinutes,
                )
            } else {
                SmartAlarmScheduler.cancelSmartAlarm(appContext)
                _statusMessage.value = "Smart Alarm turned off"
            }
        }
    }

    fun canScheduleExactAlarm(): Boolean = SmartAlarmScheduler.canScheduleExact(appContext)

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    class Factory(
        private val context: Context,
        private val engine: AmbientSoundEngine,
        private val prefsRepository: UserPreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SoundsViewModel(context.applicationContext, engine, prefsRepository) as T
        }
    }
}
