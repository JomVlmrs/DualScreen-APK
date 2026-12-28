package com.example.plugins

enum class VideoLutPreset(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val saturation: Float,
    val contrast: Float,
    val warmth: Float,
    val brightness: Float
) {
    NATURAL(
        id = "NATURAL",
        displayName = "Natural",
        subtitle = "True-to-screen capture",
        saturation = 1.0f,
        contrast = 1.0f,
        warmth = 0.0f,
        brightness = 0.0f
    ),
    YOUTUBE_POP(
        id = "YOUTUBE_POP",
        displayName = "YouTube Pop",
        subtitle = "Crisp contrast + vibrant gameplay color",
        saturation = 1.24f,
        contrast = 1.12f,
        warmth = 0.02f,
        brightness = 0.02f
    ),
    CINEMATIC_WARM(
        id = "CINEMATIC_WARM",
        displayName = "Cinematic Warm",
        subtitle = "Rich storytelling warmth & depth",
        saturation = 1.10f,
        contrast = 1.08f,
        warmth = 0.08f,
        brightness = -0.01f
    ),
    STORY_NOIR(
        id = "STORY_NOIR",
        displayName = "Story Noir",
        subtitle = "Moody dramatic contrast for cutscenes",
        saturation = 0.72f,
        contrast = 1.20f,
        warmth = -0.04f,
        brightness = -0.02f
    ),
    CRISP_DAYLIGHT(
        id = "CRISP_DAYLIGHT",
        displayName = "Crisp Daylight",
        subtitle = "Clean lifted brightness & clarity",
        saturation = 1.06f,
        contrast = 1.05f,
        warmth = -0.01f,
        brightness = 0.04f
    );

    companion object {
        fun fromId(id: String?): VideoLutPreset =
            entries.firstOrNull { it.id == id } ?: NATURAL
    }
}

data class ObsPluginConfig(
    // OBS-compatible Audio DSP Plugins
    val voiceHighPassEnabled: Boolean = true,
    val voiceClarityEqEnabled: Boolean = true,
    val storytellingAutoDuckEnabled: Boolean = true,
    // OBS-compatible OpenGL Shader Plugins
    val videoLutPreset: VideoLutPreset = VideoLutPreset.NATURAL,
    val vignetteStrength: Float = 0f,
    // OBS WebSocket v5 Bridge
    val obsWsHost: String = "192.168.1.100",
    val obsWsPort: Int = 4455,
    val obsWsPassword: String = "",
    val syncMuteWithObs: Boolean = true,
    val syncRecordWithObs: Boolean = false
)

enum class ObsWsStatus(val label: String) {
    DISCONNECTED("Disconnected"),
    CONNECTING("Connecting…"),
    CONNECTED("OBS Linked"),
    ERROR("Connection Error")
}

data class ObsWsRuntimeState(
    val status: ObsWsStatus = ObsWsStatus.DISCONNECTED,
    val obsWebSocketVersion: String = "",
    val currentProgramScene: String = "",
    val remoteScenes: List<String> = emptyList(),
    val isRemoteRecording: Boolean = false,
    val isRemoteMicMuted: Boolean = false,
    val lastMessage: String = "Ready to pair with desktop OBS Studio (obs-websocket v5)"
)
