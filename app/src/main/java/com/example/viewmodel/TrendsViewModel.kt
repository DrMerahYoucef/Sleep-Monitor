package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.db.HabitTag
import com.example.data.db.SleepSessionWithDetails
import com.example.data.network.GeminiRepository
import com.example.data.prefs.AppSettings
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repository.SleepRepository
import com.example.domain.SleepEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

enum class TrendsPeriod(val label: String, val days: Int) {
    WEEKLY("Weekly", 7),
    MONTHLY("Monthly", 30),
}

data class HabitImpact(
    val tag: HabitTag,
    val occurrences: Int,
    val avgScoreWithTag: Int,
    val scoreDelta: Int,
)

data class TrendsUiState(
    val period: TrendsPeriod = TrendsPeriod.WEEKLY,
    val sessions: List<SleepSessionWithDetails> = emptyList(),
    val avgScore: Int = 0,
    val avgDurationMinutes: Int = 0,
    val consistencyScore: Int = 0,
    val totalAudioEvents: Int = 0,
    val avgDeepMinutes: Int = 0,
    val avgRemMinutes: Int = 0,
    val avgLightMinutes: Int = 0,
    val avgAwakeMinutes: Int = 0,
    val habitImpacts: List<HabitImpact> = emptyList(),
    val isGeneratingReport: Boolean = false,
    val reportError: String? = null,
    val reportText: String? = null,
    val reportModel: String? = null,
)

class TrendsViewModel(
    private val sleepRepository: SleepRepository,
    private val prefsRepository: UserPreferencesRepository,
    private val geminiRepository: GeminiRepository,
) : ViewModel() {

    private val _period = MutableStateFlow(TrendsPeriod.WEEKLY)
    private val _isGenerating = MutableStateFlow(false)
    private val _reportError = MutableStateFlow<String?>(null)

    val settings: StateFlow<AppSettings> = prefsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val uiState: StateFlow<TrendsUiState> = combine(
        sleepRepository.allSessions,
        _period,
        settings,
        _isGenerating,
        _reportError,
    ) { allSessions, period, prefs, isGen, error ->
        val sliced = allSessions.take(period.days)
        val entities = sliced.map { it.session }
        val overallAvg = if (entities.isEmpty()) 0 else entities.map { it.sleepScore }.average().roundToInt()
        val avgDur = if (entities.isEmpty()) 0 else entities.map { it.durationMinutes }.average().roundToInt()
        val consistency = SleepEngine.computeConsistencyScore(entities)
        val impacts = HabitTag.entries.mapNotNull { tag ->
            val withTag = entities.filter { tag in HabitTag.parseList(it.habitTagsRaw) }
            if (withTag.isEmpty()) return@mapNotNull null
            val tagAvg = withTag.map { it.sleepScore }.average().roundToInt()
            HabitImpact(
                tag = tag,
                occurrences = withTag.size,
                avgScoreWithTag = tagAvg,
                scoreDelta = tagAvg - overallAvg,
            )
        }.sortedByDescending { kotlin.math.abs(it.scoreDelta) }

        TrendsUiState(
            period = period,
            sessions = sliced.reversed(), // chronological left-to-right for charts
            avgScore = overallAvg,
            avgDurationMinutes = avgDur,
            consistencyScore = consistency,
            totalAudioEvents = sliced.sumOf { it.audioEvents.size },
            avgDeepMinutes = if (entities.isEmpty()) 0 else entities.map { it.deepMinutes }.average().roundToInt(),
            avgRemMinutes = if (entities.isEmpty()) 0 else entities.map { it.remMinutes }.average().roundToInt(),
            avgLightMinutes = if (entities.isEmpty()) 0 else entities.map { it.lightMinutes }.average().roundToInt(),
            avgAwakeMinutes = if (entities.isEmpty()) 0 else entities.map { it.awakeMinutes }.average().roundToInt(),
            habitImpacts = impacts,
            isGeneratingReport = isGen,
            reportError = error,
            reportText = prefs.weeklyAiReport,
            reportModel = prefs.weeklyAiReportModel,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TrendsUiState())

    fun selectPeriod(period: TrendsPeriod) {
        _period.value = period
    }

    fun clearReportError() {
        _reportError.value = null
    }

    fun generateWeeklyReport() {
        viewModelScope.launch {
            val apiKey = prefsRepository.getDecryptedApiKey()
            val modelId = settings.value.selectedModelId
            if (apiKey.isBlank()) {
                _reportError.value = "Add your Gemini API key in Settings first."
                return@launch
            }
            if (modelId.isBlank()) {
                _reportError.value = "Fetch and select a Gemini model in Settings first."
                return@launch
            }
            val recent = uiState.value.sessions.reversed()
            if (recent.isEmpty()) {
                _reportError.value = "Track at least one sleep session before analyzing."
                return@launch
            }
            _isGenerating.value = true
            _reportError.value = null
            val prompt = SleepEngine.buildWeeklyReportPrompt(recent)
            val result = geminiRepository.generateInsight(apiKey, modelId, prompt)
            result.onSuccess { report ->
                val label = settings.value.selectedModelDisplayName.ifBlank { modelId }
                prefsRepository.saveWeeklyAiReport(report, label, System.currentTimeMillis())
                _isGenerating.value = false
            }.onFailure { err ->
                _isGenerating.value = false
                _reportError.value = err.message ?: "Failed to generate weekly report."
            }
        }
    }

    class Factory(
        private val sleepRepository: SleepRepository,
        private val prefsRepository: UserPreferencesRepository,
        private val geminiRepository: GeminiRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TrendsViewModel(sleepRepository, prefsRepository, geminiRepository) as T
        }
    }
}
