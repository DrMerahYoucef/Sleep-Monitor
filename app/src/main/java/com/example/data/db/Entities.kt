package com.example.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class SleepStageType(val label: String) {
    AWAKE("Awake"),
    LIGHT("Light"),
    DEEP("Deep"),
    REM("REM"),
}

enum class AudioEventType(val label: String) {
    SNORING("Snoring"),
    SLEEP_TALKING("Sleep Talking"),
    COUGHING("Coughing"),
    AMBIENT_SPIKE("Ambient Noise"),
}

enum class HabitTag(val id: String, val label: String, val positive: Boolean = false) {
    CAFFEINE("caffeine", "Caffeine"),
    EXERCISE("exercise", "Exercise", positive = true),
    LATE_MEAL("late_meal", "Late Meal"),
    ALCOHOL("alcohol", "Alcohol"),
    STRESS("stress", "Stress"),
    READING("reading", "Reading", positive = true),
    SCREEN_TIME("screen_time", "Screen Time"),
    ;

    companion object {
        fun fromId(id: String): HabitTag? = entries.firstOrNull { it.id == id.trim() }
        fun parseList(raw: String): List<HabitTag> =
            if (raw.isBlank()) emptyList() else raw.split(",").mapNotNull(::fromId)
        fun serializeList(tags: Collection<HabitTag>): String =
            tags.distinct().joinToString(",") { it.id }
    }
}

@Entity(tableName = "sleep_sessions")
data class SleepSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bedtimeMillis: Long,
    val wakeTimeMillis: Long,
    val durationMinutes: Int,
    val sleepScore: Int,
    val awakeMinutes: Int,
    val lightMinutes: Int,
    val deepMinutes: Int,
    val remMinutes: Int,
    val habitTagsRaw: String = "",
    val notes: String = "",
    val geminiInsight: String? = null,
    val geminiInsightModel: String? = null,
    val geminiInsightUpdatedAt: Long? = null,
)

@Entity(
    tableName = "sleep_stages",
    foreignKeys = [
        ForeignKey(
            entity = SleepSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("sessionId")],
)
data class SleepStageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val stageType: String,
    val startOffsetMinutes: Int,
    val durationMinutes: Int,
)

@Entity(
    tableName = "audio_events",
    foreignKeys = [
        ForeignKey(
            entity = SleepSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("sessionId")],
)
data class AudioEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: Long,
    val timestampMillis: Long,
    val eventType: String,
    val peakDecibels: Int,
    val durationMs: Long,
    val clipFilePath: String? = null,
)

@Entity(
    tableName = "whitelisted_contacts",
    indices = [Index(value = ["normalizedNumber"], unique = true)],
)
data class WhitelistedContactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val displayName: String,
    val phoneNumber: String,
    val normalizedNumber: String,
    val addedAtMillis: Long = System.currentTimeMillis(),
)

data class SleepSessionWithDetails(
    @Embedded val session: SleepSessionEntity,
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    val stages: List<SleepStageEntity>,
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    val audioEvents: List<AudioEventEntity>,
)
