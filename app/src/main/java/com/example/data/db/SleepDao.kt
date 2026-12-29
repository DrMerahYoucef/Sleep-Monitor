package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SleepDao {

    @Transaction
    @Query("SELECT * FROM sleep_sessions ORDER BY bedtimeMillis DESC")
    fun observeAllSessionsWithDetails(): Flow<List<SleepSessionWithDetails>>

    @Transaction
    @Query("SELECT * FROM sleep_sessions WHERE id = :sessionId")
    fun observeSessionWithDetails(sessionId: Long): Flow<SleepSessionWithDetails?>

    @Transaction
    @Query("SELECT * FROM sleep_sessions ORDER BY bedtimeMillis DESC LIMIT :limit")
    fun observeRecentSessionsWithDetails(limit: Int): Flow<List<SleepSessionWithDetails>>

    @Query("SELECT COUNT(*) FROM sleep_sessions")
    suspend fun getSessionCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SleepSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStages(stages: List<SleepStageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudioEvents(events: List<AudioEventEntity>)

    @Update
    suspend fun updateSession(session: SleepSessionEntity)

    @Query("UPDATE sleep_sessions SET notes = :notes WHERE id = :sessionId")
    suspend fun updateSessionNotes(sessionId: Long, notes: String)

    @Query("UPDATE sleep_sessions SET habitTagsRaw = :tagsRaw WHERE id = :sessionId")
    suspend fun updateSessionTags(sessionId: Long, tagsRaw: String)

    @Query(
        "UPDATE sleep_sessions SET geminiInsight = :insight, geminiInsightModel = :model, " +
            "geminiInsightUpdatedAt = :updatedAt WHERE id = :sessionId"
    )
    suspend fun updateGeminiInsight(
        sessionId: Long,
        insight: String,
        model: String,
        updatedAt: Long,
    )

    @Query("DELETE FROM sleep_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("DELETE FROM sleep_sessions")
    suspend fun deleteAllSessions()

    // Whitelisted Contacts
    @Query("SELECT * FROM whitelisted_contacts ORDER BY displayName ASC")
    fun observeWhitelistedContacts(): Flow<List<WhitelistedContactEntity>>

    @Query("SELECT normalizedNumber FROM whitelisted_contacts")
    suspend fun getAllWhitelistedNumbers(): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWhitelistedContact(contact: WhitelistedContactEntity): Long

    @Query("DELETE FROM whitelisted_contacts WHERE id = :id")
    suspend fun deleteWhitelistedContactById(id: Long)

    @Query("DELETE FROM whitelisted_contacts")
    suspend fun deleteAllWhitelistedContacts()
}
