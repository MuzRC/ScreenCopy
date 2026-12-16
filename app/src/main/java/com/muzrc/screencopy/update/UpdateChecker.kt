package com.muzrc.screencopy.update

import android.content.Context
import com.muzrc.screencopy.BuildConfig
import com.muzrc.screencopy.data.AppPreferences
import com.muzrc.screencopy.data.AppStrings
import com.muzrc.screencopy.data.ErrorLogger
import com.muzrc.screencopy.data.StringsProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object UpdateChecker {

    private const val TAG = "UpdateChecker"
    private const val REPO_OWNER = "MuzRC"
    private const val REPO_NAME = "ScreenCopy"
    private const val VERSION_JSON_URL =
        "https://raw.githubusercontent.com/$REPO_OWNER/$REPO_NAME/main/version.json"
    private const val GITHUB_LATEST_RELEASE_URL =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun syncLocalDownloadedApk(context: Context) = withContext(Dispatchers.IO) {
        if (UpdateStateHolder.state.value.stage == UpdateStage.DOWNLOADING) return@withContext

        val apkFile = ApkInstaller.getApkFile(context)
        if (!apkFile.exists()) return@withContext

        val verified = ApkInstaller.verifyApk(context, apkFile)
        if (verified == null) {
            ApkInstaller.deleteDownloadedFiles(context)
            return@withContext
        }

        val lang = AppPreferences(context.applicationContext).getSnapshot().language
        val s = StringsProvider.of(lang)

        if (verified.versionCode > BuildConfig.VERSION_CODE.toLong()) {
            UpdateStateHolder.setReadyToInstall(
                apkPath = apkFile.absolutePath,
                versionName = verified.versionName,
                versionCode = verified.versionCode.toInt(),
                totalBytes = verified.sizeBytes,
                statusMessage = s.updReadyStatus(verified.versionName)
            )
        } else {
            ApkInstaller.deleteDownloadedFiles(context)
        }
    }

    suspend fun checkForUpdate(context: Context) {
        if (UpdateStateHolder.state.value.stage == UpdateStage.DOWNLOADING ||
            UpdateStateHolder.state.value.stage == UpdateStage.CHECKING
        ) {
            return
        }

        val prefs = AppPreferences(context.applicationContext)
        val lang = prefs.getSnapshot().language
        val s = StringsProvider.of(lang)

        UpdateStateHolder.setChecking()

        val result = withContext(Dispatchers.IO) {
            fetchFromVersionJson(context, s) ?: fetchFromGitHubReleaseFallback(context, s)
        }

        prefs.setLastUpdateCheckMs(System.currentTimeMillis())

        if (result == null) {
            ErrorLogger.logError(TAG, "Update check failed for both version.json and GitHub Releases.", null, context)
            UpdateStateHolder.setError(
                message = s.updCheckFailed,
                keepAvailableIfPossible = false
            )
            return
        }

        val currentCode = BuildConfig.VERSION_CODE
        val currentName = BuildConfig.VERSION_NAME

        val isNewer = if (result.versionCode > 0) {
            result.versionCode > currentCode ||
                (result.versionCode == currentCode && compareSemVer(result.versionName, currentName) > 0)
        } else {
            compareSemVer(result.versionName, currentName) > 0
        }

        if (!isNewer) {
            withContext(Dispatchers.IO) {
                val existing = ApkInstaller.getApkFile(context)
                if (existing.exists()) {
                    ApkInstaller.deleteDownloadedFiles(context)
                }
            }
            UpdateStateHolder.setUpToDate(s.updUpToDateWithVersion(currentName))
            return
        }

        val localVerified = withContext(Dispatchers.IO) {
            val file = ApkInstaller.getApkFile(context)
            val info = ApkInstaller.verifyApk(context, file)
            if (info != null &&
                (info.versionCode.toInt() >= result.versionCode || info.versionName == result.versionName) &&
                info.versionCode > currentCode.toLong()
            ) {
                file to info
            } else {
                null
            }
        }

        if (localVerified != null) {
            val (file, verified) = localVerified
            UpdateStateHolder.setReadyToInstall(
                apkPath = file.absolutePath,
                versionName = verified.versionName,
                versionCode = verified.versionCode.toInt(),
                totalBytes = verified.sizeBytes,
                info = result,
                statusMessage = s.updReadyStatus(verified.versionName)
            )
        } else {
            UpdateStateHolder.setAvailable(result)
        }
    }

    private fun fetchFromVersionJson(context: Context, s: AppStrings): UpdateInfo? {
        val url = "$VERSION_JSON_URL?t=${System.currentTimeMillis()}"
        val request = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-cache")
            .header("Accept", "application/json")
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    ErrorLogger.logInfo(TAG, "version.json HTTP ${response.code}", context)
                    return@use null
                }
                val body = response.body?.string()?.trim().orEmpty()
                if (body.isEmpty()) return@use null

                val json = JSONObject(body)
                val versionCode = json.optInt("versionCode", 0)
                val versionName = json.optString("versionName")
                    .ifBlank { json.optString("latestVersion") }
                    .removePrefix("v")
                    .trim()
                val apkUrl = json.optString("apkUrl")
                    .ifBlank { json.optString("downloadUrl") }
                    .trim()
                val sizeBytes = json.optLong("size", -1L)
                val notes = json.optString("releaseNotes", "").trim()
                val updatedAt = json.optString("updatedAt", "").trim()

                if (versionName.isBlank() || apkUrl.isBlank()) return@use null

                UpdateInfo(
                    versionCode = versionCode,
                    versionName = versionName,
                    apkUrl = apkUrl,
                    sizeBytes = sizeBytes,
                    releaseNotes = notes.ifBlank { s.updDefaultNotes },
                    updatedAt = updatedAt
                )
            }
        }.onFailure {
            ErrorLogger.logError(TAG, "fetchFromVersionJson exception", it, context)
        }.getOrNull()
    }

    private fun fetchFromGitHubReleaseFallback(context: Context, s: AppStrings): UpdateInfo? {
        val request = Request.Builder()
            .url(GITHUB_LATEST_RELEASE_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "ScreenCopy-Android")
            .build()

        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    ErrorLogger.logInfo(TAG, "GitHub releases API HTTP ${response.code}", context)
                    return@use null
                }
                val body = response.body?.string()?.trim().orEmpty()
                if (body.isEmpty()) return@use null

                val json = JSONObject(body)
                val tagName = json.optString("tag_name", "").removePrefix("v").trim()
                val notes = json.optString("body", "").trim()
                val publishedAt = json.optString("published_at", "").take(10)
                val assets = json.optJSONArray("assets") ?: return@use null

                var apkUrl = ""
                var apkSize = -1L
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "")
                        apkSize = asset.optLong("size", -1L)
                        break
                    }
                }

                if (tagName.isBlank() || apkUrl.isBlank()) return@use null

                UpdateInfo(
                    versionCode = 0,
                    versionName = tagName,
                    apkUrl = apkUrl,
                    sizeBytes = apkSize,
                    releaseNotes = notes.ifBlank { s.updFallbackNotes(tagName) },
                    updatedAt = publishedAt
                )
            }
        }.onFailure {
            ErrorLogger.logError(TAG, "fetchFromGitHubReleaseFallback exception", it, context)
        }.getOrNull()
    }

    private fun compareSemVer(remote: String, local: String): Int {
        val rParts = remote.removePrefix("v").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val lParts = local.removePrefix("v").split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }
}
