package com.muzrc.screencopy.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import com.muzrc.screencopy.data.AppLanguage
import com.muzrc.screencopy.data.AppPreferences
import com.muzrc.screencopy.data.AppStrings
import com.muzrc.screencopy.data.AudioSourceMode
import com.muzrc.screencopy.data.ErrorLogger
import com.muzrc.screencopy.data.PreparedVideoOutput
import com.muzrc.screencopy.data.RecorderSettings
import com.muzrc.screencopy.data.RecordingRepository
import com.muzrc.screencopy.data.RecordingStatus
import com.muzrc.screencopy.data.StringsProvider
import com.muzrc.screencopy.data.localizedShortLabel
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

    private var activeLanguage: AppLanguage = AppLanguage.BM
    private var stopOnScreenOffEnabled: Boolean = false
    private var screenOffReceiverRegistered: Boolean = false
    private var activeAccumulatedMs = 0L
    private var lastResumeElapsedRealtime = 0L
    private var isPaused = false
    private var isStopping = false

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF && stopOnScreenOffEnabled && !isStopping) {
                ErrorLogger.logInfo(TAG, "Screen turned off -> stopping recording automatically.", applicationContext)
                handleStopRequest()
            }
        }
    }

    private fun strings(): AppStrings = StringsProvider.of(activeLanguage)

    override fun onCreate() {
        super.onCreate()
        ErrorLogger.init(applicationContext)
        preferences = AppPreferences(applicationContext)
        repository = RecordingRepository(applicationContext)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureNotificationChannels(strings())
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

    private fun registerScreenOffReceiverIfNeeded() {
        if (screenOffReceiverRegistered) return
        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF)
        runCatching {
            ContextCompat.registerReceiver(
                this,
                screenOffReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            screenOffReceiverRegistered = true
        }.onFailure {
            ErrorLogger.logError(TAG, "Failed to register ACTION_SCREEN_OFF receiver", it, applicationContext)
        }
    }

    private fun unregisterScreenOffReceiver() {
        if (!screenOffReceiverRegistered) return
        runCatching { unregisterReceiver(screenOffReceiver) }
        screenOffReceiverRegistered = false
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
            ErrorLogger.logError(TAG, "Missing MediaProjection resultCode or data intent.", null, applicationContext)
            RecordingStateHolder.setIdle(errorMessage = strings().recErrMissingData)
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
            activeLanguage = settings.language
            stopOnScreenOffEnabled = settings.stopOnScreenOff
            val s = strings()
            ensureNotificationChannels(s)

            // Naik taraf kepada Foreground Service SEBELUM memanggil getMediaProjection (wajib Android 14+)
            try {
                promoteForeground(
                    settings = settings,
                    notification = buildRecordingNotification(
                        title = s.recPreparingTitle,
                        text = s.recPreparingText,
                        showPauseResume = false
                    )
                )
            } catch (t: Throwable) {
                ErrorLogger.logError(TAG, "startForeground failed", t, applicationContext)
                RecordingStateHolder.setIdle(
                    errorMessage = s.recErrEngineFailedDetail("startForeground: ${t.javaClass.simpleName}")
                )
                stopSelf()
                return@launch
            }

            if (stopOnScreenOffEnabled) {
                registerScreenOffReceiverIfNeeded()
            }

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
                            title = s.recCountdownTitle(sec),
                            text = s.recCountdownText,
                            showPauseResume = false
                        )
                    )
                    delay(1000L)
                }
            }

            if (!isActive || isStopping) return@launch

            val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = try {
                projectionManager.getMediaProjection(resultCode, resultData)
            } catch (t: Throwable) {
                ErrorLogger.logError(TAG, "getMediaProjection threw exception", t, applicationContext)
                RecordingStateHolder.setIdle(
                    errorMessage = s.recErrEngineFailedDetail("getMediaProjection: ${t.javaClass.simpleName}")
                )
                unregisterScreenOffReceiver()
                stopForegroundAndSelf()
                return@launch
            }

            if (projection == null) {
                ErrorLogger.logError(TAG, "getMediaProjection returned null.", null, applicationContext)
                RecordingStateHolder.setIdle(errorMessage = s.recErrProjectionFailed)
                unregisterScreenOffReceiver()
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
                val detail = recorderEngine.lastErrorDetail
                RecordingStateHolder.setIdle(
                    errorMessage = if (!detail.isNullOrBlank()) {
                        s.recErrEngineFailedDetail(detail)
                    } else {
                        s.recErrEngineFailed
                    }
                )
                unregisterScreenOffReceiver()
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
        unregisterScreenOffReceiver()

        startJob?.cancel()
        startJob = null
        timerJob?.cancel()
        timerJob = null

        val recEngine = engine
        val output = currentOutput
        engine = null
        currentOutput = null

        if (recEngine == null) {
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
                ErrorLogger.logInfo(TAG, "Recording saved: ${output.displayName} (${finalDurationMs}ms)", applicationContext)
                RecordingStateHolder.setIdle(lastSavedName = output.displayName)
                RecordingStateHolder.notifyRecordingsChanged()
                showSavedNotification(output)
            } else {
                ErrorLogger.logError(TAG, "Recording finished with 0 written video frames.", null, applicationContext)
                RecordingStateHolder.setIdle(errorMessage = strings().recErrTooShort)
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
        val s = strings()
        val elapsedStr = formatDuration(currentElapsedMs())
        val statusText = if (isPaused) s.recLivePaused else s.recLiveRecording
        val audioMode = engine?.actualAudioMode ?: AudioSourceMode.NONE
        val audioLabel = audioMode.localizedShortLabel(activeLanguage)
        val notif = buildRecordingNotification(
            title = "$statusText • $elapsedStr",
            text = s.recLiveAudioPrefix(audioLabel),
            showPauseResume = true
        )
        notificationManager.notify(NOTIF_RECORDING_ID, notif)
    }

    private fun buildRecordingNotification(
        title: String,
        text: String,
        showPauseResume: Boolean
    ): Notification {
        val s = strings()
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
                if (isPaused) s.resume else s.pause,
                pauseResumePending
            )
        }

        builder.addAction(0, s.stop, stopPending)
        return builder.build()
    }

    private fun showSavedNotification(output: PreparedVideoOutput) {
        val s = strings()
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
            .setContentTitle(s.recSavedTitle)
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

    private fun ensureNotificationChannels(s: AppStrings) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val recChannel = NotificationChannel(
                CHANNEL_RECORDING,
                s.recChannelActiveName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = s.recChannelActiveDesc
                setShowBadge(false)
            }
            val savedChannel = NotificationChannel(
                CHANNEL_SAVED,
                s.recChannelSavedName,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = s.recChannelSavedDesc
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
        unregisterScreenOffReceiver()
        timerJob?.cancel()
        startJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
