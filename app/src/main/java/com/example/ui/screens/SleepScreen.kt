package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.HabitTag
import com.example.data.db.SleepSessionWithDetails
import com.example.domain.SleepEngine
import com.example.ui.components.AudioWaveformVisualizer
import com.example.ui.components.OledCard
import com.example.ui.components.SleepScoreRing
import com.example.ui.components.StageLegendRow
import com.example.ui.components.StageProportionBar
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoMist
import com.example.ui.theme.IndigoPeriwinkle
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.OledBlack
import com.example.ui.theme.StatusGood
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.SleepViewModel

@Composable
fun SleepScreen(
    viewModel: SleepViewModel,
    onOpenSession: (Long) -> Unit,
    onOpenDndSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val draft by viewModel.draft.collectAsStateWithLifecycle()

    LaunchedEffect(draft.lastSavedSessionId) {
        val savedId = draft.lastSavedSessionId
        if (savedId != null) {
            viewModel.clearLastSavedSessionId()
            onOpenSession(savedId)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { _ ->
        // Proceed whether mic granted or denied (timer-only graceful fallback if denied)
        viewModel.startSleepTracking()
    }

    fun requestAndStartSleep() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isEmpty()) {
            viewModel.startSleepTracking()
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    AnimatedContent(
        targetState = liveState.isTracking,
        modifier = modifier.fillMaxSize().background(OledBlack),
        label = "sleepModeTransition",
    ) { isTracking ->
        if (isTracking) {
            ActiveTrackingView(
                elapsedSeconds = liveState.elapsedSeconds,
                bedtimeMillis = liveState.bedtimeMillis,
                currentDb = liveState.currentDecibels,
                peakDb = liveState.peakDecibels,
                micActive = liveState.micActive,
                dndActive = liveState.dndActivatedForSession,
                alarmRinging = liveState.alarmRinging,
                alarmText = if (settings.smartAlarmEnabled) {
                    "${SleepEngine.formatHourMinute(settings.alarmHour, settings.alarmMinute)} · ${settings.alarmWindowMinutes}m window"
                } else {
                    "Alarm Off"
                },
                waveformSamples = liveState.waveformSamples,
                eventsCount = liveState.events.size,
                latestEventLabel = liveState.events.firstOrNull()?.let {
                    "${SleepEngine.formatTime(it.timestampMillis)} · ${it.eventType.replace('_', ' ')} (${it.peakDecibels} dB)"
                },
                onDismissAlarm = { viewModel.dismissAlarmBanner() },
                onWakeUpAndSave = { viewModel.stopSleepTrackingAndSave() },
            )
        } else {
            IdleSleepDashboard(
                sessions = sessions,
                dndEnabled = settings.sleepDndEnabled,
                smartAlarmEnabled = settings.smartAlarmEnabled,
                alarmHour = settings.alarmHour,
                alarmMinute = settings.alarmMinute,
                alarmWindowMinutes = settings.alarmWindowMinutes,
                selectedTags = draft.selectedTags,
                preSleepNote = draft.preSleepNote,
                onToggleTag = { viewModel.toggleDraftTag(it) },
                onNoteChanged = { viewModel.updatePreSleepNote(it) },
                onStartSleep = { requestAndStartSleep() },
                onOpenSession = onOpenSession,
                onOpenDndSettings = onOpenDndSettings,
            )
        }
    }
}

@Composable
private fun IdleSleepDashboard(
    sessions: List<SleepSessionWithDetails>,
    dndEnabled: Boolean,
    smartAlarmEnabled: Boolean,
    alarmHour: Int,
    alarmMinute: Int,
    alarmWindowMinutes: Int,
    selectedTags: Set<HabitTag>,
    preSleepNote: String,
    onToggleTag: (HabitTag) -> Unit,
    onNoteChanged: (String) -> Unit,
    onStartSleep: () -> Unit,
    onOpenSession: (Long) -> Unit,
    onOpenDndSettings: () -> Unit,
) {
    val latest = sessions.firstOrNull()
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_sleep_night_hero_1798582768481)
    } else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Serene atmospheric hero header melting seamlessly into pure OLED black
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(278.dp),
            ) {
                AsyncImage(
                    model = R.drawable.img_sleep_night_hero_1798582768481,
                    contentDescription = "Nocturnal indigo aurora",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .align(Alignment.TopCenter),
                )
                // Fade bottom & sides into pure #000000 OLED black
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Black.copy(alpha = 0.15f),
                                    OledBlack.copy(alpha = 0.85f),
                                    OledBlack,
                                )
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Sleep Monitor",
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = latest?.let {
                                    "Last night · ${SleepEngine.formatShortDate(it.session.bedtimeMillis)}"
                                } ?: "Ready for your first night",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                        Surface(
                            color = IndigoContainer.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, SurfaceOutline),
                            modifier = Modifier
                                .testTag("sleep_dnd_pill")
                                .clickable(onClick = onOpenDndSettings),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (dndEnabled) Icons.Default.DoNotDisturbOn else Icons.Default.NotificationsOff,
                                    contentDescription = "Sleep DND status",
                                    tint = if (dndEnabled) IndigoMist else TextTertiary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (dndEnabled) "DND Ready" else "DND Off",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (dndEnabled) IndigoMist else TextTertiary,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    SleepScoreRing(
                        score = latest?.session?.sleepScore ?: 0,
                        ringSize = 180.dp,
                        strokeWidth = 14.dp,
                    )
                }
            }
        }

        // Last night quick breakdown
        if (latest != null) {
            item {
                OledCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("last_night_card")
                        .clickable { onOpenSession(latest.session.id) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = SleepEngine.formatDuration(latest.session.durationMinutes),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = TextPrimary,
                            )
                            Text(
                                text = "${SleepEngine.formatTime(latest.session.bedtimeMillis)} – ${SleepEngine.formatTime(latest.session.wakeTimeMillis)}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = TextSecondary,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = "Audio events",
                                tint = IndigoPeriwinkle,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${latest.audioEvents.size} sounds",
                                style = MaterialTheme.typography.labelMedium,
                                color = IndigoMist,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open details",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    StageProportionBar(
                        awakeMin = latest.session.awakeMinutes,
                        lightMin = latest.session.lightMinutes,
                        deepMin = latest.session.deepMinutes,
                        remMin = latest.session.remMinutes,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    StageLegendRow(
                        awakeMin = latest.session.awakeMinutes,
                        lightMin = latest.session.lightMinutes,
                        deepMin = latest.session.deepMinutes,
                        remMin = latest.session.remMinutes,
                    )
                }
            }
        }

        // Pre-sleep Habit Tags & Start Sleep CTA
        item {
            OledCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                borderColor = IndigoDeep.copy(alpha = 0.85f),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Tonight's Prep",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = "Smart alarm",
                            tint = if (smartAlarmEnabled) IndigoPeriwinkle else TextTertiary,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (smartAlarmEnabled) {
                                "${SleepEngine.formatHourMinute(alarmHour, alarmMinute)} ±${alarmWindowMinutes}m"
                            } else {
                                "Alarm Off"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = if (smartAlarmEnabled) IndigoMist else TextTertiary,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tag habits before you sleep to uncover trends",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HabitTag.entries.forEach { tag ->
                        val selected = tag in selectedTags
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleTag(tag) },
                            label = {
                                Text(
                                    text = tag.label,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                            leadingIcon = if (selected) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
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
                                selected = selected,
                                borderColor = SurfaceOutline,
                                selectedBorderColor = IndigoPeriwinkle,
                            ),
                            modifier = Modifier.testTag("habit_chip_${tag.id}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = preSleepNote,
                    onValueChange = onNoteChanged,
                    placeholder = {
                        Text(
                            "Pre-sleep thought or evening note (optional)",
                            color = TextTertiary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    singleLine = true,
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
                        .testTag("presleep_note_input"),
                )

                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onStartSleep,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("start_sleep_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = IndigoPrimary,
                        contentColor = Color.White,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Bedtime,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Start Sleep Tracking",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }

        // Recent Sessions header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Recent Nights",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                )
                Text(
                    text = "${sessions.size} logged",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary,
                )
            }
        }

        if (sessions.isEmpty()) {
            item {
                OledCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bedtime,
                            contentDescription = null,
                            tint = IndigoPeriwinkle,
                            modifier = Modifier.size(32.dp),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No sleep nights yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Tap Start Sleep Tracking above when you head to bed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        } else {
            items(sessions.take(10), key = { it.session.id }) { details ->
                SessionHistoryCard(
                    details = details,
                    onClick = { onOpenSession(details.session.id) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun SessionHistoryCard(
    details: SleepSessionWithDetails,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val s = details.session
    val tags = HabitTag.parseList(s.habitTagsRaw)
    OledCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("session_card_${s.id}")
            .clickable(onClick = onClick),
        contentPadding = 14.dp,
        cornerRadius = 18.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Compact score badge
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(IndigoPrimary.copy(alpha = 0.45f), IndigoDeep.copy(alpha = 0.7f)),
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = s.sleepScore.toString(),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = IndigoMist,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = SleepEngine.formatShortDate(s.bedtimeMillis),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "· ${SleepEngine.formatDuration(s.durationMinutes)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = TextSecondary,
                    )
                    if (!s.geminiInsight.isNullOrBlank()) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Gemini analyzed",
                            tint = IndigoPeriwinkle,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(SleepEngine.formatTime(s.bedtimeMillis))
                        append("–")
                        append(SleepEngine.formatTime(s.wakeTimeMillis))
                        append(" · ")
                        append("${details.audioEvents.size} audio events")
                        if (tags.isNotEmpty()) {
                            append(" · ")
                            append(tags.take(2).joinToString(", ") { it.label })
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "View session",
                tint = TextTertiary,
            )
        }
    }
}

@Composable
private fun ActiveTrackingView(
    elapsedSeconds: Long,
    bedtimeMillis: Long,
    currentDb: Int,
    peakDb: Int,
    micActive: Boolean,
    dndActive: Boolean,
    alarmRinging: Boolean,
    alarmText: String,
    waveformSamples: List<Float>,
    eventsCount: Int,
    latestEventLabel: String?,
    onDismissAlarm: () -> Unit,
    onWakeUpAndSave: () -> Unit,
) {
    val pulse by rememberInfiniteTransition(label = "sleepPulse").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "haloScale",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // Status chips row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatusPill(
                icon = if (micActive) Icons.Default.Mic else Icons.Default.MicOff,
                text = if (micActive) "Mic Monitoring" else "Timer Mode",
                tint = if (micActive) StatusGood else StatusWarn,
            )
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                icon = Icons.Default.DoNotDisturbOn,
                text = if (dndActive) "Sleep DND On" else "DND Manual",
                tint = if (dndActive) IndigoMist else TextTertiary,
            )
        }

        if (alarmRinging) {
            OledCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = IndigoDeep.copy(alpha = 0.65f),
                borderColor = IndigoMist,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.WbSunny,
                            contentDescription = "Smart alarm ringing",
                            tint = StatusWarn,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Smart Alarm Window",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = "DND automatically restored",
                                style = MaterialTheme.typography.bodySmall,
                                color = IndigoMist,
                            )
                        }
                    }
                    OutlinedButton(onClick = onDismissAlarm) {
                        Text("Dismiss")
                    }
                }
            }
        }

        // Center breathing bedside clock
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(220.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .scale(pulse)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    IndigoDeep.copy(alpha = 0.52f),
                                    IndigoPrimary.copy(alpha = 0.14f),
                                    Color.Transparent,
                                )
                            )
                        ),
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Bedtime,
                        contentDescription = null,
                        tint = IndigoPeriwinkle,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = SleepEngine.formatElapsedTimer(elapsedSeconds),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 44.sp,
                            fontFeatureSettings = "tnum",
                        ),
                        color = TextPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Bedtime ${SleepEngine.formatTime(bedtimeMillis)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = TextSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            OledCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = SurfaceCard,
                borderColor = SurfaceOutline,
                contentPadding = 16.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Ambient Level",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary,
                    )
                    Text(
                        text = "$currentDb dB  ·  Peak $peakDb dB",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = IndigoMist,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                AudioWaveformVisualizer(samples = waveformSamples)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "$eventsCount sound spikes logged",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                    Text(
                        text = alarmText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = TextTertiary,
                    )
                }
                if (latestEventLabel != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Latest: $latestEventLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = IndigoPeriwinkle,
                    )
                }
            }
        }

        // Bottom wake-up control
        Button(
            onClick = onWakeUpAndSave,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .testTag("stop_sleep_button"),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = IndigoDeep,
                contentColor = TextPrimary,
            ),
            border = BorderStroke(1.dp, IndigoPeriwinkle),
        ) {
            Icon(
                imageVector = Icons.Default.Stop,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Wake Up & Save Session",
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun StatusPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    tint: Color,
) {
    Surface(
        color = SurfaceCard,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, SurfaceOutline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
            )
        }
    }
}
