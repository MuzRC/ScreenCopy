package com.muzrc.screencopy.update

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object UpdateStateHolder {

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    fun setChecking() {
        _state.update {
            it.copy(
                stage = UpdateStage.CHECKING,
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    fun setUpToDate(message: String = "Aplikasi sudah berada pada versi terkini.") {
        _state.update {
            UpdateUiState(
                stage = UpdateStage.IDLE,
                statusMessage = message,
                errorMessage = null
            )
        }
    }

    fun setAvailable(info: UpdateInfo) {
        _state.update {
            UpdateUiState(
                stage = UpdateStage.AVAILABLE,
                updateInfo = info,
                totalBytes = info.sizeBytes.coerceAtLeast(0L),
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    fun setDownloading(
        info: UpdateInfo?,
        downloadedBytes: Long,
        totalBytes: Long,
        progressPercent: Int,
        speedBytesPerSec: Long
    ) {
        _state.update { current ->
            current.copy(
                stage = UpdateStage.DOWNLOADING,
                updateInfo = info ?: current.updateInfo,
                downloadedBytes = downloadedBytes,
                totalBytes = totalBytes,
                progressPercent = progressPercent.coerceIn(0, 100),
                speedBytesPerSec = speedBytesPerSec.coerceAtLeast(0L),
                statusMessage = null,
                errorMessage = null
            )
        }
    }

    fun setReadyToInstall(
        apkPath: String,
        versionName: String,
        versionCode: Int,
        totalBytes: Long,
        info: UpdateInfo? = null
    ) {
        _state.update { current ->
            current.copy(
                stage = UpdateStage.READY_TO_INSTALL,
                updateInfo = info ?: current.updateInfo,
                downloadedBytes = totalBytes,
                totalBytes = totalBytes,
                progressPercent = 100,
                speedBytesPerSec = 0L,
                downloadedApkPath = apkPath,
                downloadedVersionName = versionName,
                downloadedVersionCode = versionCode,
                statusMessage = "Fail APK v$versionName sedia dipasang.",
                errorMessage = null
            )
        }
    }

    fun setCancelled() {
        _state.update { current ->
            val info = current.updateInfo
            if (info != null) {
                UpdateUiState(
                    stage = UpdateStage.AVAILABLE,
                    updateInfo = info,
                    totalBytes = info.sizeBytes.coerceAtLeast(0L),
                    statusMessage = "Muat turun dibatalkan."
                )
            } else {
                UpdateUiState(
                    stage = UpdateStage.IDLE,
                    statusMessage = "Muat turun dibatalkan."
                )
            }
        }
    }

    fun setError(message: String, keepAvailableIfPossible: Boolean = true) {
        _state.update { current ->
            val info = current.updateInfo
            if (keepAvailableIfPossible && info != null) {
                current.copy(
                    stage = UpdateStage.AVAILABLE,
                    downloadedBytes = 0L,
                    progressPercent = 0,
                    speedBytesPerSec = 0L,
                    statusMessage = null,
                    errorMessage = message
                )
            } else {
                UpdateUiState(
                    stage = UpdateStage.IDLE,
                    statusMessage = null,
                    errorMessage = message
                )
            }
        }
    }

    fun resetToIdle(statusMessage: String? = null) {
        _state.value = UpdateUiState(
            stage = UpdateStage.IDLE,
            statusMessage = statusMessage
        )
    }

    fun clearMessages() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }
}
