package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.AmbientSoundType
import com.example.domain.SleepEngine
import com.example.service.SmartAlarmScheduler
import com.example.ui.components.OledCard
import com.example.ui.theme.IndigoContainer
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.IndigoMist
import com.example.ui.theme.IndigoPeriwinkle
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.OledBlack
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceOutline
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.viewmodel.SoundsViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundsScreen(
    viewModel: SoundsViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val timerMinutes by viewModel.selectedTimerMinutes.collectAsStateWithLifecycle()

    var showTimePicker by remember { mutableStateOf(false) }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = settings.alarmHour,
            initialMinute = settings.alarmMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = SurfaceElevated,
            title = { Text("Set Wake-Up Time", color = TextPrimary) },
            text = {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(
                        state = timePickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = SurfaceCard,
                            selectorColor = IndigoPrimary,
                            periodSelectorBorderColor = SurfaceOutline,
                            timeSelectorSelectedContainerColor = IndigoDeep,
                            timeSelectorSelectedContentColor = IndigoMist,
                            timeSelectorUnselectedContainerColor = SurfaceCard,
                            timeSelectorUnselectedContentColor = TextSecondary,
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateSmartAlarm(
                            enabled = true,
                            hour = timePickerState.hour,
                            minute = timePickerState.minute,
                            windowMinutes = settings.alarmWindowMinutes,
                        )
                        showTimePicker = false
                    }
                ) {
                    Text("Save Alarm", color = IndigoMist)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = "Sounds & Alarm",
                    style = MaterialTheme.typography.headlineLarge,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Offline synthesized sleep soundscapes & gentle wake window",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        // 2x2 Ambient Sound Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SoundTile(
                        sound = AmbientSoundType.RAIN,
                        isActive = playback.isPlaying && playback.activeSound == AmbientSoundType.RAIN,
                        onClick = { viewModel.toggleSound(AmbientSoundType.RAIN) },
                        modifier = Modifier.weight(1f),
                    )
                    SoundTile(
                        sound = AmbientSoundType.OCEAN,
                        isActive = playback.isPlaying && playback.activeSound == AmbientSoundType.OCEAN,
                        onClick = { viewModel.toggleSound(AmbientSoundType.OCEAN) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SoundTile(
                        sound = AmbientSoundType.WHITE_NOISE,
                        isActive = playback.isPlaying && playback.activeSound == AmbientSoundType.WHITE_NOISE,
                        onClick = { viewModel.toggleSound(AmbientSoundType.WHITE_NOISE) },
                        modifier = Modifier.weight(1f),
                    )
                    SoundTile(
                        sound = AmbientSoundType.SOFT_WIND,
                        isActive = playback.isPlaying && playback.activeSound == AmbientSoundType.SOFT_WIND,
                        onClick = { viewModel.toggleSound(AmbientSoundType.SOFT_WIND) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Volume & Sleep Timer Card
        item {
            OledCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.VolumeUp,
                            contentDescription = "Volume",
                            tint = IndigoPeriwinkle,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Soundscape Volume",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }
                    Text(
                        text = "${(playback.volume * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = IndigoMist,
                    )
                }
                Slider(
                    value = playback.volume,
                    onValueChange = { viewModel.setVolume(it) },
                    colors = SliderDefaults.colors(
                        thumbColor = IndigoMist,
                        activeTrackColor = IndigoPrimary,
                        inactiveTrackColor = SurfaceOutline,
                    ),
                    modifier = Modifier.testTag("ambient_volume_slider"),
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Timer,
                            contentDescription = "Sleep timer",
                            tint = IndigoPeriwinkle,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Sleep Timer",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }
                    if (playback.isPlaying && playback.timerRemainingSeconds > 0) {
                        val mm = playback.timerRemainingSeconds / 60
                        val ss = playback.timerRemainingSeconds % 60
                        Text(
                            text = String.format(Locale.US, "%02d:%02d left", mm, ss),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = IndigoMist,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                val presets = listOf(0, 15, 30, 45, 60, 90)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { min ->
                        val selected = timerMinutes == min
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectTimer(min) },
                            label = { Text(if (min == 0) "Continuous" else "${min}m") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary,
                                selectedContainerColor = IndigoPrimary.copy(alpha = 0.4f),
                                selectedLabelColor = IndigoMist,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SurfaceOutline,
                                selectedBorderColor = IndigoPeriwinkle,
                            ),
                            modifier = Modifier.testTag("timer_chip_$min"),
                        )
                    }
                }
                if (playback.isPlaying) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { viewModel.stopAmbientAudio() },
                        modifier = Modifier.fillMaxWidth().testTag("stop_ambient_button"),
                        border = BorderStroke(1.dp, SurfaceOutline),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = null,
                            tint = IndigoMist,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Stop ${playback.activeSound?.title.orEmpty()}", color = IndigoMist)
                    }
                } else {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Fades out smoothly over the last 30 seconds of the timer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                    )
                }
            }
        }

        // Smart Alarm Card
        item {
            OledCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (settings.smartAlarmEnabled) IndigoPrimary.copy(alpha = 0.7f) else SurfaceOutline,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Alarm,
                            contentDescription = null,
                            tint = if (settings.smartAlarmEnabled) IndigoMist else TextTertiary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Smart Alarm",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Gentle wake window before target time",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                    Switch(
                        checked = settings.smartAlarmEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.updateSmartAlarm(
                                enabled = enabled,
                                hour = settings.alarmHour,
                                minute = settings.alarmMinute,
                                windowMinutes = settings.alarmWindowMinutes,
                            )
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = IndigoMist,
                            checkedTrackColor = IndigoPrimary,
                        ),
                        modifier = Modifier.testTag("smart_alarm_switch"),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alarm_time_picker_row")
                        .clickable { showTimePicker = true },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = SleepEngine.formatHourMinute(settings.alarmHour, settings.alarmMinute),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (settings.smartAlarmEnabled) TextPrimary else TextTertiary,
                            )
                            Text(
                                text = "Tap to adjust target wake time",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary,
                            )
                        }
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelLarge,
                            color = IndigoMist,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Smart Wake Window",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45).forEach { w ->
                        val selected = settings.alarmWindowMinutes == w
                        FilterChip(
                            selected = selected,
                            onClick = {
                                viewModel.updateSmartAlarm(
                                    enabled = settings.smartAlarmEnabled,
                                    hour = settings.alarmHour,
                                    minute = settings.alarmMinute,
                                    windowMinutes = w,
                                )
                            },
                            label = { Text("$w min") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SurfaceElevated,
                                labelColor = TextSecondary,
                                selectedContainerColor = IndigoPrimary.copy(alpha = 0.4f),
                                selectedLabelColor = IndigoMist,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SurfaceOutline,
                                selectedBorderColor = IndigoPeriwinkle,
                            ),
                            modifier = Modifier.testTag("alarm_window_$w"),
                        )
                    }
                }

                if (!viewModel.canScheduleExactAlarm()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Exact alarm permission recommended",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusWarn,
                        )
                        TextButton(
                            onClick = {
                                SmartAlarmScheduler.createExactAlarmSettingsIntent(context)?.let {
                                    context.startActivity(it)
                                }
                            }
                        ) {
                            Text("Allow", color = IndigoMist)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundTile(
    sound: AmbientSoundType,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val icon = when (sound) {
        AmbientSoundType.RAIN -> Icons.Default.WaterDrop
        AmbientSoundType.OCEAN -> Icons.Default.Waves
        AmbientSoundType.WHITE_NOISE -> Icons.Default.GraphicEq
        AmbientSoundType.SOFT_WIND -> Icons.Default.Air
    }
    val pulse by rememberInfiniteTransition(label = "soundPulse").animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "iconPulse",
    )

    Surface(
        modifier = modifier
            .height(142.dp)
            .testTag("sound_tile_${sound.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = if (isActive) IndigoContainer else SurfaceCard,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) IndigoPeriwinkle else SurfaceOutline,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .scale(if (isActive) pulse else 1f)
                        .clip(CircleShape)
                        .background(
                            if (isActive) {
                                Brush.radialGradient(listOf(IndigoPrimary, IndigoDeep))
                            } else {
                                Brush.radialGradient(listOf(SurfaceElevated, SurfaceElevated))
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = sound.title,
                        tint = if (isActive) Color.White else IndigoPeriwinkle,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Icon(
                    imageVector = if (isActive) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isActive) "Pause" else "Play",
                    tint = if (isActive) IndigoMist else TextTertiary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column {
                Text(
                    text = sound.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = if (isActive) "Playing offline" else sound.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) IndigoMist else TextTertiary,
                    maxLines = 2,
                )
            }
        }
    }
}
