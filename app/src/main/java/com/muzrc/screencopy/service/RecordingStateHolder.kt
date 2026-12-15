package com.muzrc.screencopy.service

import com.muzrc.screencopy.data.AudioSourceMode
import com.muzrc.screencopy.data.RecordingStatus
import com.muzrc.screencopy.data.RecordingUiState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object RecordingStateHolder {

    private val _state = MutableStateFlow(RecordingUiState())
    val state: StateFlow<RecordingUiState> = _state.asStateFlow()

    private val _isFloatingActive = MutableStateFlow(false)
    val isFloatingActive: StateFlow<Boolean> = _isFloatingActive.asStateFlow()

    private val _recordingsChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val recordingsChanged: SharedFlow<Unit> = _recordingsChanged.asSharedFlow()

    fun setCountdown(secondsLeft: Int, audioMode: AudioSourceMode) {
        _state.update {
            it.copy(
                status = RecordingStatus.COUNTDOWN,
                countdownRemaining = secondsLeft,
                elapsedMs = 0L,
                estimatedSizeBytes = 0L,
                activeAudioMode = audioMode,
                errorMessage = null
            )
        }
    }

    fun setRecording(audioMode: AudioSourceMode) {
        _state.update {
            it.copy(
                status = RecordingStatus.RECORDING,
                countdownRemaining = 0,
                activeAudioMode = audioMode,
                errorMessage = null
            )
        }
    }

    fun setPaused(paused: Boolean) {
        _state.update { current ->
            if (current.status == RecordingStatus.RECORDING || current.status == RecordingStatus.PAUSED) {
                current.copy(
                    status = if (paused) RecordingStatus.PAUSED else RecordingStatus.RECORDING
                )
            } else {
                current
            }
        }
    }

    fun setStopping() {
        _state.update {
            it.copy(status = RecordingStatus.STOPPING)
        }
    }

    fun updateMetrics(elapsedMs: Long, estimatedSizeBytes: Long) {
        _state.update { current ->
            if (current.status == RecordingStatus.RECORDING || current.status == RecordingStatus.PAUSED) {
                current.copy(
                    elapsedMs = elapsedMs,
                    estimatedSizeBytes = estimatedSizeBytes
                )
            } else {
                current
            }
        }
    }

    fun setIdle(lastSavedName: String? = null, errorMessage: String? = null) {
        _state.update {
            RecordingUiState(
                status = RecordingStatus.IDLE,
                countdownRemaining = 0,
                elapsedMs = 0L,
                estimatedSizeBytes = 0L,
                activeAudioMode = AudioSourceMode.NONE,
                lastSavedName = lastSavedName ?: it.lastSavedName,
                errorMessage = errorMessage
            )
        }
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun clearLastSavedName() {
        _state.update { it.copy(lastSavedName = null) }
    }

    fun setFloatingActive(active: Boolean) {
        _isFloatingActive.value = active
    }

    fun notifyRecordingsChanged() {
        _recordingsChanged.tryEmit(Unit)
    }
}
