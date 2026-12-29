package com.example.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.db.AudioEventEntity
import com.example.data.db.AudioEventType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

class SleepAudioMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var tickerJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var bedtimeMillis: Long = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoringAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                bedtimeMillis = intent?.getLongExtra(EXTRA_BEDTIME_MILLIS, System.currentTimeMillis())
                    ?: System.currentTimeMillis()
                val dndActive = intent?.getBooleanExtra(EXTRA_DND_ACTIVE, false) ?: false
                SleepSessionBus.start(bedtimeMillis, dndActive)
                createNotificationChannel()
                val notification = buildNotification()
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val fgsType = if (hasMicPermission() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                        } else {
                            0
                        }
                        if (fgsType != 0) {
                            startForeground(NOTIFICATION_ID, notification, fgsType)
                        } else {
                            startForeground(NOTIFICATION_ID, notification)
                        }
                    } else {
                        startForeground(NOTIFICATION_ID, notification)
                    }
                } catch (_: SecurityException) {
                    // Gracefully keep timer running if system rejects mic FGS start
                }
                startTicker()
                startAudioMonitoring()
            }
        }
        return START_STICKY
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            while (isActive) {
                val elapsed = ((System.currentTimeMillis() - bedtimeMillis) / 1000L).coerceAtLeast(0L)
                SleepSessionBus.updateTick(elapsed)
                delay(1000L)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAudioMonitoring() {
        monitorJob?.cancel()
        monitorJob = serviceScope.launch {
            if (!hasMicPermission()) {
                // Keep session live with quiet baseline if microphone permission isn't granted
                while (isActive) {
                    SleepSessionBus.updateAudioLevel(decibels = 28, normalizedAmplitude = 0.08f, micActive = false)
                    delay(500L)
                }
                return@launch
            }

            val sampleRate = SAMPLE_RATE
            val channelConfig = AudioFormat.CHANNEL_IN_MONO
            val encoding = AudioFormat.ENCODING_PCM_16BIT
            val minBuffer = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
            if (minBuffer <= 0) return@launch
            val bufferSize = maxOf(minBuffer * 2, sampleRate / 2)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    channelConfig,
                    encoding,
                    bufferSize,
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder?.release()
                while (isActive) {
                    SleepSessionBus.updateAudioLevel(decibels = 28, normalizedAmplitude = 0.08f, micActive = false)
                    delay(500L)
                }
                return@launch
            }

            audioRecord = recorder
            val buffer = ShortArray(CHUNK_SAMPLES)
            var inEvent = false
            var eventStartMillis = 0L
            var eventPeakDb = 0
            var eventZcrSum = 0.0
            var eventChunks = 0
            var quietChunks = 0
            var lastEventSavedMillis = 0L
            val clipBuffer = ByteArrayOutputStream()
            val maxClipBytes = sampleRate * 2 * MAX_CLIP_SECONDS

            try {
                recorder.startRecording()
                while (isActive) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read <= 0) {
                        delay(40L)
                        continue
                    }

                    // Compute RMS amplitude & zero-crossing rate
                    var sumSquares = 0.0
                    var zeroCrossings = 0
                    for (i in 0 until read) {
                        val s = buffer[i].toDouble()
                        sumSquares += s * s
                        if (i > 0 && ((buffer[i] >= 0 && buffer[i - 1] < 0) || (buffer[i] < 0 && buffer[i - 1] >= 0))) {
                            zeroCrossings++
                        }
                    }
                    val rms = sqrt(sumSquares / read)
                    val rawDb = if (rms > 1.0) 20.0 * log10(rms / 32767.0) + 92.0 else 22.0
                    val decibels = rawDb.toInt().coerceIn(22, 92)
                    val normalized = ((decibels - 24f) / 56f).coerceIn(0.05f, 1f)
                    val zcr = zeroCrossings.toDouble() / read.toDouble()

                    SleepSessionBus.updateAudioLevel(decibels, normalized, micActive = true)

                    val now = System.currentTimeMillis()
                    if (decibels >= EVENT_THRESHOLD_DB) {
                        if (!inEvent && now - lastEventSavedMillis > EVENT_COOLDOWN_MS) {
                            inEvent = true
                            eventStartMillis = now
                            eventPeakDb = decibels
                            eventZcrSum = zcr
                            eventChunks = 1
                            quietChunks = 0
                            clipBuffer.reset()
                        } else if (inEvent) {
                            eventPeakDb = maxOf(eventPeakDb, decibels)
                            eventZcrSum += zcr
                            eventChunks++
                            quietChunks = 0
                        }
                    } else if (inEvent) {
                        quietChunks++
                    }

                    if (inEvent && clipBuffer.size() < maxClipBytes) {
                        val pcmBytes = ByteArray(read * 2)
                        ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
                            .asShortBuffer()
                            .put(buffer, 0, read)
                        clipBuffer.write(pcmBytes, 0, minOf(pcmBytes.size, maxClipBytes - clipBuffer.size()))
                    }

                    val eventDuration = now - eventStartMillis
                    if (inEvent && (quietChunks >= QUIET_CHUNKS_TO_END || eventDuration >= MAX_CLIP_SECONDS * 1000L)) {
                        inEvent = false
                        if (eventDuration >= MIN_EVENT_DURATION_MS && eventChunks >= 2) {
                            val avgZcr = eventZcrSum / eventChunks
                            val classifiedType = classifySound(eventPeakDb, eventDuration, avgZcr)
                            val clipPath = saveWavClip(clipBuffer.toByteArray(), eventStartMillis, sampleRate)
                            SleepSessionBus.addAudioEvent(
                                AudioEventEntity(
                                    sessionId = 0L,
                                    timestampMillis = eventStartMillis,
                                    eventType = classifiedType.name,
                                    peakDecibels = eventPeakDb,
                                    durationMs = eventDuration,
                                    clipFilePath = clipPath,
                                )
                            )
                            lastEventSavedMillis = now
                        }
                        clipBuffer.reset()
                    }
                }
            } catch (_: Exception) {
                // Swallow unexpected audio hardware interruptions cleanly
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                if (audioRecord === recorder) audioRecord = null
            }
        }
    }

    private fun classifySound(peakDb: Int, durationMs: Long, avgZcr: Double): AudioEventType {
        return when {
            peakDb >= 70 && avgZcr < 0.16 && durationMs in 450L..2200L -> AudioEventType.COUGHING
            avgZcr < 0.11 && durationMs >= 1100L -> AudioEventType.SNORING
            avgZcr in 0.11..0.28 && durationMs >= 900L -> AudioEventType.SLEEP_TALKING
            else -> AudioEventType.AMBIENT_SPIKE
        }
    }

    private fun saveWavClip(pcmData: ByteArray, timestampMillis: Long, sampleRate: Int): String? {
        if (pcmData.size < sampleRate / 2) return null
        return runCatching {
            val dir = File(filesDir, CLIPS_DIR_NAME).apply { mkdirs() }
            val safeName = "clip_${timestampMillis.coerceAtLeast(0L)}.wav"
            val outFile = File(dir, safeName)
            FileOutputStream(outFile).use { fos ->
                writeWavHeader(fos, pcmData.size, sampleRate, channels = 1, bitsPerSample = 16)
                fos.write(pcmData)
            }
            outFile.absolutePath
        }.getOrNull()
    }

    private fun writeWavHeader(
        out: FileOutputStream,
        pcmDataSize: Int,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int,
    ) {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + pcmDataSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1.toShort()) // PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmDataSize)
        }
        out.write(header.array())
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun stopMonitoringAndSelf() {
        tickerJob?.cancel()
        monitorJob?.cancel()
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        monitorJob?.cancel()
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Sleep Monitoring",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Active overnight sleep timer and sound monitoring"
                setSound(null, null)
                enableVibration(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Sleep Monitor is active")
            .setContentText("Monitoring overnight sound events silently")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(contentPi)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.action.START_SLEEP_MONITOR"
        const val ACTION_STOP = "com.example.action.STOP_SLEEP_MONITOR"
        const val EXTRA_BEDTIME_MILLIS = "extra_bedtime_millis"
        const val EXTRA_DND_ACTIVE = "extra_dnd_active"
        const val CLIPS_DIR_NAME = "sleep_clips"
        private const val CHANNEL_ID = "sleep_monitor_tracking_channel"
        private const val NOTIFICATION_ID = 4101
        private const val SAMPLE_RATE = 16000
        private const val CHUNK_SAMPLES = 2048
        private const val EVENT_THRESHOLD_DB = 54
        private const val EVENT_COOLDOWN_MS = 10_000L
        private const val MIN_EVENT_DURATION_MS = 600L
        private const val QUIET_CHUNKS_TO_END = 6
        private const val MAX_CLIP_SECONDS = 8

        fun start(context: Context, bedtimeMillis: Long, dndActive: Boolean) {
            val intent = Intent(context, SleepAudioMonitorService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_BEDTIME_MILLIS, bedtimeMillis)
                putExtra(EXTRA_DND_ACTIVE, dndActive)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, SleepAudioMonitorService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
