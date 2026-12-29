package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.example.service.SleepAudioMonitorService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

class AudioClipPlayer(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private val _playingEventId = MutableStateFlow<Long?>(null)
    val playingEventId: StateFlow<Long?> = _playingEventId.asStateFlow()

    fun toggleClip(eventId: Long, clipPath: String?) {
        if (_playingEventId.value == eventId) {
            stop()
            return
        }
        stop()
        if (clipPath.isNullOrBlank()) return

        // Confinement check: only play files inside private sleep_clips directory
        val allowedDir = File(context.filesDir, SleepAudioMonitorService.CLIPS_DIR_NAME).canonicalFile
        val targetFile = File(clipPath).canonicalFile
        val isConfined = targetFile.path.startsWith(allowedDir.path + File.separator)
        if (!isConfined || !targetFile.exists() || !targetFile.isFile) return

        runCatching {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(targetFile.absolutePath)
                setOnCompletionListener { stop() }
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
            _playingEventId.value = eventId
        }.onFailure {
            stop()
        }
    }

    fun stop() {
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        _playingEventId.value = null
    }
}
