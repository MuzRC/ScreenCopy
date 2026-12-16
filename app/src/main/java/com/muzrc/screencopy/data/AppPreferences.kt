package com.muzrc.screencopy.data

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.recorderDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "screencopy_settings"
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val RESOLUTION = stringPreferencesKey("video_resolution")
        val FRAME_RATE = stringPreferencesKey("frame_rate")
        val BITRATE = stringPreferencesKey("video_bitrate")
        val ORIENTATION = stringPreferencesKey("video_orientation")
        val AUDIO_MODE = stringPreferencesKey("audio_mode")
        val COUNTDOWN = stringPreferencesKey("countdown")
        val AUTO_MINIMIZE = booleanPreferencesKey("auto_minimize")
        val FLOATING_BUTTON = booleanPreferencesKey("floating_button_enabled")
        val HIDE_FLOATING_WHILE_RECORDING = booleanPreferencesKey("hide_floating_while_recording")
        val INVISIBLE_DOUBLE_TAP_STOP = booleanPreferencesKey("invisible_double_tap_stop")
        val STOP_ON_SCREEN_OFF = booleanPreferencesKey("stop_on_screen_off")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check_ms")
    }

    private fun defaultAudioMode(): AudioSourceMode {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            AudioSourceMode.INTERNAL
        } else {
            AudioSourceMode.MIC
        }
    }

    val settingsFlow: Flow<RecorderSettings> = context.recorderDataStore.data.map { prefs ->
        val rawAudio = prefs[Keys.AUDIO_MODE]
        val parsedAudio = if (rawAudio != null) {
            AudioSourceMode.fromName(rawAudio)
        } else {
            defaultAudioMode()
        }
        val safeAudio = if (parsedAudio.requiresAndroid10 && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            AudioSourceMode.MIC
        } else {
            parsedAudio
        }

        RecorderSettings(
            language = AppLanguage.fromName(prefs[Keys.LANGUAGE]),
            resolution = VideoResolution.fromName(prefs[Keys.RESOLUTION]),
            frameRate = FrameRate.fromName(prefs[Keys.FRAME_RATE]),
            bitrate = VideoBitrate.fromName(prefs[Keys.BITRATE]),
            orientation = VideoOrientation.fromName(prefs[Keys.ORIENTATION]),
            audioMode = safeAudio,
            countdown = CountdownOption.fromName(prefs[Keys.COUNTDOWN]),
            autoMinimize = prefs[Keys.AUTO_MINIMIZE] ?: true,
            floatingButtonEnabled = prefs[Keys.FLOATING_BUTTON] ?: true,
            hideFloatingWhileRecording = prefs[Keys.HIDE_FLOATING_WHILE_RECORDING] ?: false,
            invisibleDoubleTapStop = prefs[Keys.INVISIBLE_DOUBLE_TAP_STOP] ?: true,
            stopOnScreenOff = prefs[Keys.STOP_ON_SCREEN_OFF] ?: false,
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK] ?: 0L
        )
    }

    suspend fun getSnapshot(): RecorderSettings = settingsFlow.first()

    suspend fun setLanguage(value: AppLanguage) {
        context.recorderDataStore.edit { it[Keys.LANGUAGE] = value.name }
    }

    suspend fun setResolution(value: VideoResolution) {
        context.recorderDataStore.edit { it[Keys.RESOLUTION] = value.name }
    }

    suspend fun setFrameRate(value: FrameRate) {
        context.recorderDataStore.edit { it[Keys.FRAME_RATE] = value.name }
    }

    suspend fun setBitrate(value: VideoBitrate) {
        context.recorderDataStore.edit { it[Keys.BITRATE] = value.name }
    }

    suspend fun setOrientation(value: VideoOrientation) {
        context.recorderDataStore.edit { it[Keys.ORIENTATION] = value.name }
    }

    suspend fun setAudioMode(value: AudioSourceMode) {
        context.recorderDataStore.edit { it[Keys.AUDIO_MODE] = value.name }
    }

    suspend fun setCountdown(value: CountdownOption) {
        context.recorderDataStore.edit { it[Keys.COUNTDOWN] = value.name }
    }

    suspend fun setAutoMinimize(enabled: Boolean) {
        context.recorderDataStore.edit { it[Keys.AUTO_MINIMIZE] = enabled }
    }

    suspend fun setFloatingButtonEnabled(enabled: Boolean) {
        context.recorderDataStore.edit { it[Keys.FLOATING_BUTTON] = enabled }
    }

    suspend fun setHideFloatingWhileRecording(enabled: Boolean) {
        context.recorderDataStore.edit { it[Keys.HIDE_FLOATING_WHILE_RECORDING] = enabled }
    }

    suspend fun setInvisibleDoubleTapStop(enabled: Boolean) {
        context.recorderDataStore.edit { it[Keys.INVISIBLE_DOUBLE_TAP_STOP] = enabled }
    }

    suspend fun setStopOnScreenOff(enabled: Boolean) {
        context.recorderDataStore.edit { it[Keys.STOP_ON_SCREEN_OFF] = enabled }
    }

    suspend fun setLastUpdateCheckMs(timestampMs: Long) {
        context.recorderDataStore.edit { it[Keys.LAST_UPDATE_CHECK] = timestampMs }
    }
}
