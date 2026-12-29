package com.example.data.repository

import com.example.data.db.AudioEventEntity
import com.example.data.db.HabitTag
import com.example.data.db.SleepDao
import com.example.data.db.SleepSessionEntity
import com.example.data.db.SleepSessionWithDetails
import com.example.data.db.WhitelistedContactEntity
import com.example.domain.SleepEngine
import kotlinx.coroutines.flow.Flow

class SleepRepository(private val dao: SleepDao) {

    val allSessions: Flow<List<SleepSessionWithDetails>> = dao.observeAllSessionsWithDetails()
    val whitelistedContacts: Flow<List<WhitelistedContactEntity>> = dao.observeWhitelistedContacts()

    fun observeSession(sessionId: Long): Flow<SleepSessionWithDetails?> =
        dao.observeSessionWithDetails(sessionId)

    suspend fun saveCompletedSession(
        bedtimeMillis: Long,
        wakeTimeMillis: Long,
        habitTags: List<HabitTag>,
        notes: String,
        audioEvents: List<AudioEventEntity>,
    ): Long {
        val computed = SleepEngine.computeSession(
            bedtimeMillis = bedtimeMillis,
            wakeTimeMillis = wakeTimeMillis,
            audioEvents = audioEvents,
            habitTags = habitTags,
        )
        val sessionId = dao.insertSession(
            SleepSessionEntity(
                bedtimeMillis = bedtimeMillis,
                wakeTimeMillis = wakeTimeMillis,
                durationMinutes = computed.durationMinutes,
                sleepScore = computed.sleepScore,
                awakeMinutes = computed.awakeMinutes,
                lightMinutes = computed.lightMinutes,
                deepMinutes = computed.deepMinutes,
                remMinutes = computed.remMinutes,
                habitTagsRaw = HabitTag.serializeList(habitTags),
                notes = notes.trim(),
            )
        )
        dao.insertStages(computed.stages.map { it.copy(sessionId = sessionId) })
        if (audioEvents.isNotEmpty()) {
            dao.insertAudioEvents(audioEvents.map { it.copy(sessionId = sessionId) })
        }
        return sessionId
    }

    suspend fun updateSessionNotes(sessionId: Long, notes: String) {
        dao.updateSessionNotes(sessionId, notes.trim())
    }

    suspend fun updateSessionTags(sessionId: Long, tags: List<HabitTag>) {
        dao.updateSessionTags(sessionId, HabitTag.serializeList(tags))
    }

    suspend fun saveGeminiInsight(sessionId: Long, insight: String, model: String) {
        dao.updateGeminiInsight(sessionId, insight, model, System.currentTimeMillis())
    }

    suspend fun deleteSession(sessionId: Long) {
        dao.deleteSessionById(sessionId)
    }

    suspend fun deleteAllData() {
        // CASCADE foreign keys on sleep_stages and audio_events remove child rows automatically
        dao.deleteAllSessions()
        dao.deleteAllWhitelistedContacts()
    }

    suspend fun addWhitelistedContact(displayName: String, rawNumber: String): Long {
        val normalized = normalizePhoneNumber(rawNumber)
        if (normalized.isEmpty()) return -1L
        return dao.insertWhitelistedContact(
            WhitelistedContactEntity(
                displayName = displayName.trim().ifBlank { rawNumber.trim() },
                phoneNumber = rawNumber.trim(),
                normalizedNumber = normalized,
            )
        )
    }

    suspend fun removeWhitelistedContact(id: Long) {
        dao.deleteWhitelistedContactById(id)
    }

    suspend fun getAllWhitelistedNumbers(): List<String> = dao.getAllWhitelistedNumbers()

    companion object {
        fun normalizePhoneNumber(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            // Keep trailing 10 digits when longer international prefix is present so matching is resilient
            return if (digits.length > 10) digits.takeLast(10) else digits
        }

        fun numbersMatch(incomingNormalized: String, whitelistedNormalized: String): Boolean {
            if (incomingNormalized.isEmpty() || whitelistedNormalized.isEmpty()) return false
            return incomingNormalized == whitelistedNormalized ||
                incomingNormalized.endsWith(whitelistedNormalized) ||
                whitelistedNormalized.endsWith(incomingNormalized)
        }
    }
}
