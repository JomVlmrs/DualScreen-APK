package com.example.capture

import com.example.data.SourceEntity
import com.example.data.TransitionType
import com.example.plugins.VideoLutPreset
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
    val activeSceneName: String = "Mobile Screen",
    val activeMicName: String = "Detecting…",
    val activeMicIsExternal: Boolean = false,
    val isFloatingWidgetVisible: Boolean = false,
    val isRecordingPreparing: Boolean = false,
    val widgetVisibilityMode: WidgetRecordingVisibility = WidgetRecordingVisibility.AUTO_HIDE,

    // OBS Studio Live Program Compositor State
    val programSources: List<SourceEntity> = emptyList(),
    val programTransitionType: TransitionType = TransitionType.FADE,
    val programTransitionDurationMs: Int = 350,
    val programTransitionToken: Long = 0L,
    val renderedFps: Int = 0,

    // OBS-Compatible Audio & OpenGL Video Plugins
    val voiceHighPassEnabled: Boolean = true,
    val voiceClarityEqEnabled: Boolean = true,
    val storytellingAutoDuckEnabled: Boolean = true,
    val videoLutPreset: VideoLutPreset = VideoLutPreset.NATURAL,
    val vignetteStrength: Float = 0f,

    // Mic / Aux Bus + DSP Filters
    val isMicMutedQuick: Boolean = false,
    val micGain: Float = 1.0f,
    val micNoiseGate: Boolean = true,
    val micCompressor: Boolean = false,
    val micLimiter: Boolean = true,
    val micMonoDownmix: Boolean = false,
    val micSyncOffsetMs: Int = 0,

    // Device / System Audio Bus + DSP Filters
    val isSysMuted: Boolean = false,
    val sysGain: Float = 0.8f,
    val sysNoiseGate: Boolean = false,
    val sysCompressor: Boolean = false,
    val sysLimiter: Boolean = true,
    val sysMonoDownmix: Boolean = false,
    val sysSyncOffsetMs: Int = 0,
    val sysLeftNormalized: Float = 0f,
    val sysRightNormalized: Float = 0f,
    val sysPeakLeftNormalized: Float = 0f,
    val sysPeakRightNormalized: Float = 0f,
    val sysDbValue: Float = -60f,
    val isSysAudioActive: Boolean = false,

    // Master Output Bus + DSP Filters
    val isMasterMuted: Boolean = false,
    val masterGain: Float = 1.0f,
    val masterCompressor: Boolean = false,
    val masterLimiter: Boolean = true,
    val masterMonoDownmix: Boolean = false,
    val masterLeftNormalized: Float = 0f,
    val masterRightNormalized: Float = 0f,
    val masterPeakLeftNormalized: Float = 0f,
    val masterPeakRightNormalized: Float = 0f,
    val masterDbValue: Float = -60f,

    // Video / Encoder Telemetry
    val actualWidth: Int = 1080,
    val actualHeight: Int = 1920,
    val actualFps: Int = 60,
    val bitrateMbps: Int = 8,
    val encoderLabel: String = "H.264 AVC",

    // Mic Live Meters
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
                renderedFps = 0,
                micDbNormalized = 0f,
                micLeftNormalized = 0f,
                micRightNormalized = 0f,
                micPeakNormalized = 0f,
                micPeakLeftNormalized = 0f,
                micPeakRightNormalized = 0f,
                micDbValue = -60f,
                sysLeftNormalized = 0f,
                sysRightNormalized = 0f,
                sysPeakLeftNormalized = 0f,
                sysPeakRightNormalized = 0f,
                sysDbValue = -60f,
                isSysAudioActive = false,
                masterLeftNormalized = 0f,
                masterRightNormalized = 0f,
                masterPeakLeftNormalized = 0f,
                masterPeakRightNormalized = 0f,
                masterDbValue = -60f,
                signalStatus = SignalStatus.OFF,
                isMicActive = false,
                droppedFrames = 0,
                lastSavedMessage = savedMessage,
                lastErrorMessage = errorMessage
            )
        }
    }
}
