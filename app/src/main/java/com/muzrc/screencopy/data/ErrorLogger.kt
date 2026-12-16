package com.muzrc.screencopy.data

import android.content.Context
import android.os.Build
import android.util.Log
import com.muzrc.screencopy.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ErrorLogger {

    private const val LOG_FILE_NAME = "screencopy_error_log.txt"
    private const val MAX_LOG_CHARS = 48_000
    private val lock = Any()

    @Volatile
    private var logFile: File? = null

    private val _logsText = MutableStateFlow("")
    val logsText: StateFlow<String> = _logsText.asStateFlow()

    private val _entryCount = MutableStateFlow(0)
    val entryCount: StateFlow<Int> = _entryCount.asStateFlow()

    fun init(context: Context) {
        synchronized(lock) {
            val file = File(context.applicationContext.filesDir, LOG_FILE_NAME)
            logFile = file
            val content = if (file.exists()) {
                runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
            } else {
                ""
            }
            updateFlowsLocked(content)
        }
    }

    private fun ensureFile(context: Context?): File? {
        if (logFile == null && context != null) {
            logFile = File(context.applicationContext.filesDir, LOG_FILE_NAME)
        }
        return logFile
    }

    fun logInfo(tag: String, message: String, context: Context? = null) {
        Log.i(tag, message)
        appendEntry("INFO", tag, message, null, context)
    }

    fun logError(
        tag: String,
        message: String,
        throwable: Throwable? = null,
        context: Context? = null
    ) {
        if (throwable != null) {
            Log.e(tag, message, throwable)
        } else {
            Log.e(tag, message)
        }
        appendEntry("ERROR", tag, message, throwable, context)
    }

    private fun appendEntry(
        level: String,
        tag: String,
        message: String,
        throwable: Throwable?,
        context: Context?
    ) {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val sb = StringBuilder()
        sb.append("[").append(stamp).append("] [").append(level).append("] [").append(tag).append("] ")
            .append(message.trim())

        if (throwable != null) {
            sb.append("\n  -> ")
                .append(throwable.javaClass.simpleName)
                .append(": ")
                .append(throwable.message ?: "no message")

            val frames = throwable.stackTrace.take(4)
            for (frame in frames) {
                sb.append("\n     at ")
                    .append(frame.className.substringAfterLast('.'))
                    .append(".")
                    .append(frame.methodName)
                    .append("(")
                    .append(frame.fileName ?: "?")
                    .append(":")
                    .append(frame.lineNumber)
                    .append(")")
            }
        }
        sb.append("\n")

        val entry = sb.toString()

        synchronized(lock) {
            val file = ensureFile(context)
            val previous = if (file != null && file.exists()) {
                runCatching { file.readText(Charsets.UTF_8) }.getOrDefault(_logsText.value)
            } else {
                _logsText.value
            }

            var combined = previous + entry
            if (combined.length > MAX_LOG_CHARS) {
                val trimIdx = combined.indexOf("\n[", combined.length - MAX_LOG_CHARS)
                combined = if (trimIdx > 0) {
                    combined.substring(trimIdx + 1)
                } else {
                    combined.takeLast(MAX_LOG_CHARS)
                }
            }

            if (file != null) {
                runCatching { file.writeText(combined, Charsets.UTF_8) }
            }
            updateFlowsLocked(combined)
        }
    }

    fun getDeviceHeader(): String {
        return buildString {
            append("=== ScreenCopy Diagnostic Log ===\n")
            append("App     : v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})\n")
            append("Device  : ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})\n")
            append("Android : ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})\n")
            append("ABIs    : ${Build.SUPPORTED_ABIS.joinToString(", ")}\n")
            append("=================================")
        }
    }

    fun getFullReport(context: Context): String {
        synchronized(lock) {
            val file = ensureFile(context)
            val body = if (file != null && file.exists()) {
                runCatching { file.readText(Charsets.UTF_8) }.getOrDefault(_logsText.value)
            } else {
                _logsText.value
            }
            return if (body.isBlank()) {
                "${getDeviceHeader()}\n(No log entries recorded)"
            } else {
                "${getDeviceHeader()}\n$body"
            }
        }
    }

    fun clear(context: Context) {
        synchronized(lock) {
            val file = ensureFile(context)
            runCatching { file?.delete() }
            updateFlowsLocked("")
        }
    }

    private fun updateFlowsLocked(content: String) {
        _logsText.value = content
        val count = if (content.isBlank()) {
            0
        } else {
            content.lineSequence().count { it.startsWith("[20") }
        }
        _entryCount.value = count
    }
}
