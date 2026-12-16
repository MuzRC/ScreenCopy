package com.muzrc.screencopy.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import java.io.File

object ApkInstaller {

    const val APK_FILE_NAME = "ScreenCopy_update.apk"
    const val PART_FILE_NAME = "ScreenCopy_update.apk.part"

    fun getUpdateDirectory(context: Context): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getApkFile(context: Context): File = File(getUpdateDirectory(context), APK_FILE_NAME)

    fun getPartFile(context: Context): File = File(getUpdateDirectory(context), PART_FILE_NAME)

    fun deleteDownloadedFiles(context: Context) {
        runCatching { getApkFile(context).delete() }
        runCatching { getPartFile(context).delete() }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createInstallPermissionIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun verifyApk(context: Context, apkFile: File): VerifiedApkInfo? {
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 0L) {
            return null
        }

        val pm = context.packageManager
        val pkgInfo: PackageInfo = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
        } catch (_: Throwable) {
            null
        } ?: return null

        val pkgName = pkgInfo.packageName ?: return null
        if (pkgName != context.packageName) {
            return null
        }

        val versionCode = PackageInfoCompat.getLongVersionCode(pkgInfo)
        val versionName = pkgInfo.versionName ?: "baru"

        return VerifiedApkInfo(
            packageName = pkgName,
            versionCode = versionCode,
            versionName = versionName,
            sizeBytes = apkFile.length()
        )
    }

    fun launchInstaller(context: Context, apkFile: File): Result<Unit> {
        val verified = verifyApk(context, apkFile)
            ?: return Result.failure(IllegalStateException("Fail APK rosak atau tidak sah untuk aplikasi ini."))

        if (verified.sizeBytes <= 0L) {
            return Result.failure(IllegalStateException("Saiz fail APK tidak sah."))
        }

        if (!canRequestPackageInstalls(context)) {
            return Result.failure(SecurityException("Izin pemasangan aplikasi tidak diketahui belum dibenarkan."))
        }

        return runCatching {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, apkFile)

            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
        }
    }
}
