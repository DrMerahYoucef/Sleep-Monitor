package com.example.domain

import com.example.data.db.AudioEventEntity
import com.example.data.db.AudioEventType
import com.example.data.db.HabitTag
import com.example.data.db.SleepSessionEntity
import com.example.data.db.SleepSessionWithDetails
import com.example.data.db.SleepStageEntity
import com.example.data.db.SleepStageType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

data class ComputedSleepSummary(
    val durationMinutes: Int,
    val sleepScore: Int,
    val awakeMinutes: Int,
    val lightMinutes: Int,
    val deepMinutes: Int,
    val remMinutes: Int,
    val stages: List<SleepStageEntity>,
)

object SleepEngine {

    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateTimeFormat = SimpleDateFormat("EEE, MMM d · HH:mm", Locale.getDefault())
    private val dayLabelFormat = SimpleDateFormat("EEE", Locale.getDefault())
    private val shortDateFormat = SimpleDateFormat("MMM d", Locale.getDefault())

    fun formatTime(millis: Long): String = timeFormat.format(Date(millis))
    fun formatDateTime(millis: Long): String = dateTimeFormat.format(Date(millis))
    fun formatDayShort(millis: Long): String = dayLabelFormat.format(Date(millis))
    fun formatShortDate(millis: Long): String = shortDateFormat.format(Date(millis))

    fun formatDuration(totalMinutes: Int): String {
        val safe = totalMinutes.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }

    fun formatElapsedTimer(elapsedSeconds: Long): String {
        val safe = elapsedSeconds.coerceAtLeast(0L)
        val h = safe / 3600L
        val m = (safe % 3600L) / 60L
        val s = safe % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    fun formatHourMinute(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun computeSession(
        bedtimeMillis: Long,
        wakeTimeMillis: Long,
        audioEvents: List<AudioEventEntity>,
        habitTags: List<HabitTag>,
        seedOffset: Long = 0L,
    ): ComputedSleepSummary {
        val durationMinutes = ((wakeTimeMillis - bedtimeMillis) / 60_000L)
            .toInt()
            .coerceAtLeast(1)

        val rng = Random(bedtimeMillis + seedOffset)
        val stages = mutableListOf<SleepStageEntity>()

        // Short initial fall-asleep latency
        var cursor = 0
        val onsetAwake = (durationMinutes * 0.04f).roundToInt().coerceIn(if (durationMinutes < 15) 0 else 4, 22)
        if (onsetAwake > 0 && cursor + onsetAwake <= durationMinutes) {
            stages.add(
                SleepStageEntity(
                    sessionId = 0L,
                    stageType = SleepStageType.AWAKE.name,
                    startOffsetMinutes = cursor,
                    durationMinutes = onsetAwake,
                )
            )
            cursor += onsetAwake
        }

        // Build ~90-minute ultradian sleep cycles
        var cycleIndex = 0
        while (cursor < durationMinutes) {
            val remaining = durationMinutes - cursor
            if (remaining <= 12) {
                stages.add(
                    SleepStageEntity(
                        sessionId = 0L,
                        stageType = SleepStageType.LIGHT.name,
                        startOffsetMinutes = cursor,
                        durationMinutes = remaining,
                    )
                )
                break
            }

            // Early cycles favor Deep sleep; later cycles favor REM
            val deepWeight = (0.34f - cycleIndex * 0.065f).coerceAtLeast(0.08f)
            val remWeight = (0.14f + cycleIndex * 0.055f).coerceAtMost(0.34f)
            val cycleLength = minOf(remaining, rng.nextInt(78, 98))

            val light1 = (cycleLength * 0.28f).roundToInt().coerceAtLeast(5)
            val deep = (cycleLength * deepWeight).roundToInt().coerceAtLeast(4)
            val light2 = (cycleLength * 0.16f).roundToInt().coerceAtLeast(4)
            val rem = (cycleLength * remWeight).roundToInt().coerceAtLeast(5)
            var used = light1 + deep + light2 + rem
            val scale = if (used > cycleLength) cycleLength.toFloat() / used.toFloat() else 1f

            fun pushStage(type: SleepStageType, minutes: Int) {
                val dur = (minutes * scale).roundToInt().coerceAtLeast(1)
                val actual = minOf(dur, durationMinutes - cursor)
                if (actual > 0) {
                    stages.add(
                        SleepStageEntity(
                            sessionId = 0L,
                            stageType = type.name,
                            startOffsetMinutes = cursor,
                            durationMinutes = actual,
                        )
                    )
                    cursor += actual
                }
            }

            pushStage(SleepStageType.LIGHT, light1)
            pushStage(SleepStageType.DEEP, deep)
            pushStage(SleepStageType.LIGHT, light2)
            pushStage(SleepStageType.REM, rem)

            // Occasional brief awakening linked to noise or late cycles
            val leftAfterCycle = durationMinutes - cursor
            if (leftAfterCycle > 14 && (cycleIndex >= 2 || audioEvents.size >= 4) && rng.nextFloat() < 0.55f) {
                val briefAwake = minOf(rng.nextInt(3, 9), leftAfterCycle)
                stages.add(
                    SleepStageEntity(
                        sessionId = 0L,
                        stageType = SleepStageType.AWAKE.name,
                        startOffsetMinutes = cursor,
                        durationMinutes = briefAwake,
                    )
                )
                cursor += briefAwake
            }
            cycleIndex++
        }

        // Inject brief awake notches around major ambient spikes
        val majorNoiseCount = audioEvents.count { it.peakDecibels >= 62 }
        val awakeMin = stages.filter { it.stageType == SleepStageType.AWAKE.name }.sumOf { it.durationMinutes }
        val lightMin = stages.filter { it.stageType == SleepStageType.LIGHT.name }.sumOf { it.durationMinutes }
        val deepMin = stages.filter { it.stageType == SleepStageType.DEEP.name }.sumOf { it.durationMinutes }
        val remMin = stages.filter { it.stageType == SleepStageType.REM.name }.sumOf { it.durationMinutes }

        // Transparent 0–100 Sleep Score calculation
        val durationScore = when {
            durationMinutes in 420..540 -> 45.0
            durationMinutes < 420 -> (durationMinutes / 420.0) * 45.0
            else -> (45.0 - ((durationMinutes - 540) / 120.0) * 10.0).coerceAtLeast(30.0)
        }
        val deepRemRatio = (deepMin + remMin).toDouble() / durationMinutes.coerceAtLeast(1)
        val stageBalanceScore = ((deepRemRatio / 0.45) * 28.0).coerceIn(8.0, 28.0)

        val awakeRatio = awakeMin.toDouble() / durationMinutes.coerceAtLeast(1)
        val continuityPenalty = (awakeRatio * 60.0) + (audioEvents.size * 1.1) + (majorNoiseCount * 1.8)
        val continuityScore = (22.0 - continuityPenalty).coerceIn(4.0, 22.0)

        val habitBonus = habitTags.count { it.positive } * 2.5 -
            habitTags.count { !it.positive } * 1.4
        val totalScore = (durationScore + stageBalanceScore + continuityScore + habitBonus)
            .roundToInt()
            .coerceIn(18, 99)

        return ComputedSleepSummary(
            durationMinutes = durationMinutes,
            sleepScore = totalScore,
            awakeMinutes = awakeMin,
            lightMinutes = lightMin,
            deepMinutes = deepMin,
            remMinutes = remMin,
            stages = stages,
        )
    }

    fun computeConsistencyScore(sessions: List<SleepSessionEntity>): Int {
        if (sessions.size < 2) return if (sessions.isEmpty()) 0 else 90
        val bedMinutesOfDay = sessions.map { session ->
            val cal = java.util.Calendar.getInstance().apply { timeInMillis = session.bedtimeMillis }
            var mins = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
            if (mins < 720) mins += 1440 // wrap past midnight cleanly around 12:00
            mins
        }
        val avg = bedMinutesOfDay.average()
        val avgDeviation = bedMinutesOfDay.map { abs(it - avg) }.average()
        return (100 - (avgDeviation / 1.8)).roundToInt().coerceIn(25, 99)
    }

    fun buildSessionAnalysisPrompt(details: SleepSessionWithDetails): String {
        val s = details.session
        val tags = HabitTag.parseList(s.habitTagsRaw).joinToString(", ") { it.label }.ifBlank { "None logged" }
        val eventCounts = details.audioEvents.groupingBy {
            runCatching { AudioEventType.valueOf(it.eventType).label }.getOrDefault(it.eventType)
        }.eachCount()
        val eventsSummary = if (eventCounts.isEmpty()) {
            "No notable sound disturbances detected."
        } else {
            eventCounts.entries.joinToString("; ") { "${it.key}: ${it.value}" }
        }
        val peakDb = details.audioEvents.maxOfOrNull { it.peakDecibels } ?: 0
        val eventTimeline = details.audioEvents.take(10).joinToString("\n") {
            "- ${formatTime(it.timestampMillis)}: ${it.eventType.replace('_', ' ')} (${it.peakDecibels} dB)"
        }.ifBlank { "None" }

        return """
            You are a calm, evidence-informed sleep coach analyzing one night from a user's sleep tracker app.
            Provide a concise, encouraging, actionable breakdown in plain text with these sections:
            1. Night Summary (2 sentences)
            2. Key Observations (3 bullet points linking stages, audio events, and habit tags)
            3. Tomorrow Night Recommendations (3 practical bullet points)

            Sleep Session Data:
            - Bedtime: ${formatDateTime(s.bedtimeMillis)}
            - Wake Time: ${formatDateTime(s.wakeTimeMillis)}
            - Total Duration: ${formatDuration(s.durationMinutes)}
            - Sleep Score: ${s.sleepScore}/100
            - Stages: Deep ${formatDuration(s.deepMinutes)}, REM ${formatDuration(s.remMinutes)}, Light ${formatDuration(s.lightMinutes)}, Awake ${formatDuration(s.awakeMinutes)}
            - Pre-sleep Habit Tags: $tags
            - Audio Events Summary: $eventsSummary (Peak: ${peakDb} dB)
            - Notable Event Timestamps:
            $eventTimeline
            - Dream Journal / Notes: ${s.notes.ifBlank { "None written" }}

            Keep the response under 220 words, warm, non-medical, and easy to scan on a phone screen.
        """.trimIndent()
    }

    fun buildWeeklyReportPrompt(sessions: List<SleepSessionWithDetails>): String {
        val recent = sessions.take(7)
        if (recent.isEmpty()) return "Provide 3 brief general tips for better sleep hygiene."
        val avgScore = recent.map { it.session.sleepScore }.average().roundToInt()
        val avgDur = recent.map { it.session.durationMinutes }.average().roundToInt()
        val consistency = computeConsistencyScore(recent.map { it.session })
        val totalEvents = recent.sumOf { it.audioEvents.size }
        val topTags = recent.flatMap { HabitTag.parseList(it.session.habitTagsRaw) }
            .groupingBy { it.label }
            .eachCount()
            .entries.sortedByDescending { it.value }
            .take(5)
            .joinToString(", ") { "${it.key} (${it.value}x)" }
            .ifBlank { "None logged" }

        val dailyLines = recent.joinToString("\n") { d ->
            val tags = HabitTag.parseList(d.session.habitTagsRaw).joinToString(",") { it.label }.ifBlank { "-" }
            "- ${formatShortDate(d.session.bedtimeMillis)}: ${formatDuration(d.session.durationMinutes)}, score ${d.session.sleepScore}, deep ${d.session.deepMinutes}m, REM ${d.session.remMinutes}m, sounds ${d.audioEvents.size}, tags: $tags"
        }

        return """
            You are a calm sleep coach writing a Weekly Sleep Report for a mobile app user.
            Write a concise, motivating report with these sections:
            1. Weekly Snapshot (2 sentences)
            2. Pattern Highlights (3 bullet points referencing habits, consistency, and sounds)
            3. Next Week Focus Plan (3 concrete bullet points)

            Metrics (last ${recent.size} nights):
            - Average Score: $avgScore/100
            - Average Duration: ${formatDuration(avgDur)}
            - Bedtime Consistency: $consistency/100
            - Total Audio Events: $totalEvents
            - Most Frequent Habit Tags: $topTags
            - Night-by-Night:
            $dailyLines

            Keep it under 240 words, friendly, non-medical, and easy to scan.
        """.trimIndent()
    }
}
