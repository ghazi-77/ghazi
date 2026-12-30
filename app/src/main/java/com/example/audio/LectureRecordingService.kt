package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.LectureMindApp
import com.example.MainActivity
import com.example.R
import com.example.data.local.RecordingSessionEntity
import com.example.domain.model.RecordingState
import com.example.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class LiveRecordingStatus(
    val state: RecordingState = RecordingState.IDLE,
    val lectureId: String? = null,
    val title: String = "",
    val courseName: String = "",
    val lecturerName: String? = null,
    val audioFilePath: String? = null,
    val elapsedMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val amplitude: Float = 0f,
    val errorMessage: String? = null,
    val lastSavedLectureId: String? = null
)

class LectureRecordingService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recorder: MediaRecorder? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var tickerJob: Job? = null

    private var currentFile: File? = null
    private var currentLectureId: String? = null
    private var currentTitle: String = ""
    private var currentCourse: String = ""
    private var currentLecturer: String? = null
    private var startedAtEpochMs: Long = 0L
    private var accumulatedMs: Long = 0L
    private var resumeClockMs: Long = 0L
    private var isPaused: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val title = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "محاضرة جديدة" }
                val course = intent.getStringExtra(EXTRA_COURSE).orEmpty().ifBlank { "عام" }
                val lecturer = intent.getStringExtra(EXTRA_LECTURER)?.takeIf { it.isNotBlank() }
                startRecording(title, course, lecturer)
            }
            ACTION_PAUSE -> pauseRecording()
            ACTION_RESUME -> resumeRecording()
            ACTION_STOP -> stopAndSaveRecording()
            ACTION_DISCARD -> discardRecording()
        }
        return START_STICKY
    }

    private fun startRecording(title: String, course: String, lecturer: String?) {
        if (recorder != null) return

        val app = application as LectureMindApp
        val availableBytes = runCatching {
            val stat = StatFs(app.filesDir.absolutePath)
            stat.availableBlocksLong * stat.blockSizeLong
        }.getOrDefault(Long.MAX_VALUE)

        if (availableBytes < MIN_FREE_SPACE_BYTES) {
            _status.value = LiveRecordingStatus(
                state = RecordingState.IDLE,
                errorMessage = "مساحة التخزين غير كافية لبدء التسجيل (يلزم 20MB على الأقل)."
            )
            stopSelf()
            return
        }

        val lectureId = UUID.randomUUID().toString()
        val safeName = Formatters.sanitizeFileName(title, lectureId.take(8))
        val targetFile = File(app.container.lectureRepository.recordingsDir, "${safeName}_${lectureId.take(6)}.m4a")

        currentLectureId = lectureId
        currentTitle = title
        currentCourse = course
        currentLecturer = lecturer
        currentFile = targetFile
        startedAtEpochMs = System.currentTimeMillis()
        accumulatedMs = 0L
        resumeClockMs = SystemClock.elapsedRealtime()
        isPaused = false

        val notification = buildNotification(title, RecordingState.RECORDING, 0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        acquireWakeLock()

        try {
            val mr = createMediaRecorder()
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(16_000)
            mr.setAudioChannels(1)
            mr.setAudioEncodingBitRate(64_000)
            mr.setOutputFile(targetFile.absolutePath)
            mr.setOnErrorListener { _, what, extra ->
                Log.e(TAG, "MediaRecorder error what=$what extra=$extra")
                handleInterruption("حدث انقطاع في مسجل الصوت ($what).")
            }
            mr.prepare()
            mr.start()
            recorder = mr

            _status.value = LiveRecordingStatus(
                state = RecordingState.RECORDING,
                lectureId = lectureId,
                title = title,
                courseName = course,
                lecturerName = lecturer,
                audioFilePath = targetFile.absolutePath
            )
            persistSessionHeartbeat(RecordingState.RECORDING, 0L)
            startTicker()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaRecorder", e)
            releaseRecorderAndLock()
            _status.value = LiveRecordingStatus(
                state = RecordingState.IDLE,
                errorMessage = e.localizedMessage ?: "تعذّر تشغيل الميكروفون."
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun pauseRecording() {
        val mr = recorder ?: return
        if (isPaused) return
        try {
            mr.pause()
            accumulatedMs += SystemClock.elapsedRealtime() - resumeClockMs
            isPaused = true
            _status.value = _status.value.copy(
                state = RecordingState.PAUSED,
                elapsedMs = accumulatedMs,
                amplitude = 0f,
                fileSizeBytes = currentFile?.length() ?: 0L
            )
            updateNotification(currentTitle, RecordingState.PAUSED, accumulatedMs)
            persistSessionHeartbeat(RecordingState.PAUSED, accumulatedMs)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to pause recording", e)
        }
    }

    private fun resumeRecording() {
        val mr = recorder ?: return
        if (!isPaused) return
        try {
            mr.resume()
            resumeClockMs = SystemClock.elapsedRealtime()
            isPaused = false
            _status.value = _status.value.copy(state = RecordingState.RECORDING)
            updateNotification(currentTitle, RecordingState.RECORDING, accumulatedMs)
            persistSessionHeartbeat(RecordingState.RECORDING, accumulatedMs)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to resume recording", e)
        }
    }

    private fun stopAndSaveRecording() {
        val totalElapsed = currentElapsedMs()
        val file = currentFile
        val lectureId = currentLectureId
        val title = currentTitle
        val course = currentCourse
        val lecturer = currentLecturer
        val startedAt = startedAtEpochMs

        tickerJob?.cancel()
        runCatching { recorder?.stop() }.onFailure { Log.w(TAG, "stop() warning", it) }
        releaseRecorderAndLock()

        serviceScope.launch {
            val app = application as LectureMindApp
            var savedId: String? = null
            if (file != null && file.exists() && file.length() > 0L) {
                val saved = app.container.lectureRepository.createLectureFromRecording(
                    id = lectureId ?: UUID.randomUUID().toString(),
                    title = title,
                    courseName = course,
                    lecturerName = lecturer,
                    audioFile = file,
                    durationMs = totalElapsed,
                    createdAtEpochMs = startedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                )
                savedId = saved.id
            }
            app.container.lectureRepository.clearRecordingSession()
            _status.value = LiveRecordingStatus(
                state = RecordingState.IDLE,
                lastSavedLectureId = savedId
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun discardRecording() {
        val file = currentFile
        tickerJob?.cancel()
        runCatching { recorder?.stop() }
        releaseRecorderAndLock()
        serviceScope.launch {
            file?.takeIf { it.exists() }?.delete()
            val app = application as LectureMindApp
            app.container.lectureRepository.clearRecordingSession()
            _status.value = LiveRecordingStatus(state = RecordingState.IDLE)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun handleInterruption(reason: String) {
        val elapsed = currentElapsedMs()
        tickerJob?.cancel()
        releaseRecorderAndLock()
        persistSessionHeartbeat(RecordingState.INTERRUPTED, elapsed)
        _status.value = _status.value.copy(
            state = RecordingState.INTERRUPTED,
            elapsedMs = elapsed,
            errorMessage = reason
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = serviceScope.launch {
            var tick = 0
            while (isActive) {
                delay(250L)
                tick++
                if (!isPaused) {
                    val elapsed = currentElapsedMs()
                    val amp = runCatching { (recorder?.maxAmplitude ?: 0) / 32767f }.getOrDefault(0f)
                    val size = currentFile?.length() ?: 0L
                    _status.value = _status.value.copy(
                        elapsedMs = elapsed,
                        fileSizeBytes = size,
                        amplitude = amp.coerceIn(0f, 1f)
                    )
                    if (tick % 4 == 0) {
                        updateNotification(currentTitle, RecordingState.RECORDING, elapsed)
                        val freeSpace = runCatching {
                            val stat = StatFs(filesDir.absolutePath)
                            stat.availableBlocksLong * stat.blockSizeLong
                        }.getOrDefault(Long.MAX_VALUE)
                        if (freeSpace < CRITICAL_FREE_SPACE_BYTES) {
                            handleInterruption("تم حفظ التسجيل مؤقتاً بسبب امتلاء مساحة التخزين.")
                            break
                        }
                    }
                    if (tick % 16 == 0) {
                        persistSessionHeartbeat(RecordingState.RECORDING, elapsed)
                    }
                }
            }
        }
    }

    private fun currentElapsedMs(): Long =
        if (isPaused) accumulatedMs else accumulatedMs + (SystemClock.elapsedRealtime() - resumeClockMs)

    private fun persistSessionHeartbeat(state: RecordingState, elapsedMs: Long) {
        val app = application as LectureMindApp
        serviceScope.launch {
            app.container.lectureRepository.saveRecordingSession(
                RecordingSessionEntity(
                    lectureId = currentLectureId,
                    title = currentTitle,
                    courseName = currentCourse,
                    lecturerName = currentLecturer,
                    audioFilePath = currentFile?.absolutePath,
                    state = state.name,
                    startedAtEpochMs = startedAtEpochMs,
                    accumulatedDurationMs = elapsedMs,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
        }
    }

    private fun createMediaRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

    private fun acquireWakeLock() {
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LectureMind::RecordingWakeLock")
            .apply { acquire(4 * 60 * 60 * 1000L) }
    }

    private fun releaseRecorderAndLock() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun buildNotification(title: String, state: RecordingState, elapsedMs: Long): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val pauseOrResumeIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, LectureRecordingService::class.java).setAction(
                if (state == RecordingState.PAUSED) ACTION_RESUME else ACTION_PAUSE
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, LectureRecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusLabel = if (state == RecordingState.PAUSED) {
            "متوقف مؤقتاً • ${Formatters.formatDuration(elapsedMs)}"
        } else {
            "جارٍ التسجيل محلياً • ${Formatters.formatDuration(elapsedMs)}"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(statusLabel)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent)
            .addAction(
                0,
                if (state == RecordingState.PAUSED) "استئناف" else "إيقاف مؤقت",
                pauseOrResumeIntent
            )
            .addAction(0, "حفظ وإنهاء", stopIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(title: String, state: RecordingState, elapsedMs: Long) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(title, state, elapsedMs))
    }

    override fun onDestroy() {
        tickerJob?.cancel()
        releaseRecorderAndLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "RecordingService"
        const val CHANNEL_ID = "lecturemind_recording_channel"
        private const val NOTIFICATION_ID = 2041

        private const val MIN_FREE_SPACE_BYTES = 20L * 1024L * 1024L
        private const val CRITICAL_FREE_SPACE_BYTES = 10L * 1024L * 1024L

        const val ACTION_START = "com.example.action.RECORD_START"
        const val ACTION_PAUSE = "com.example.action.RECORD_PAUSE"
        const val ACTION_RESUME = "com.example.action.RECORD_RESUME"
        const val ACTION_STOP = "com.example.action.RECORD_STOP"
        const val ACTION_DISCARD = "com.example.action.RECORD_DISCARD"

        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_COURSE = "extra_course"
        const val EXTRA_LECTURER = "extra_lecturer"

        private val _status = MutableStateFlow(LiveRecordingStatus())
        val status: StateFlow<LiveRecordingStatus> = _status.asStateFlow()

        fun clearLastSaved() {
            _status.value = _status.value.copy(lastSavedLectureId = null, errorMessage = null)
        }

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = context.getSystemService(NotificationManager::class.java)
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "تسجيل المحاضرات",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "إشعار دائم أثناء تسجيل المحاضرة في الخلفية"
                    setSound(null, null)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }
}
