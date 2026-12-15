package com.muzrc.screencopy.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PreparedVideoOutput(
    val displayName: String,
    val mediaStoreUri: Uri?,
    val legacyFile: File?
)

class RecordingRepository(private val context: Context) {

    companion object {
        const val SUBFOLDER_NAME = "ScreenCopy"
        const val DISPLAY_FOLDER_PATH = "Movies/ScreenCopy"
    }

    fun generateFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "ScreenCopy_$stamp.mp4"
    }

    fun prepareNewVideoOutput(): PreparedVideoOutput {
        val fileName = generateFileName()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/$SUBFOLDER_NAME"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                values
            )
            PreparedVideoOutput(
                displayName = fileName,
                mediaStoreUri = uri,
                legacyFile = null
            )
        } else {
            @Suppress("DEPRECATION")
            val moviesDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                SUBFOLDER_NAME
            )
            if (!moviesDir.exists()) {
                moviesDir.mkdirs()
            }
            val file = File(moviesDir, fileName)
            PreparedVideoOutput(
                displayName = fileName,
                mediaStoreUri = null,
                legacyFile = file
            )
        }
    }

    fun finalizeVideoOutput(output: PreparedVideoOutput, durationMs: Long, success: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = output.mediaStoreUri ?: return
            if (success) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                    if (durationMs > 0L) {
                        put(MediaStore.Video.Media.DURATION, durationMs)
                    }
                }
                runCatching { context.contentResolver.update(uri, values, null, null) }
            } else {
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
        } else {
            val file = output.legacyFile ?: return
            if (!success) {
                runCatching { file.delete() }
            } else if (file.exists() && file.length() > 0L) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, output.displayName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    @Suppress("DEPRECATION")
                    put(MediaStore.Video.Media.DATA, file.absolutePath)
                    if (durationMs > 0L) {
                        put(MediaStore.Video.Media.DURATION, durationMs)
                    }
                }
                runCatching {
                    context.contentResolver.insert(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        values
                    )
                }
            }
        }
    }

    suspend fun loadRecordings(): List<RecordingItem> = withContext(Dispatchers.IO) {
        val result = mutableListOf<RecordingItem>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED
        )

        val selection: String
        val selectionArgs: Array<String>
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ? AND ${MediaStore.Video.Media.IS_PENDING} = 0"
            selectionArgs = arrayOf("%$SUBFOLDER_NAME%")
        } else {
            selection = "${MediaStore.Video.Media.DISPLAY_NAME} LIKE ?"
            selectionArgs = arrayOf("ScreenCopy_%")
        }

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: "ScreenCopy.mp4"
                    val duration = cursor.getLong(durationCol)
                    val size = cursor.getLong(sizeCol)
                    val dateAdded = cursor.getLong(dateCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    if (size > 0L) {
                        result.add(
                            RecordingItem(
                                id = id,
                                uriString = contentUri.toString(),
                                displayName = name,
                                durationMs = duration,
                                sizeBytes = size,
                                dateAddedSec = dateAdded
                            )
                        )
                    }
                }
            }
        }
        result
    }

    suspend fun deleteRecording(uriString: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val rows = context.contentResolver.delete(Uri.parse(uriString), null, null)
            rows > 0
        }.getOrDefault(false)
    }
}
