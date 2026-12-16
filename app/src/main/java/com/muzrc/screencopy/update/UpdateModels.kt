package com.muzrc.screencopy.update

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sizeBytes: Long,
    val releaseNotes: String,
    val updatedAt: String
)

enum class UpdateStage {
    IDLE,
    CHECKING,
    AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL
}

data class UpdateUiState(
    val stage: UpdateStage = UpdateStage.IDLE,
    val updateInfo: UpdateInfo? = null,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val progressPercent: Int = 0,
    val speedBytesPerSec: Long = 0L,
    val downloadedApkPath: String? = null,
    val downloadedVersionName: String? = null,
    val downloadedVersionCode: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

data class VerifiedApkInfo(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val sizeBytes: Long
)
