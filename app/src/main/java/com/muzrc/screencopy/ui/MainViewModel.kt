package com.muzrc.screencopy.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.muzrc.screencopy.data.AppLanguage
import com.muzrc.screencopy.data.AppPreferences
import com.muzrc.screencopy.data.AudioSourceMode
import com.muzrc.screencopy.data.CountdownOption
import com.muzrc.screencopy.data.ErrorLogger
import com.muzrc.screencopy.data.FrameRate
import com.muzrc.screencopy.data.RecorderSettings
import com.muzrc.screencopy.data.RecordingItem
import com.muzrc.screencopy.data.RecordingRepository
import com.muzrc.screencopy.data.RecordingUiState
import com.muzrc.screencopy.data.StringsProvider
import com.muzrc.screencopy.data.VideoBitrate
import com.muzrc.screencopy.data.VideoOrientation
import com.muzrc.screencopy.data.VideoResolution
import com.muzrc.screencopy.service.FloatingControlService
import com.muzrc.screencopy.service.RecordingStateHolder
import com.muzrc.screencopy.update.ApkInstaller
import com.muzrc.screencopy.update.UpdateChecker
import com.muzrc.screencopy.update.UpdateDownloadService
import com.muzrc.screencopy.update.UpdateStateHolder
import com.muzrc.screencopy.update.UpdateUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PermissionStatus(
    val hasNotifications: Boolean = true,
    val hasMicrophone: Boolean = false,
    val hasOverlay: Boolean = false,
    val hasInstallPackages: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val preferences = AppPreferences(appContext)
    private val repository = RecordingRepository(appContext)

    val settings: StateFlow<RecorderSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = RecorderSettings()
    )

    val recordingState: StateFlow<RecordingUiState> = RecordingStateHolder.state
    val isFloatingActive: StateFlow<Boolean> = RecordingStateHolder.isFloatingActive
    val updateState: StateFlow<UpdateUiState> = UpdateStateHolder.state
    val errorLogText: StateFlow<String> = ErrorLogger.logsText
    val errorLogCount: StateFlow<Int> = ErrorLogger.entryCount

    private val _recordings = MutableStateFlow<List<RecordingItem>>(emptyList())
    val recordings: StateFlow<List<RecordingItem>> = _recordings.asStateFlow()

    private val _isLoadingRecordings = MutableStateFlow(false)
    val isLoadingRecordings: StateFlow<Boolean> = _isLoadingRecordings.asStateFlow()

    private val _permissions = MutableStateFlow(readPermissions())
    val permissions: StateFlow<PermissionStatus> = _permissions.asStateFlow()

    init {
        ErrorLogger.init(appContext)
        refreshPermissions()
        refreshRecordings()
        syncDownloadedApk()

        viewModelScope.launch {
            RecordingStateHolder.recordingsChanged.collect {
                refreshRecordings()
            }
        }
    }

    fun refreshPermissions() {
        _permissions.value = readPermissions()
    }

    private fun readPermissions(): PermissionStatus {
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val micGranted = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val overlayGranted = Settings.canDrawOverlays(appContext)
        val installGranted = ApkInstaller.canRequestPackageInstalls(appContext)

        return PermissionStatus(
            hasNotifications = notifGranted,
            hasMicrophone = micGranted,
            hasOverlay = overlayGranted,
            hasInstallPackages = installGranted
        )
    }

    fun syncFloatingServiceWithPreference() {
        viewModelScope.launch {
            val current = preferences.getSnapshot()
            val canDraw = Settings.canDrawOverlays(appContext)
            if (current.floatingButtonEnabled && canDraw) {
                if (!RecordingStateHolder.isFloatingActive.value) {
                    FloatingControlService.startOverlay(appContext)
                }
            } else if (!current.floatingButtonEnabled && RecordingStateHolder.isFloatingActive.value) {
                FloatingControlService.stopOverlay(appContext)
            }
        }
    }

    fun refreshRecordings() {
        viewModelScope.launch {
            _isLoadingRecordings.value = true
            _recordings.value = repository.loadRecordings()
            _isLoadingRecordings.value = false
        }
    }

    fun deleteRecording(item: RecordingItem) {
        viewModelScope.launch {
            val deleted = repository.deleteRecording(item.uriString)
            if (deleted) {
                refreshRecordings()
            }
        }
    }

    fun setLanguage(value: AppLanguage) {
        viewModelScope.launch {
            preferences.setLanguage(value)
            UpdateStateHolder.clearMessages()
        }
    }

    fun setResolution(value: VideoResolution) {
        viewModelScope.launch { preferences.setResolution(value) }
    }

    fun setFrameRate(value: FrameRate) {
        viewModelScope.launch { preferences.setFrameRate(value) }
    }

    fun setBitrate(value: VideoBitrate) {
        viewModelScope.launch { preferences.setBitrate(value) }
    }

    fun setOrientation(value: VideoOrientation) {
        viewModelScope.launch { preferences.setOrientation(value) }
    }

    fun setAudioMode(value: AudioSourceMode) {
        viewModelScope.launch { preferences.setAudioMode(value) }
    }

    fun setCountdown(value: CountdownOption) {
        viewModelScope.launch { preferences.setCountdown(value) }
    }

    fun setAutoMinimize(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoMinimize(enabled) }
    }

    fun setFloatingButtonEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setFloatingButtonEnabled(enabled)
            if (enabled) {
                if (Settings.canDrawOverlays(appContext)) {
                    FloatingControlService.startOverlay(appContext)
                }
            } else {
                FloatingControlService.stopOverlay(appContext)
            }
        }
    }

    fun setHideFloatingWhileRecording(enabled: Boolean) {
        viewModelScope.launch { preferences.setHideFloatingWhileRecording(enabled) }
    }

    fun setInvisibleDoubleTapStop(enabled: Boolean) {
        viewModelScope.launch { preferences.setInvisibleDoubleTapStop(enabled) }
    }

    fun setStopOnScreenOff(enabled: Boolean) {
        viewModelScope.launch { preferences.setStopOnScreenOff(enabled) }
    }

    fun getFullErrorReport(): String = ErrorLogger.getFullReport(appContext)

    fun clearErrorLog() {
        ErrorLogger.clear(appContext)
    }

    fun clearRecordingMessages() {
        RecordingStateHolder.clearError()
        RecordingStateHolder.clearLastSavedName()
    }

    fun syncDownloadedApk() {
        viewModelScope.launch {
            UpdateChecker.syncLocalDownloadedApk(appContext)
        }
    }

    fun checkForUpdate() {
        viewModelScope.launch {
            UpdateChecker.checkForUpdate(appContext)
        }
    }

    fun startUpdateDownload() {
        val info = updateState.value.updateInfo ?: return
        UpdateDownloadService.startDownload(appContext, info)
    }

    fun cancelUpdateDownload() {
        UpdateDownloadService.cancelDownload(appContext)
    }

    fun deleteDownloadedApkAndReset() {
        val s = StringsProvider.of(settings.value.language)
        ApkInstaller.deleteDownloadedFiles(appContext)
        UpdateStateHolder.resetToIdle(s.updDeletedStatus)
    }
}
