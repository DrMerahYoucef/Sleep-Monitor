package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sick
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.AudioEventEntity
import com.example.data.db.AudioEventType
import com.example.data.db.HabitTag
import com.example.domain.SleepEngine
import com.example.ui.components.HypnogramChart
import com.example.ui.components.OledCard
import com.example.ui.components.SleepScoreRing
import com.example.ui.components.StageLegendRow
import com.example.ui.components.StageProportionBar
import com.example.ui.theme.EventAmbient
import com.example.ui.theme.EventCough
import com.example.ui.theme.EventSnore
import com.example.ui.theme.EventTalk
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoMist
import com.example.ui.theme.IndigoPeriwinkle
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.OledBlack
import com.example.ui.theme.StatusAlert
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.SleepViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDetailScreen(
    sessionId: Long,
    viewModel: SleepViewModel,
    onBack: () -> Unit,
    onGoToSettings: () -> Unit,
) {
    val sessionFlow = remember(sessionId) { viewModel.observeSession(sessionId) }
    val details by sessionFlow.collectAsStateWithLifecycle(initialValue = null)
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val playingEventId by viewModel.playingClipEventId.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    var noteDraft by remember(sessionId) { mutableStateOf("") }
    var noteInitialized by remember(sessionId) { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(details?.session?.notes) {
        if (!noteInitialized && details != null) {
            noteDraft = details?.session?.notes.orEmpty()
            noteInitialized = true
        }
    }

    if (showDeleteConfirm && details != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = SurfaceElevated,
            title = { Text("Delete sleep session?", color = TextPrimary) },
            text = {
                Text(
                    "This removes the session, stages, and sound logs permanently from local storage.",
                    color = TextSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteSession(sessionId)
                        onBack()
                    }
                ) {
                    Text("Delete", color = StatusAlert)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = IndigoMist)
                }
            },
        )
    }

    Scaffold(
        containerColor = OledBlack,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = OledBlack,
                    titleContentColor = TextPrimary,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary,
                        )
                    }
                },
                title = {
                    Text(
                        text = details?.let { SleepEngine.formatShortDate(it.session.bedtimeMillis) }
                            ?: "Session Details",
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                actions = {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_session_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete session",
                            tint = TextSecondary,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        val current = details
        if (current == null) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = IndigoPeriwinkle)
            }
            return@Scaffold
        }

        val s = current.session
        val selectedTags = HabitTag.parseList(s.habitTagsRaw)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(OledBlack)
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Hero score & duration summary
            item {
                OledCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = SleepEngine.formatDuration(s.durationMinutes),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = TextPrimary,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${SleepEngine.formatDateTime(s.bedtimeMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                            Text(
                                text = "Wake ${SleepEngine.formatTime(s.wakeTimeMillis)}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = TextTertiary,
                            )
                        }
                        SleepScoreRing(
                            score = s.sleepScore,
                            ringSize = 124.dp,
                            strokeWidth = 11.dp,
                            caption = "Score",
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    StageProportionBar(
                        awakeMin = s.awakeMinutes,
                        lightMin = s.lightMinutes,
                        deepMin = s.deepMinutes,
                        remMin = s.remMinutes,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    StageLegendRow(
                        awakeMin = s.awakeMinutes,
                        lightMin = s.lightMinutes,
                        deepMin = s.deepMinutes,
                        remMin = s.remMinutes,
                    )
                }
            }

            // Hypnogram timeline
            item {
                OledCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Sleep Stages Timeline",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    HypnogramChart(
                        stages = current.stages,
                        totalDurationMinutes = s.durationMinutes,
                        bedtimeMillis = s.bedtimeMillis,
                        wakeTimeMillis = s.wakeTimeMillis,
                    )
                }
            }

            // Gemini AI Insights card
            item {
                OledCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = IndigoContainer.copy(alpha = 0.65f),
                    borderColor = IndigoPrimary.copy(alpha = 0.7f),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = IndigoMist,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Gemini Sleep Insights",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                            )
                        }
                        if (settings.selectedModelDisplayName.isNotBlank()) {
                            Text(
                                text = settings.selectedModelDisplayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = IndigoMist,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (!draft.aiError.isNullOrBlank()) {
                        Text(
                            text = draft.aiError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAlert,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(onClick = {
                            viewModel.clearAiError()
                            onGoToSettings()
                        }) {
                            Text("Configure Gemini in Settings", color = IndigoMist)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (!s.geminiInsight.isNullOrBlank()) {
                        Text(
                            text = s.geminiInsight,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    } else if (!draft.isAnalyzingSession) {
                        Text(
                            text = "Send this night's duration, stages, audio events, habit tags, and dream notes to your selected Gemini model for personalized recommendations.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Button(
                        onClick = { viewModel.analyzeSessionWithGemini(current) },
                        enabled = !draft.isAnalyzingSession,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("analyze_gemini_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IndigoPrimary,
                            contentColor = Color.White,
                        ),
                    ) {
                        if (draft.isAnalyzingSession) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Analyzing with Gemini…")
                        } else {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (s.geminiInsight.isNullOrBlank()) "Analyze with Gemini" else "Re-analyze with Gemini"
                            )
                        }
                    }
                }
            }

            // Habit tags + Dream journal notes
            item {
                OledCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Pre-Sleep Habits & Dream Journal",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HabitTag.entries.forEach { tag ->
                            val active = tag in selectedTags
                            FilterChip(
                                selected = active,
                                onClick = { viewModel.toggleSessionTag(current, tag) },
                                label = { Text(tag.label, style = MaterialTheme.typography.labelMedium) },
                                leadingIcon = if (active) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SurfaceElevated,
                                    labelColor = TextSecondary,
                                    selectedContainerColor = IndigoPrimary.copy(alpha = 0.35f),
                                    selectedLabelColor = IndigoMist,
                                    selectedLeadingIconColor = IndigoMist,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = active,
                                    borderColor = SurfaceOutline,
                                    selectedBorderColor = IndigoPeriwinkle,
                                ),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        label = { Text("Dream journal & notes", color = TextSecondary) },
                        minLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = IndigoPeriwinkle,
                            unfocusedBorderColor = SurfaceOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = IndigoPeriwinkle,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("session_notes_input"),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        OutlinedButton(
                            onClick = { viewModel.saveSessionNotes(s.id, noteDraft) },
                            border = BorderStroke(1.dp, IndigoPeriwinkle),
                            modifier = Modifier.testTag("save_notes_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = null,
                                tint = IndigoMist,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Notes", color = IndigoMist)
                        }
                    }
                }
            }

            // Nighttime Audio Events Timeline
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Sound Events Timeline",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = "${current.audioEvents.size} events",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextTertiary,
                    )
                }
            }

            if (current.audioEvents.isEmpty()) {
                item {
                    OledCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null,
                                tint = TextTertiary,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Quiet night — no sound spikes crossed the recording threshold.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            } else {
                items(current.audioEvents.sortedBy { it.timestampMillis }, key = { it.id }) { event ->
                    AudioEventRow(
                        event = event,
                        isPlaying = playingEventId == event.id,
                        onTogglePlay = { viewModel.toggleClipPlayback(event.id, event.clipFilePath) },
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioEventRow(
    event: AudioEventEntity,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
) {
    val type = runCatching { AudioEventType.valueOf(event.eventType) }
        .getOrDefault(AudioEventType.AMBIENT_SPIKE)
    val (icon, accent) = when (type) {
        AudioEventType.SNORING -> Icons.Default.GraphicEq to EventSnore
        AudioEventType.SLEEP_TALKING -> Icons.Default.RecordVoiceOver to EventTalk
        AudioEventType.COUGHING -> Icons.Default.Sick to EventCough
        AudioEventType.AMBIENT_SPIKE -> Icons.Default.VolumeUp to EventAmbient
    }
    val hasClip = !event.clipFilePath.isNullOrBlank()

    OledCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 12.dp,
        cornerRadius = 16.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = type.label,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = type.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "${event.peakDecibels} dB",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(SleepEngine.formatTime(event.timestampMillis))
                        append(" · ${(event.durationMs / 1000.0).let { String.format("%.1fs", it) }}")
                        if (!hasClip) append(" · Log only")
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = TextSecondary,
                )
            }
            if (hasClip) {
                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier.testTag("play_clip_${event.id}"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Stop clip" else "Play audio clip",
                        tint = if (isPlaying) IndigoMist else IndigoPeriwinkle,
                    )
                }
            }
        }
    }
}
