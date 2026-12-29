package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioClipPlayer
import com.example.data.db.HabitTag
import com.example.data.db.SleepSessionWithDetails
import com.example.data.network.GeminiRepository
import com.example.data.prefs.AppSettings
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repository.SleepRepository
import com.example.domain.SleepEngine
import com.example.service.LiveSleepState
import com.example.service.SleepAudioMonitorService
import com.example.service.SleepDndManager
import com.example.service.SleepSessionBus
import com.example.service.SmartAlarmScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SleepDraftState(
    val selectedTags: Set<HabitTag> = emptySet(),
    val preSleepNote: String = "",
    val isAnalyzingSession: Boolean = false,
    val aiError: String? = null,
    val snackbarMessage: String? = null,
    val lastSavedSessionId: Long? = null,
)

class SleepViewModel(
    private val appContext: Context,
    private val sleepRepository: SleepRepository,
    private val prefsRepository: UserPreferencesRepository,
    private val geminiRepository: GeminiRepository,
    private val dndManager: SleepDndManager,
    private val clipPlayer: AudioClipPlayer,
) : ViewModel() {

    val sessions: StateFlow<List<SleepSessionWithDetails>> = sleepRepository.allSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = prefsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val liveState: StateFlow<LiveSleepState> = SleepSessionBus.state
    val playingClipEventId: StateFlow<Long?> = clipPlayer.playingEventId

    private val _draft = MutableStateFlow(SleepDraftState())
    val draft: StateFlow<SleepDraftState> = _draft.asStateFlow()

    fun toggleDraftTag(tag: HabitTag) {
        _draft.update { state ->
            val next = if (tag in state.selectedTags) {
                state.selectedTags - tag
            } else {
                state.selectedTags + tag
            }
            state.copy(selectedTags = next)
        }
    }

    fun updatePreSleepNote(note: String) {
        _draft.update { it.copy(preSleepNote = note) }
    }

    fun clearSnackbar() {
        _draft.update { it.copy(snackbarMessage = null) }
    }

    fun clearLastSavedSessionId() {
        _draft.update { it.copy(lastSavedSessionId = null) }
    }

    fun startSleepTracking() {
        if (liveState.value.isTracking) return
        viewModelScope.launch {
            val currentSettings = settings.value
            val dndActivated = if (currentSettings.sleepDndEnabled && dndManager.hasPolicyAccess()) {
                dndManager.enableSleepDnd()
            } else {
                false
            }
            if (currentSettings.smartAlarmEnabled) {
                SmartAlarmScheduler.scheduleSmartAlarm(
                    appContext,
                    currentSettings.alarmHour,
                    currentSettings.alarmMinute,
                    currentSettings.alarmWindowMinutes,
                )
            }
            val now = System.currentTimeMillis()
            SleepAudioMonitorService.start(appContext, now, dndActivated)
            val msg = when {
                dndActivated -> "Sleep tracking started · Priority DND active"
                currentSettings.sleepDndEnabled && !dndManager.hasPolicyAccess() ->
                    "Tracking started · Grant DND access in Settings to silence calls"
                else -> "Sleep tracking started"
            }
            _draft.update { it.copy(snackbarMessage = msg) }
        }
    }

    fun stopSleepTrackingAndSave() {
        viewModelScope.launch {
            SleepAudioMonitorService.stop(appContext)
            SmartAlarmScheduler.cancelSmartAlarm(appContext)
            val snapshot = SleepSessionBus.reset()
            dndManager.restorePreviousDnd()
            val bedtime = if (snapshot.bedtimeMillis > 0L) snapshot.bedtimeMillis else {
                System.currentTimeMillis() - 60_000L
            }
            val wakeTime = maxOf(System.currentTimeMillis(), bedtime + 60_000L)
            val savedId = sleepRepository.saveCompletedSession(
                bedtimeMillis = bedtime,
                wakeTimeMillis = wakeTime,
                habitTags = _draft.value.selectedTags.toList(),
                notes = _draft.value.preSleepNote,
                audioEvents = snapshot.events.sortedBy { it.timestampMillis },
            )
            _draft.update {
                it.copy(
                    selectedTags = emptySet(),
                    preSleepNote = "",
                    lastSavedSessionId = savedId,
                    snackbarMessage = "Good morning! Sleep session saved.",
                )
            }
        }
    }

    fun dismissAlarmBanner() {
        SleepSessionBus.setAlarmRinging(false)
    }

    fun observeSession(sessionId: Long) = sleepRepository.observeSession(sessionId)

    fun saveSessionNotes(sessionId: Long, notes: String) {
        viewModelScope.launch {
            sleepRepository.updateSessionNotes(sessionId, notes)
            _draft.update { it.copy(snackbarMessage = "Dream journal saved") }
        }
    }

    fun toggleSessionTag(session: SleepSessionWithDetails, tag: HabitTag) {
        viewModelScope.launch {
            val existing = HabitTag.parseList(session.session.habitTagsRaw).toMutableList()
            if (existing.contains(tag)) existing.remove(tag) else existing.add(tag)
            sleepRepository.updateSessionTags(session.session.id, existing)
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            sleepRepository.deleteSession(sessionId)
            _draft.update { it.copy(snackbarMessage = "Session deleted") }
        }
    }

    fun toggleClipPlayback(eventId: Long, clipPath: String?) {
        clipPlayer.toggleClip(eventId, clipPath)
    }

    fun analyzeSessionWithGemini(details: SleepSessionWithDetails) {
        viewModelScope.launch {
            val apiKey = prefsRepository.getDecryptedApiKey()
            val modelId = settings.value.selectedModelId
            if (apiKey.isBlank()) {
                _draft.update { it.copy(aiError = "Add your Gemini API key in Settings first.") }
                return@launch
            }
            if (modelId.isBlank()) {
                _draft.update { it.copy(aiError = "Fetch and select a Gemini model in Settings first.") }
                return@launch
            }
            _draft.update { it.copy(isAnalyzingSession = true, aiError = null) }
            val prompt = SleepEngine.buildSessionAnalysisPrompt(details)
            val result = geminiRepository.generateInsight(apiKey, modelId, prompt)
            result.onSuccess { text ->
                val label = settings.value.selectedModelDisplayName.ifBlank { modelId }
                sleepRepository.saveGeminiInsight(details.session.id, text, label)
                _draft.update {
                    it.copy(
                        isAnalyzingSession = false,
                        aiError = null,
                        snackbarMessage = "Gemini insights updated",
                    )
                }
            }.onFailure { err ->
                _draft.update {
                    it.copy(
                        isAnalyzingSession = false,
                        aiError = err.message ?: "Unable to reach Gemini API. Check your key and model.",
                    )
                }
            }
        }
    }

    fun clearAiError() {
        _draft.update { it.copy(aiError = null) }
    }

    override fun onCleared() {
        clipPlayer.stop()
        super.onCleared()
    }

    class Factory(
        private val context: Context,
        private val sleepRepository: SleepRepository,
        private val prefsRepository: UserPreferencesRepository,
        private val geminiRepository: GeminiRepository,
        private val dndManager: SleepDndManager,
        private val clipPlayer: AudioClipPlayer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SleepViewModel(
                context.applicationContext,
                sleepRepository,
                prefsRepository,
                geminiRepository,
                dndManager,
                clipPlayer,
            ) as T
        }
    }
}
