package com.example.data.prefs

import android.app.NotificationManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sleepMonitorDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sleep_monitor_prefs"
)

data class AppSettings(
    val hasApiKey: Boolean = false,
    val maskedApiKeyHint: String = "",
    val selectedModelId: String = "",
    val selectedModelDisplayName: String = "",
    val sleepDndEnabled: Boolean = true,
    val sleepDndActiveNow: Boolean = false,
    val previousInterruptionFilter: Int = NotificationManager.INTERRUPTION_FILTER_ALL,
    val smartAlarmEnabled: Boolean = true,
    val alarmHour: Int = 7,
    val alarmMinute: Int = 0,
    val alarmWindowMinutes: Int = 30,
    val ambientVolume: Float = 0.55f,
    val lastSoundId: String = "rain",
    val weeklyAiReport: String? = null,
    val weeklyAiReportModel: String? = null,
    val weeklyAiReportUpdatedAt: Long? = null,
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ENCRYPTED_API_KEY = stringPreferencesKey("encrypted_gemini_api_key")
        val SELECTED_MODEL_ID = stringPreferencesKey("selected_gemini_model_id")
        val SELECTED_MODEL_DISPLAY = stringPreferencesKey("selected_gemini_model_display")
        val SLEEP_DND_ENABLED = booleanPreferencesKey("sleep_dnd_enabled")
        val SLEEP_DND_ACTIVE_NOW = booleanPreferencesKey("sleep_dnd_active_now")
        val PREVIOUS_DND_FILTER = intPreferencesKey("previous_dnd_filter")
        val SMART_ALARM_ENABLED = booleanPreferencesKey("smart_alarm_enabled")
        val ALARM_HOUR = intPreferencesKey("alarm_hour")
        val ALARM_MINUTE = intPreferencesKey("alarm_minute")
        val ALARM_WINDOW_MIN = intPreferencesKey("alarm_window_min")
        val AMBIENT_VOLUME = floatPreferencesKey("ambient_volume")
        val LAST_SOUND_ID = stringPreferencesKey("last_sound_id")
        val WEEKLY_AI_REPORT = stringPreferencesKey("weekly_ai_report")
        val WEEKLY_AI_REPORT_MODEL = stringPreferencesKey("weekly_ai_report_model")
        val WEEKLY_AI_REPORT_TIME = longPreferencesKey("weekly_ai_report_time")
    }

    val settingsFlow: Flow<AppSettings> = context.sleepMonitorDataStore.data.map { prefs ->
        val encrypted = prefs[Keys.ENCRYPTED_API_KEY].orEmpty()
        val hasKey = encrypted.isNotBlank()
        val hint = if (hasKey) {
            val plain = SecureKeyStore.decrypt(encrypted)
            if (plain.length >= 8) {
                "${plain.take(4)}••••${plain.takeLast(4)}"
            } else if (plain.isNotEmpty()) {
                "••••••"
            } else {
                ""
            }
        } else {
            ""
        }
        AppSettings(
            hasApiKey = hint.isNotEmpty(),
            maskedApiKeyHint = hint,
            selectedModelId = prefs[Keys.SELECTED_MODEL_ID].orEmpty(),
            selectedModelDisplayName = prefs[Keys.SELECTED_MODEL_DISPLAY].orEmpty(),
            sleepDndEnabled = prefs[Keys.SLEEP_DND_ENABLED] ?: true,
            sleepDndActiveNow = prefs[Keys.SLEEP_DND_ACTIVE_NOW] ?: false,
            previousInterruptionFilter = prefs[Keys.PREVIOUS_DND_FILTER]
                ?: NotificationManager.INTERRUPTION_FILTER_ALL,
            smartAlarmEnabled = prefs[Keys.SMART_ALARM_ENABLED] ?: true,
            alarmHour = prefs[Keys.ALARM_HOUR] ?: 7,
            alarmMinute = prefs[Keys.ALARM_MINUTE] ?: 0,
            alarmWindowMinutes = prefs[Keys.ALARM_WINDOW_MIN] ?: 30,
            ambientVolume = prefs[Keys.AMBIENT_VOLUME] ?: 0.55f,
            lastSoundId = prefs[Keys.LAST_SOUND_ID] ?: "rain",
            weeklyAiReport = prefs[Keys.WEEKLY_AI_REPORT],
            weeklyAiReportModel = prefs[Keys.WEEKLY_AI_REPORT_MODEL],
            weeklyAiReportUpdatedAt = prefs[Keys.WEEKLY_AI_REPORT_TIME],
        )
    }

    suspend fun getDecryptedApiKey(): String {
        val prefs = context.sleepMonitorDataStore.data.first()
        val encrypted = prefs[Keys.ENCRYPTED_API_KEY].orEmpty()
        return if (encrypted.isBlank()) "" else SecureKeyStore.decrypt(encrypted)
    }

    suspend fun saveApiKey(rawApiKey: String) {
        val trimmed = rawApiKey.trim()
        val encrypted = if (trimmed.isEmpty()) "" else SecureKeyStore.encrypt(trimmed)
        context.sleepMonitorDataStore.edit { prefs ->
            prefs[Keys.ENCRYPTED_API_KEY] = encrypted
        }
    }

    suspend fun clearApiKey() {
        context.sleepMonitorDataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_API_KEY)
            prefs.remove(Keys.SELECTED_MODEL_ID)
            prefs.remove(Keys.SELECTED_MODEL_DISPLAY)
        }
    }

    suspend fun saveSelectedModel(modelId: String, displayName: String) {
        context.sleepMonitorDataStore.edit { prefs ->
            prefs[Keys.SELECTED_MODEL_ID] = modelId
            prefs[Keys.SELECTED_MODEL_DISPLAY] = displayName
        }
    }

    suspend fun setSleepDndEnabled(enabled: Boolean) {
        context.sleepMonitorDataStore.edit { prefs ->
            prefs[Keys.SLEEP_DND_ENABLED] = enabled
        }
    }

    suspend fun setSleepDndActiveState(active: Boolean, previousFilter: Int? = null) {
        context.sleepMonitorDataStore.edit { prefs ->
            prefs[Keys.SLEEP_DND_ACTIVE_NOW] = active
            if (previousFilter != null) {
                prefs[Keys.PREVIOUS_DND_FILTER] = previousFilter
            }
        }
    }

    suspend fun getPreviousDndFilter(): Int {
        val prefs = context.sleepMonitorDataStore.data.first()
        return prefs[Keys.PREVIOUS_DND_FILTER] ?: NotificationManager.INTERRUPTION_FILTER_ALL
    }

    suspend fun isSleepDndActiveNow(): Boolean {
        val prefs = context.sleepMonitorDataStore.data.first()
        return prefs[Keys.SLEEP_DND_ACTIVE_NOW] ?: false
    }

    suspend fun updateSmartAlarm(
        enabled: Boolean,
        hour: Int,
        minute: Int,
        windowMinutes: Int,
    ) {
        context.sleepMonitorDataStore.edit { prefs ->
            prefs[Keys.SMART_ALARM_ENABLED] = enabled
            prefs[Keys.ALARM_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.ALARM_MINUTE] = minute.coerceIn(0, 59)
            prefs[Keys.ALARM_WINDOW_MIN] = windowMinutes.coerceIn(10, 60)
        }
    }

    suspend fun setAmbientVolume(volume: Float) {
        context.sleepMonitorDataStore.edit { prefs ->
            prefs[Keys.AMBIENT_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setLastSoundId(soundId: String) {
        context.sleepMonitorDataStore.edit { prefs ->
            prefs[Keys.LAST_SOUND_ID] = soundId
        }
    }

    suspend fun saveWeeklyAiReport(report: String, model: String, updatedAt: Long) {
        context.sleepMonitorDataStore.edit { prefs ->
            prefs[Keys.WEEKLY_AI_REPORT] = report
            prefs[Keys.WEEKLY_AI_REPORT_MODEL] = model
            prefs[Keys.WEEKLY_AI_REPORT_TIME] = updatedAt
        }
    }

    suspend fun clearWeeklyAiReport() {
        context.sleepMonitorDataStore.edit { prefs ->
            prefs.remove(Keys.WEEKLY_AI_REPORT)
            prefs.remove(Keys.WEEKLY_AI_REPORT_MODEL)
            prefs.remove(Keys.WEEKLY_AI_REPORT_TIME)
        }
    }
}
