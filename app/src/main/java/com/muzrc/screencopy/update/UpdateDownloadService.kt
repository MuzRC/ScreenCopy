package com.muzrc.screencopy.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.muzrc.screencopy.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class UpdateDownloadService : Service() {

    companion object {
        private const val TAG = "UpdateDownloadService"

        const val ACTION_START_DOWNLOAD = "com.muzrc.screencopy.action.UPDATE_DOWNLOAD_START"
        const val ACTION_CANCEL_DOWNLOAD = "com.muzrc.screencopy.action.UPDATE_DOWNLOAD_CANCEL"

        const val EXTRA_APK_URL = "extra_apk_url"
        const val EXTRA_VERSION_NAME = "extra_version_name"
        const val EXTRA_VERSION_CODE = "extra_version_code"
        const val EXTRA_EXPECTED_SIZE = "extra_expected_size"
        const val EXTRA_RELEASE_NOTES = "extra_release_notes"
        const val EXTRA_UPDATED_AT = "extra_updated_at"
        const val EXTRA_OPEN_SETTINGS = "extra_open_settings"

        private const val CHANNEL_UPDATE_PROGRESS = "screencopy_update_progress"
        private const val CHANNEL_UPDATE_READY = "screencopy_update_ready"
        private const val NOTIF_PROGRESS_ID = 2001
        private const val NOTIF_READY_ID = 2002

        fun startDownload(context: Context, info: UpdateInfo) {
            val intent = Intent(context, UpdateDownloadService::class.java).apply {
                action = ACTION_START_DOWNLOAD
                putExtra(EXTRA_APK_URL, info.apkUrl)
                putExtra(EXTRA_VERSION_NAME, info.versionName)
                putExtra(EXTRA_VERSION_CODE, info.versionCode)
                putExtra(EXTRA_EXPECTED_SIZE, info.sizeBytes)
                putExtra(EXTRA_RELEASE_NOTES, info.releaseNotes)
                putExtra(EXTRA_UPDATED_AT, info.updatedAt)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun cancelDownload(context: Context) {
            val intent = Intent(context, UpdateDownloadService::class.java).apply {
                action = ACTION_CANCEL_DOWNLOAD
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    private lateinit var notificationManager: NotificationManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var downloadJob: Job? = null
    @Volatile private var activeCall: Call? = null
    @Volatile private var cancelledByUser = false

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureNotificationChannels()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_DOWNLOAD -> handleCancel()
            ACTION_START_DOWNLOAD -> handleStart(intent)
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        if (downloadJob?.isActive == true) {
            Log.w(TAG, "Muat turun kemaskini sedang berjalan.")
            return
        }

        val apkUrl = intent.getStringExtra(EXTRA_APK_URL).orEmpty().trim()
        val versionName = intent.getStringExtra(EXTRA_VERSION_NAME).orEmpty().ifBlank { "baru" }
        val versionCode = intent.getIntExtra(EXTRA_VERSION_CODE, 0)
        val expectedSize = intent.getLongExtra(EXTRA_EXPECTED_SIZE, -1L)
        val releaseNotes = intent.getStringExtra(EXTRA_RELEASE_NOTES).orEmpty()
        val updatedAt = intent.getStringExtra(EXTRA_UPDATED_AT).orEmpty()

        if (apkUrl.isBlank()) {
            UpdateStateHolder.setError("Pautan muat turun APK tidak sah.")
            stopSelf()
            return
        }

        val info = UpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = apkUrl,
            sizeBytes = expectedSize,
            releaseNotes = releaseNotes,
            updatedAt = updatedAt
        )

        cancelledByUser = false
        promoteForeground(
            buildProgressNotification(
                versionName = versionName,
                percent = 0,
                downloadedBytes = 0L,
                totalBytes = expectedSize.coerceAtLeast(0L),
                indeterminate = expectedSize <= 0L
            )
        )

        UpdateStateHolder.setDownloading(
            info = info,
            downloadedBytes = 0L,
            totalBytes = expectedSize.coerceAtLeast(0L),
            progressPercent = 0,
            speedBytesPerSec = 0L
        )

        acquireWakeLock()

        downloadJob = serviceScope.launch {
            try {
                performDownload(info)
            } catch (_: CancellationException) {
                if (cancelledByUser) {
                    UpdateStateHolder.setCancelled()
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Muat turun APK gagal", t)
                ApkInstaller.getPartFile(applicationContext).delete()
                if (cancelledByUser) {
                    UpdateStateHolder.setCancelled()
                } else {
                    UpdateStateHolder.setError(
                        message = "Muat turun terganggu: ${t.localizedMessage ?: "Sila cuba lagi."}"
                    )
                }
            } finally {
                activeCall = null
                releaseWakeLock()
                stopForegroundAndSelf()
            }
        }
    }

    private fun handleCancel() {
        cancelledByUser = true
        activeCall?.cancel()
        downloadJob?.cancel()
        runCatching { ApkInstaller.getPartFile(applicationContext).delete() }
        UpdateStateHolder.setCancelled()
        releaseWakeLock()
        stopForegroundAndSelf()
    }

    private fun performDownload(info: UpdateInfo) {
        val partFile = ApkInstaller.getPartFile(applicationContext)
        val finalFile = ApkInstaller.getApkFile(applicationContext)

        if (partFile.exists()) partFile.delete()
        if (finalFile.exists()) finalFile.delete()

        val request = Request.Builder()
            .url(info.apkUrl)
            .header("User-Agent", "ScreenCopy-Android")
            .build()

        val call = okHttpClient.newCall(request)
        activeCall = call

        call.execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("Pelayan memulangkan kod HTTP ${response.code}")
            }

            val body = response.body ?: throw IllegalStateException("Kandungan muat turun kosong.")
            val serverLength = body.contentLength()
            val totalBytes = when {
                serverLength > 0L -> serverLength
                info.sizeBytes > 0L -> info.sizeBytes
                else -> 0L
            }

            var downloaded = 0L
            var lastNotifyTime = 0L
            var lastSpeedTime = SystemClock.elapsedRealtime()
            var lastSpeedBytes = 0L
            var currentSpeed = 0L

            val buffer = ByteArray(16 * 1024)

            body.byteStream().use { input ->
                FileOutputStream(partFile).use { output ->
                    while (serviceScope.isActive && !cancelledByUser) {
                        val read = input.read(buffer)
                        if (read == -1) break

                        output.write(buffer, 0, read)
                        downloaded += read

                        val now = SystemClock.elapsedRealtime()
                        val deltaMs = now - lastSpeedTime
                        if (deltaMs >= 700L) {
                            currentSpeed = ((downloaded - lastSpeedBytes) * 1000L) / deltaMs
                            lastSpeedTime = now
                            lastSpeedBytes = downloaded
                        }

                        if (now - lastNotifyTime >= 400L) {
                            lastNotifyTime = now
                            val percent = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                            } else {
                                0
                            }
                            UpdateStateHolder.setDownloading(
                                info = info,
                                downloadedBytes = downloaded,
                                totalBytes = totalBytes,
                                progressPercent = percent,
                                speedBytesPerSec = currentSpeed
                            )
                            notificationManager.notify(
                                NOTIF_PROGRESS_ID,
                                buildProgressNotification(
                                    versionName = info.versionName,
                                    percent = percent,
                                    downloadedBytes = downloaded,
                                    totalBytes = totalBytes,
                                    indeterminate = totalBytes <= 0L
                                )
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (cancelledByUser || !serviceScope.isActive) {
                partFile.delete()
                throw CancellationException("Dibatalkan oleh pengguna")
            }

            if (serverLength > 0L && downloaded != serverLength) {
                partFile.delete()
                throw IllegalStateException("Muat turun tidak lengkap ($downloaded / $serverLength bait).")
            }

            if (downloaded <= 0L) {
                partFile.delete()
                throw IllegalStateException("Fail APK yang dimuat turun kosong.")
            }

            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            val verified = ApkInstaller.verifyApk(applicationContext, finalFile)
            if (verified == null) {
                finalFile.delete()
                throw IllegalStateException("Semakan integriti gagal: fail APK rosak atau bukan untuk ScreenCopy.")
            }

            UpdateStateHolder.setReadyToInstall(
                apkPath = finalFile.absolutePath,
                versionName = verified.versionName.ifBlank { info.versionName },
                versionCode = verified.versionCode.toInt(),
                totalBytes = verified.sizeBytes,
                info = info
            )

            showReadyNotification(verified.versionName.ifBlank { info.versionName })
        }
    }

    private fun promoteForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIF_PROGRESS_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIF_PROGRESS_ID, notification)
        }
    }

    private fun buildProgressNotification(
        versionName: String,
        percent: Int,
        downloadedBytes: Long,
        totalBytes: Long,
        indeterminate: Boolean
    ): Notification {
        val openPending = createOpenSettingsPendingIntent(30)

        val cancelIntent = Intent(this, UpdateDownloadService::class.java).apply {
            action = ACTION_CANCEL_DOWNLOAD
        }
        val cancelPending = PendingIntent.getService(
            this,
            31,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val detail = if (totalBytes > 0L) {
            "${formatMb(downloadedBytes)} / ${formatMb(totalBytes)} ($percent%)"
        } else {
            "${formatMb(downloadedBytes)} dimuat turun..."
        }

        return NotificationCompat.Builder(this, CHANNEL_UPDATE_PROGRESS)
            .setSmallIcon(R.drawable.ic_notif_download)
            .setContentTitle("Memuat turun ScreenCopy v$versionName")
            .setContentText(detail)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setProgress(100, percent, indeterminate)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .apply { if (openPending != null) setContentIntent(openPending) }
            .addAction(0, "Batal", cancelPending)
            .build()
    }

    private fun showReadyNotification(versionName: String) {
        val openPending = createOpenSettingsPendingIntent(32)
        val notif = NotificationCompat.Builder(this, CHANNEL_UPDATE_READY)
            .setSmallIcon(R.drawable.ic_notif_download)
            .setContentTitle("Kemaskini v$versionName sedia")
            .setContentText("Tekan untuk buka Settings dan pasang APK.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .apply { if (openPending != null) setContentIntent(openPending) }
            .build()

        notificationManager.notify(NOTIF_READY_ID, notif)
    }

    private fun createOpenSettingsPendingIntent(requestCode: Int): PendingIntent? {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(EXTRA_OPEN_SETTINGS, true)
        } ?: return null

        return PendingIntent.getActivity(
            this,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun acquireWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            val lock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ScreenCopy:UpdateDownloadLock")
            lock.setReferenceCounted(false)
            lock.acquire(20 * 60 * 1000L)
            wakeLock = lock
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
            wakeLock = null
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
            val progressChannel = NotificationChannel(
                CHANNEL_UPDATE_PROGRESS,
                "Muat Turun Kemaskini",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Menunjukkan kemajuan muat turun APK kemaskini di latar belakang."
                setShowBadge(false)
            }
            val readyChannel = NotificationChannel(
                CHANNEL_UPDATE_READY,
                "Kemaskini Sedia Dipasang",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Makluman apabila fail APK kemaskini selesai dimuat turun."
            }
            notificationManager.createNotificationChannel(progressChannel)
            notificationManager.createNotificationChannel(readyChannel)
        }
    }

    private fun formatMb(bytes: Long): String {
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format("%.1f MB", mb)
    }

    override fun onDestroy() {
        cancelledByUser = true
        activeCall?.cancel()
        downloadJob?.cancel()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }
}
