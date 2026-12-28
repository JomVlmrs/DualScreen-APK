package com.example.capture

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class CaptureStatus {
    IDLE,
    RECORDING,
    PAUSED,
    REPLAY_BUFFER
}

enum class WidgetRecordingVisibility(val label: String) {
    VISIBLE("Keep Visible"),
    AUTO_HIDE("Auto-Hide"),
    GHOST("Ghost Mode")
}

data class CaptureRuntimeState(
    val status: CaptureStatus = CaptureStatus.IDLE,
    val elapsedMs: Long = 0L,
    val activeSceneName: String = "No Scene",
    val activeMicName: String = "Detecting…",
    val activeMicIsExternal: Boolean = false,
    val isFloatingWidgetVisible: Boolean = false,
    val isRecordingPreparing: Boolean = false,
    val widgetVisibilityMode: WidgetRecordingVisibility = WidgetRecordingVisibility.AUTO_HIDE,
    val isMicMutedQuick: Boolean = false,
    val actualWidth: Int = 1080,
    val actualHeight: Int = 1920,
    val actualFps: Int = 60,
    val bitrateMbps: Int = 8,
    val encoderLabel: String = "H.264 AVC",
    val micDbNormalized: Float = 0f,
    val micLeftNormalized: Float = 0f,
    val micRightNormalized: Float = 0f,
    val micPeakNormalized: Float = 0f,
    val micPeakLeftNormalized: Float = 0f,
    val micPeakRightNormalized: Float = 0f,
    val micDbValue: Float = -60f,
    val signalStatus: SignalStatus = SignalStatus.OFF,
    val isMicActive: Boolean = false,
    val droppedFrames: Int = 0,
    val lastSavedMessage: String? = null,
    val lastErrorMessage: String? = null,
    val replaySegmentCount: Int = 0,
    val bufferDurationSec: Int = 30
)

object CaptureStateHolder {
    private val _state = MutableStateFlow(CaptureRuntimeState())
    val state: StateFlow<CaptureRuntimeState> = _state.asStateFlow()

    fun update(block: (CaptureRuntimeState) -> CaptureRuntimeState) {
        _state.update(block)
    }

    fun clearMessages() {
        _state.update { it.copy(lastSavedMessage = null, lastErrorMessage = null) }
    }

    fun resetToIdle(savedMessage: String? = null, errorMessage: String? = null) {
        _state.update {
            it.copy(
                status = CaptureStatus.IDLE,
                isRecordingPreparing = false,
                elapsedMs = 0L,
                micDbNormalized = 0f,
                micLeftNormalized = 0f,
                micRightNormalized = 0f,
                micPeakNormalized = 0f,
                micPeakLeftNormalized = 0f,
                micPeakRightNormalized = 0f,
                micDbValue = -60f,
                signalStatus = SignalStatus.OFF,
                isMicActive = false,
                droppedFrames = 0,
                lastSavedMessage = savedMessage,
                lastErrorMessage = errorMessage
            )
        }
    }
}
