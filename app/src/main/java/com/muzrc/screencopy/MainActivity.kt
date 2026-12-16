package com.muzrc.screencopy

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.muzrc.screencopy.data.AppStrings
import com.muzrc.screencopy.data.AudioSourceMode
import com.muzrc.screencopy.data.CountdownOption
import com.muzrc.screencopy.data.RecordingItem
import com.muzrc.screencopy.data.StringsProvider
import com.muzrc.screencopy.data.localizedShortLabel
import com.muzrc.screencopy.service.FloatingControlService
import com.muzrc.screencopy.service.ScreenRecordService
import com.muzrc.screencopy.ui.HomeScreen
import com.muzrc.screencopy.ui.MainViewModel
import com.muzrc.screencopy.ui.SettingsScreen
import com.muzrc.screencopy.ui.theme.ScreenCopyTheme
import com.muzrc.screencopy.update.ApkInstaller
import com.muzrc.screencopy.update.UpdateDownloadService
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private var showSettingsScreen by mutableStateOf(false)
    private var pendingStartRecordAfterMic by mutableStateOf(false)
    private var pendingAudioModeAfterMic by mutableStateOf<AudioSourceMode?>(null)
    private var pendingEnableFloatingAfterOverlay by mutableStateOf(false)
    private var pendingInstallAfterPermission by mutableStateOf(false)

    private fun currentStrings(): AppStrings = StringsProvider.of(viewModel.settings.value.language)

    private val notificationPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    private val micPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshPermissions()

        pendingAudioModeAfterMic?.let { targetMode ->
            pendingAudioModeAfterMic = null
            if (granted) {
                viewModel.setAudioMode(targetMode)
            } else {
                val lang = viewModel.settings.value.language
                Toast.makeText(
                    this,
                    currentStrings().toastMicRequired(targetMode.localizedShortLabel(lang)),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        if (pendingStartRecordAfterMic) {
            pendingStartRecordAfterMic = false
            launchMediaProjectionPrompt()
        }
    }

    private val mediaProjectionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = ScreenRecordService.createStartIntent(
                context = applicationContext,
                resultCode = result.resultCode,
                data = result.data!!,
                fromApp = true
            )
            ContextCompat.startForegroundService(applicationContext, serviceIntent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        handleNavigationIntent(intent)
        requestNotificationPermissionOnStartupIfNeeded()

        setContent {
            ScreenCopyTheme {
                val settings by viewModel.settings.collectAsState()
                val recordingState by viewModel.recordingState.collectAsState()
                val isFloatingActive by viewModel.isFloatingActive.collectAsState()
                val recordings by viewModel.recordings.collectAsState()
                val isLoadingRecordings by viewModel.isLoadingRecordings.collectAsState()
                val permissions by viewModel.permissions.collectAsState()
                val updateState by viewModel.updateState.collectAsState()
                val errorLogText by viewModel.errorLogText.collectAsState()
                val errorLogCount by viewModel.errorLogCount.collectAsState()

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            onActivityResumedChecks()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                if (showSettingsScreen) {
                    BackHandler { showSettingsScreen = false }
                    SettingsScreen(
                        settings = settings,
                        permissions = permissions,
                        updateState = updateState,
                        errorLogText = errorLogText,
                        errorLogCount = errorLogCount,
                        onBack = { showSettingsScreen = false },
                        onSetLanguage = viewModel::setLanguage,
                        onSetResolution = viewModel::setResolution,
                        onSetFrameRate = viewModel::setFrameRate,
                        onSetBitrate = viewModel::setBitrate,
                        onSetOrientation = viewModel::setOrientation,
                        onSetAudioMode = ::handleSelectAudioMode,
                        onSetCountdown = viewModel::setCountdown,
                        onSetAutoMinimize = viewModel::setAutoMinimize,
                        onToggleFloatingButton = ::handleToggleFloating,
                        onSetHideFloatingWhileRecording = viewModel::setHideFloatingWhileRecording,
                        onSetInvisibleDoubleTapStop = viewModel::setInvisibleDoubleTapStop,
                        onSetStopOnScreenOff = viewModel::setStopOnScreenOff,
                        onRequestNotificationPermission = ::requestNotificationPermission,
                        onRequestMicPermission = {
                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        onRequestOverlayPermission = { openOverlayPermissionSettings(enableAfter = false) },
                        onRequestInstallPermission = { openInstallPermissionSettings(installAfter = false) },
                        onCopyErrorLog = ::copyErrorLogToClipboard,
                        onClearErrorLog = {
                            viewModel.clearErrorLog()
                            Toast.makeText(this, currentStrings().toastLogCleared, Toast.LENGTH_SHORT).show()
                        },
                        onCheckUpdate = viewModel::checkForUpdate,
                        onStartUpdateDownload = viewModel::startUpdateDownload,
                        onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                        onInstallUpdateApk = ::handleInstallDownloadedApk,
                        onDeleteDownloadedApk = viewModel::deleteDownloadedApkAndReset
                    )
                } else {
                    HomeScreen(
                        settings = settings,
                        recordingState = recordingState,
                        isFloatingActive = isFloatingActive,
                        recordings = recordings,
                        isLoadingRecordings = isLoadingRecordings,
                        onOpenSettings = { showSettingsScreen = true },
                        onSelectAudioMode = ::handleSelectAudioMode,
                        onCycleCountdown = {
                            val next = when (settings.countdown) {
                                CountdownOption.NONE -> CountdownOption.SEC_3
                                CountdownOption.SEC_3 -> CountdownOption.SEC_5
                                CountdownOption.SEC_5 -> CountdownOption.NONE
                            }
                            viewModel.setCountdown(next)
                        },
                        onToggleFloatingQuick = {
                            handleToggleFloating(!isFloatingActive)
                        },
                        onStartRecording = ::handleStartRecordingClicked,
                        onPauseResume = { ScreenRecordService.sendPauseResume(applicationContext) },
                        onStopRecording = { ScreenRecordService.sendStop(applicationContext) },
                        onRefreshRecordings = viewModel::refreshRecordings,
                        onPlayRecording = ::playRecordingItem,
                        onShareRecording = ::shareRecordingItem,
                        onDeleteRecording = viewModel::deleteRecording,
                        onDismissBanner = viewModel::clearRecordingMessages
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNavigationIntent(intent)
    }

    private fun handleNavigationIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(UpdateDownloadService.EXTRA_OPEN_SETTINGS, false) == true) {
            showSettingsScreen = true
        }
    }

    private fun onActivityResumedChecks() {
        viewModel.refreshPermissions()
        viewModel.refreshRecordings()
        viewModel.syncDownloadedApk()

        if (pendingEnableFloatingAfterOverlay) {
            pendingEnableFloatingAfterOverlay = false
            if (Settings.canDrawOverlays(this)) {
                viewModel.setFloatingButtonEnabled(true)
            }
        } else {
            viewModel.syncFloatingServiceWithPreference()
        }

        if (pendingInstallAfterPermission) {
            pendingInstallAfterPermission = false
            if (ApkInstaller.canRequestPackageInstalls(this)) {
                handleInstallDownloadedApk()
            }
        }
    }

    private fun copyErrorLogToClipboard() {
        val report = viewModel.getFullErrorReport()
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("ScreenCopy Error Log", report))
        Toast.makeText(this, currentStrings().toastLogCopied, Toast.LENGTH_SHORT).show()
    }

    private fun requestNotificationPermissionOnStartupIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun handleSelectAudioMode(mode: AudioSourceMode) {
        if (!mode.requiresMicPermission) {
            viewModel.setAudioMode(mode)
            return
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasMic) {
            viewModel.setAudioMode(mode)
        } else {
            pendingAudioModeAfterMic = mode
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun handleStartRecordingClicked() {
        val currentSettings = viewModel.settings.value
        val needsMic = currentSettings.audioMode.requiresMicPermission
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (needsMic && !hasMic) {
            pendingStartRecordAfterMic = true
            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }

        launchMediaProjectionPrompt()
    }

    private fun launchMediaProjectionPrompt() {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        mediaProjectionLauncher.launch(manager.createScreenCaptureIntent())
    }

    private fun handleToggleFloating(enable: Boolean) {
        if (!enable) {
            viewModel.setFloatingButtonEnabled(false)
            FloatingControlService.stopOverlay(applicationContext)
            return
        }

        if (Settings.canDrawOverlays(this)) {
            viewModel.setFloatingButtonEnabled(true)
        } else {
            Toast.makeText(
                this,
                currentStrings().toastOverlayRequired,
                Toast.LENGTH_LONG
            ).show()
            openOverlayPermissionSettings(enableAfter = true)
        }
    }

    private fun openOverlayPermissionSettings(enableAfter: Boolean) {
        pendingEnableFloatingAfterOverlay = enableAfter
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }
    }

    private fun openInstallPermissionSettings(installAfter: Boolean) {
        pendingInstallAfterPermission = installAfter
        val intent = ApkInstaller.createInstallPermissionIntent(this)
        runCatching { startActivity(intent) }
    }

    private fun handleInstallDownloadedApk() {
        val lang = viewModel.settings.value.language
        val s = StringsProvider.of(lang)
        val apkPath = viewModel.updateState.value.downloadedApkPath
        val apkFile = if (!apkPath.isNullOrBlank()) {
            File(apkPath)
        } else {
            ApkInstaller.getApkFile(applicationContext)
        }

        if (!apkFile.exists()) {
            Toast.makeText(this, s.toastApkNotFound, Toast.LENGTH_SHORT).show()
            viewModel.deleteDownloadedApkAndReset()
            return
        }

        if (!ApkInstaller.canRequestPackageInstalls(this)) {
            Toast.makeText(
                this,
                s.toastInstallPermRequired,
                Toast.LENGTH_LONG
            ).show()
            openInstallPermissionSettings(installAfter = true)
            return
        }

        val launchResult = ApkInstaller.launchInstaller(this, apkFile, lang)
        launchResult.onFailure { err ->
            Toast.makeText(
                this,
                err.localizedMessage ?: s.toastInstallerFailed,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun playRecordingItem(item: RecordingItem) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(item.uriString), "video/mp4")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(intent) }
            .onFailure {
                Toast.makeText(this, currentStrings().toastNoVideoPlayer, Toast.LENGTH_SHORT).show()
            }
    }

    private fun shareRecordingItem(item: RecordingItem) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uriString))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            startActivity(Intent.createChooser(shareIntent, currentStrings().shareRecordingChooser))
        }
    }
}
