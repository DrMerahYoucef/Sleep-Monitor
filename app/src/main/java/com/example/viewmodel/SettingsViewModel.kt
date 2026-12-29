package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioClipPlayer
import com.example.data.db.WhitelistedContactEntity
import com.example.data.network.GeminiModelOption
import com.example.data.network.GeminiRepository
import com.example.data.prefs.AppSettings
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repository.SleepRepository
import com.example.service.SleepAudioMonitorService
import com.example.service.SleepDndManager
import com.example.service.SleepSessionBus
import com.example.service.SmartAlarmScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class SettingsUiState(
    val apiKeyDraft: String = "",
    val isFetchingModels: Boolean = false,
    val isDeletingAllData: Boolean = false,
    val availableModels: List<GeminiModelOption> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val hasPolicyAccess: Boolean = false,
    val hasCallScreeningRole: Boolean = false,
)

class SettingsViewModel(
    private val appContext: Context,
    private val prefsRepository: UserPreferencesRepository,
    private val geminiRepository: GeminiRepository,
    private val sleepRepository: SleepRepository,
    private val dndManager: SleepDndManager,
    private val clipPlayer: AudioClipPlayer,
) : ViewModel() {

    val settings: StateFlow<AppSettings> = prefsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val whitelistedContacts: StateFlow<List<WhitelistedContactEntity>> =
        sleepRepository.whitelistedContacts
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        refreshPermissionStates()
    }

    fun refreshPermissionStates() {
        _uiState.update {
            it.copy(
                hasPolicyAccess = dndManager.hasPolicyAccess(),
                hasCallScreeningRole = dndManager.hasCallScreeningRole(),
            )
        }
    }

    fun updateApiKeyDraft(value: String) {
        _uiState.update { it.copy(apiKeyDraft = value, errorMessage = null) }
    }

    fun saveApiKey() {
        val raw = _uiState.value.apiKeyDraft.trim()
        if (raw.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter a valid Gemini API key first.") }
            return
        }
        viewModelScope.launch {
            runCatching {
                prefsRepository.saveApiKey(raw)
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        apiKeyDraft = "",
                        statusMessage = "API key encrypted & saved locally",
                        errorMessage = null,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = "Could not encrypt key: ${err.message}")
                }
            }
        }
    }

    fun clearApiKey() {
        viewModelScope.launch {
            prefsRepository.clearApiKey()
            _uiState.update {
                it.copy(
                    apiKeyDraft = "",
                    availableModels = emptyList(),
                    statusMessage = "API key cleared",
                    errorMessage = null,
                )
            }
        }
    }

    fun fetchAvailableModels() {
        viewModelScope.launch {
            val draft = _uiState.value.apiKeyDraft.trim()
            val keyToUse = if (draft.isNotEmpty()) {
                prefsRepository.saveApiKey(draft)
                draft
            } else {
                prefsRepository.getDecryptedApiKey()
            }
            if (keyToUse.isBlank()) {
                _uiState.update {
                    it.copy(errorMessage = "Enter your Google Gemini API key first.")
                }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isFetchingModels = true,
                    errorMessage = null,
                    statusMessage = null,
                    apiKeyDraft = "",
                )
            }
            val result = geminiRepository.fetchAvailableModels(keyToUse)
            result.onSuccess { models ->
                if (models.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isFetchingModels = false,
                            errorMessage = "No models supporting generateContent were returned for this key.",
                        )
                    }
                    return@onSuccess
                }
                val currentModel = settings.value.selectedModelId
                if (currentModel.isBlank() || models.none { it.name == currentModel }) {
                    val preferred = models.first()
                    prefsRepository.saveSelectedModel(preferred.name, preferred.displayName)
                }
                _uiState.update {
                    it.copy(
                        isFetchingModels = false,
                        availableModels = models,
                        statusMessage = "Fetched ${models.size} available models",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isFetchingModels = false,
                        errorMessage = err.message ?: "Failed to fetch Gemini models.",
                    )
                }
            }
        }
    }

    fun selectModel(option: GeminiModelOption) {
        viewModelScope.launch {
            prefsRepository.saveSelectedModel(option.name, option.displayName)
            _uiState.update {
                it.copy(statusMessage = "Selected ${option.displayName}")
            }
        }
    }

    fun setSleepDndEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepository.setSleepDndEnabled(enabled)
        }
    }

    fun toggleTestSleepDnd() {
        viewModelScope.launch {
            if (settings.value.sleepDndActiveNow) {
                dndManager.restorePreviousDnd()
                _uiState.update { it.copy(statusMessage = "Sleep DND deactivated & previous mode restored") }
            } else {
                val ok = dndManager.enableSleepDnd()
                _uiState.update {
                    if (ok) {
                        it.copy(statusMessage = "Sleep DND preview enabled (Priority mode)")
                    } else {
                        it.copy(errorMessage = "Grant Notification Policy Access first.")
                    }
                }
            }
        }
    }

    fun addWhitelistedContact(name: String, phone: String) {
        viewModelScope.launch {
            val inserted = sleepRepository.addWhitelistedContact(name, phone)
            _uiState.update {
                if (inserted > 0L) {
                    it.copy(statusMessage = "Added $name to Priority Whitelist")
                } else {
                    it.copy(errorMessage = "Contact already whitelisted or number invalid.")
                }
            }
        }
    }

    fun removeWhitelistedContact(id: Long) {
        viewModelScope.launch {
            sleepRepository.removeWhitelistedContact(id)
            _uiState.update { it.copy(statusMessage = "Removed from whitelist") }
        }
    }

    fun deleteAllData() {
        if (_uiState.value.isDeletingAllData) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isDeletingAllData = true, errorMessage = null, statusMessage = null)
            }
            runCatching {
                clipPlayer.stop()
                if (SleepSessionBus.state.value.isTracking) {
                    SleepAudioMonitorService.stop(appContext)
                    SmartAlarmScheduler.cancelSmartAlarm(appContext)
                    SleepSessionBus.reset()
                }
                dndManager.restorePreviousDnd()
                sleepRepository.deleteAllData()
                prefsRepository.clearWeeklyAiReport()
                withContext(Dispatchers.IO) {
                    val clipsDir = File(appContext.filesDir, SleepAudioMonitorService.CLIPS_DIR_NAME)
                    if (clipsDir.exists()) {
                        clipsDir.deleteRecursively()
                    }
                }
            }.onSuccess {
                _uiState.update {
                    it.copy(
                        isDeletingAllData = false,
                        statusMessage = "All sleep data, audio clips, reports, and whitelisted contacts deleted.",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isDeletingAllData = false,
                        errorMessage = "Failed to delete all data: ${err.message}",
                    )
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    class Factory(
        private val context: Context,
        private val prefsRepository: UserPreferencesRepository,
        private val geminiRepository: GeminiRepository,
        private val sleepRepository: SleepRepository,
        private val dndManager: SleepDndManager,
        private val clipPlayer: AudioClipPlayer,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                context.applicationContext,
                prefsRepository,
                geminiRepository,
                sleepRepository,
                dndManager,
                clipPlayer,
            ) as T
        }
    }
}
