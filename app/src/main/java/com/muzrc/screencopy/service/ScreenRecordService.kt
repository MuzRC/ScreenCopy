package com.muzrc.screencopy.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.muzrc.screencopy.R
import com.muzrc.screencopy.data.AppPreferences
import com.muzrc.screencopy.data.AudioSourceMode
import com.muzrc.screencopy.data.PreparedVideoOutput
import com.muzrc.screencopy.data.RecorderSettings
import com.muzrc.screencopy.data.RecordingRepository
import com.muzrc.screencopy.data.RecordingStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScreenRecordService : Service() {

    companion object {
        private const val TAG = "ScreenRecordService"

        const val ACTION_START = "com.muzrc.screencopy.action.RECORD_START"
        const val ACTION_PAUSE_RESUME = "com.muzrc.screencopy.action.RECORD_PAUSE_RESUME"
        const val ACTION_STOP = "com.muzrc.screencopy.action.RECORD_STOP"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_FROM_APP = "extra_from_app"

        private const val CHANNEL_RECORDING = "screencopy_recording_channel"
        private const val CHANNEL_SAVED = "screencopy_saved_channel"
        private const val NOTIF_RECORDING_ID = 1001
        private const val NOTIF_SAVED_ID = 1002

        fun createStartIntent(
            context: Context,
            resultCode: Int,
            data: Intent,
            fromApp: Boolean
        ): Intent {
            return Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
                putExtra(EXTRA_FROM_APP, fromApp)
            }
        }

        fun sendPauseResume(context: Context) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_PAUSE_RESUME
            }
            context.startService(intent)
        }

        fun sendStop(context: Context) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var preferences: AppPreferences
    private lateinit var repository: RecordingRepository
    private lateinit var notificationManager: NotificationManager

    private var engine: ScreenRecorderEngine? = null
    private var currentOutput: PreparedVideoOutput? = null
    private var startJob: Job? = null
    private var timerJob: Job? = null

    private var activeAccumulatedMs = 0L
    private var lastResumeElapsedRealtime = 0L
    private var isPaused = false
    private var isStopping = false

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(applicationContext)
        repository = RecordingRepository(applicationContext)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureNotificationChannels()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStartRequest(intent)
            ACTION_PAUSE_RESUME -> handlePauseResume()
            ACTION_STOP -> handleStopRequest()
        }
        return START_NOT_STICKY
    }

    private fun handleStartRequest(intent: Intent) {
        val currentStatus = RecordingStateHolder.state.value.status
        if (currentStatus != RecordingStatus.IDLE) {
            Log.w(TAG, "Rakaman sudah aktif, abaikan arahan mula berganda.")
            return
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Int.MIN_VALUE)
        val resultData = IntentCompat.getParcelableExtra(intent, EXTRA_RESULT_DATA, Intent::class.java)
        val fromApp = intent.getBooleanExtra(EXTRA_FROM_APP, false)

        if (resultCode == Int.MIN_VALUE || resultData == null) {
            RecordingStateHolder.setIdle(errorMessage = "Data izin rakaman skrin tidak lengkap.")
            stopSelf()
            return
        }

        isStopping = false
        isPaused = false
        activeAccumulatedMs = 0L
        lastResumeElapsedRealtime = 0L

        startJob?.cancel()
        startJob = serviceScope.launch {
            val settings = preferences.getSnapshot()

            // Naik taraf kepada Foreground Service SEBELUM memanggil getMediaProjection (wajib Android 14+)
            promoteForeground(
                settings = settings,
                notification = buildRecordingNotification(
                    title = "Menyediakan rakaman...",
                    text = "Sila tunggu sebentar",
                    showPauseResume = false
                )
            )

            if (fromApp && settings.autoMinimize) {
                minimizeAppToHome()
            }

            val countdownSecs = settings.countdown.seconds
            if (countdownSecs > 0) {
                for (sec in countdownSecs downTo 1) {
                    if (!isActive || isStopping) return@launch
                    RecordingStateHolder.setCountdown(sec, settings.audioMode)
                    notificationManager.notify(
                        NOTIF_RECORDING_ID,
                        buildRecordingNotification(
                            title = "Rakaman bermula dalam $sec...",
                            text = "Tekan Berhenti untuk batal",
                            showPauseResume = false
                        )
                    )
                    delay(1000L)
                }
            }

            if (!isActive || isStopping) return@launch

            val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = runCatching {
                projectionManager.getMediaProjection(resultCode, resultData)
            }.getOrNull()

            if (projection == null) {
                RecordingStateHolder.setIdle(errorMessage = "Gagal memulakan sesi MediaProjection.")
                stopForegroundAndSelf()
                return@launch
            }

            val output = withContext(Dispatchers.IO) {
                repository.prepareNewVideoOutput()
            }
            currentOutput = output

            val recorderEngine = ScreenRecorderEngine(
                context = applicationContext,
                mediaProjection = projection,
                settings = settings,
                output = output,
                onExternalStop = {
                    serviceScope.launch { handleStopRequest() }
                }
            )

            val started = withContext(Dispatchers.IO) {
                recorderEngine.start()
            }

            if (!started) {
                withContext(Dispatchers.IO) {
                    repository.finalizeVideoOutput(output, 0L, success = false)
                }
                currentOutput = null
                RecordingStateHolder.setIdle(errorMessage = "Enjin rakaman gagal dimulakan pada peranti ini.")
                stopForegroundAndSelf()
                return@launch
            }

            engine = recorderEngine
            lastResumeElapsedRealtime = SystemClock.elapsedRealtime()
            RecordingStateHolder.setRecording(recorderEngine.actualAudioMode)

            startTimerLoop()
        }
    }

    private fun handlePauseResume() {
        val recEngine = engine ?: return
        if (isStopping) return

        val now = SystemClock.elapsedRealtime()
        if (!isPaused) {
            isPaused = true
            if (lastResumeElapsedRealtime > 0L) {
                activeAccumulatedMs += (now - lastResumeElapsedRealtime)
                lastResumeElapsedRealtime = 0L
            }
            recEngine.setPaused(true)
            RecordingStateHolder.setPaused(true)
        } else {
            isPaused = false
            lastResumeElapsedRealtime = now
            recEngine.setPaused(false)
            RecordingStateHolder.setPaused(false)
        }
        updateLiveNotification()
    }

    private fun handleStopRequest() {
        if (isStopping) return
        isStopping = true

        startJob?.cancel()
        startJob = null
        timerJob?.cancel()
        timerJob = null

        val recEngine = engine
        val output = currentOutput
        engine = null
        currentOutput = null

        if (recEngine == null) {
            // Dibatalkan semasa kiraan detik
            if (output != null) {
                serviceScope.launch(Dispatchers.IO) {
                    repository.finalizeVideoOutput(output, 0L, success = false)
                }
            }
            RecordingStateHolder.setIdle()
            stopForegroundAndSelf()
            return
        }

        RecordingStateHolder.setStopping()
        val finalDurationMs = currentElapsedMs()

        serviceScope.launch {
            val savedOk = withContext(Dispatchers.IO) {
                val hasMedia = recEngine.stopAndRelease()
                if (output != null) {
                    repository.finalizeVideoOutput(output, finalDurationMs, success = hasMedia)
                }
                hasMedia
            }

            if (savedOk && output != null) {
                RecordingStateHolder.setIdle(lastSavedName = output.displayName)
                RecordingStateHolder.notifyRecordingsChanged()
                showSavedNotification(output)
            } else {
                RecordingStateHolder.setIdle(
                    errorMessage = "Rakaman terlalu pendek atau tiada bingkai video sempat disimpan."
                )
            }

            stopForegroundAndSelf()
        }
    }

    private fun startTimerLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            while (isActive && !isStopping) {
                val elapsed = currentElapsedMs()
                val bytes = engine?.getEstimatedBytesWritten() ?: 0L
                RecordingStateHolder.updateMetrics(elapsed, bytes)
                updateLiveNotification()
                delay(500L)
            }
        }
    }

    private fun currentElapsedMs(): Long {
        return if (!isPaused && lastResumeElapsedRealtime > 0L) {
            activeAccumulatedMs + (SystemClock.elapsedRealtime() - lastResumeElapsedRealtime)
        } else {
            activeAccumulatedMs
        }
    }

    private fun promoteForeground(settings: RecorderSettings, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val hasMicPerm = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED

            val needsMicType = settings.audioMode != AudioSourceMode.NONE && hasMicPerm
            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && needsMicType) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            }
            startForeground(NOTIF_RECORDING_ID, notification, serviceType)
        } else {
            startForeground(NOTIF_RECORDING_ID, notification)
        }
    }

    private fun updateLiveNotification() {
        val elapsedStr = formatDuration(currentElapsedMs())
        val statusText = if (isPaused) "Dijeda" else "Sedang Merakam"
        val audioLabel = engine?.actualAudioMode?.shortLabel ?: "Senyap"
        val notif = buildRecordingNotification(
            title = "$statusText • $elapsedStr",
            text = "Audio: $audioLabel",
            showPauseResume = true
        )
        notificationManager.notify(NOTIF_RECORDING_ID, notif)
    }

    private fun buildRecordingNotification(
        title: String,
        text: String,
        showPauseResume: Boolean
    ): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val contentPending = if (launchIntent != null) {
            PendingIntent.getActivity(
                this,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else null

        val stopIntent = Intent(this, ScreenRecordService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_RECORDING)
            .setSmallIcon(R.drawable.ic_notif_record)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)

        if (contentPending != null) {
            builder.setContentIntent(contentPending)
        }

        if (showPauseResume) {
            val pauseResumeIntent = Intent(this, ScreenRecordService::class.java).apply {
                action = ACTION_PAUSE_RESUME
            }
            val pauseResumePending = PendingIntent.getService(
                this,
                2,
                pauseResumeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                if (isPaused) "Sambung" else "Jeda",
                pauseResumePending
            )
        }

        builder.addAction(0, "Berhenti", stopPending)
        return builder.build()
    }

    private fun showSavedNotification(output: PreparedVideoOutput) {
        val openIntent = if (output.mediaStoreUri != null) {
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(output.mediaStoreUri, "video/mp4")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            packageManager.getLaunchIntentForPackage(packageName)
        }

        val pending = if (openIntent != null) {
            PendingIntent.getActivity(
                this,
                10,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else null

        val notif = NotificationCompat.Builder(this, CHANNEL_SAVED)
            .setSmallIcon(R.drawable.ic_notif_record)
            .setContentTitle("Rakaman disimpan")
            .setContentText(output.displayName)
            .setAutoCancel(true)
            .apply { if (pending != null) setContentIntent(pending) }
            .build()

        notificationManager.notify(NOTIF_SAVED_ID, notif)
    }

    private fun minimizeAppToHome() {
        runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(homeIntent)
        }
    }

    private fun stopForegroundAndSelf() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val recChannel = NotificationChannel(
                CHANNEL_RECORDING,
                "Rakaman Skrin Aktif",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Kawalan dan pemasa semasa rakaman skrin berjalan."
                setShowBadge(false)
            }
            val savedChannel = NotificationChannel(
                CHANNEL_SAVED,
                "Rakaman Disimpan",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Makluman apabila fail video selesai disimpan ke Galeri."
            }
            notificationManager.createNotificationChannel(recChannel)
            notificationManager.createNotificationChannel(savedChannel)
        }
    }

    private fun formatDuration(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0L) {
            String.format("%02d:%02d:%02d", hours, mins, secs)
        } else {
            String.format("%02d:%02d", mins, secs)
        }
    }

    override fun onDestroy() {
        timerJob?.cancel()
        startJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
