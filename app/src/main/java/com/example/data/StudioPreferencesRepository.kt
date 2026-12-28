package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dualscreen_settings"
)

data class StudioSettings(
    // General
    val studioModeEnabled: Boolean = false,
    val midnightMode: Boolean = false,
    val countdownSeconds: Int = 3,
    val confirmOnStop: Boolean = false,
    val keepScreenOn: Boolean = true,
    val autoStopOnScreenOff: Boolean = true,
    val widgetVisibilityMode: String = "AUTO_HIDE",
    val activeProfileName: String = "Default 1080p60",
    // Video
    val resolutionPreset: ResolutionPreset = ResolutionPreset.FHD_1080,
    val fps: Int = 60,
    val orientation: String = "Auto",
    val downscaleFilter: String = "Bicubic",
    val colorFormat: String = "NV12",
    // Output
    val encoder: String = "H.264 AVC",
    val rateControl: String = "CBR",
    val videoBitrateMbps: Int = 8,
    val keyframeIntervalSec: Int = 2,
    val replayBufferSec: Int = 30,
    val captureMic: Boolean = true,
    val captureInternalAudio: Boolean = true,
    // Audio
    val sampleRateHz: Int = 48000,
    val audioChannels: String = "Stereo",
    val audioBitrateKbps: Int = 192,
    // Stream
    val streamService: String = "Custom RTMP",
    val streamServerUrl: String = "",
    val streamKey: String = "",
    val lowLatencyMode: Boolean = true,
    // Transitions
    val transitionType: TransitionType = TransitionType.FADE,
    val transitionDurationMs: Int = 350,
    // Active scene tracking
    val previewSceneId: Long = 0L,
    val programSceneId: Long = 0L
)

class StudioPreferencesRepository(private val context: Context) {

    private object Keys {
        val STUDIO_MODE = booleanPreferencesKey("studio_mode")
        val MIDNIGHT_MODE = booleanPreferencesKey("midnight_mode")
        val COUNTDOWN_SEC = intPreferencesKey("countdown_sec")
        val CONFIRM_ON_STOP = booleanPreferencesKey("confirm_on_stop")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val AUTO_STOP_SCREEN_OFF = booleanPreferencesKey("auto_stop_screen_off")
        val WIDGET_VISIBILITY = stringPreferencesKey("widget_visibility")
        val PROFILE_NAME = stringPreferencesKey("profile_name")
        val RESOLUTION = stringPreferencesKey("resolution")
        val FPS = intPreferencesKey("fps")
        val ORIENTATION = stringPreferencesKey("orientation")
        val DOWNSCALE_FILTER = stringPreferencesKey("downscale_filter")
        val COLOR_FORMAT = stringPreferencesKey("color_format")
        val ENCODER = stringPreferencesKey("encoder")
        val RATE_CONTROL = stringPreferencesKey("rate_control")
        val VIDEO_BITRATE_MBPS = intPreferencesKey("video_bitrate_mbps")
        val KEYFRAME_SEC = intPreferencesKey("keyframe_sec")
        val REPLAY_BUFFER_SEC = intPreferencesKey("replay_buffer_sec")
        val CAPTURE_MIC = booleanPreferencesKey("capture_mic")
        val CAPTURE_INTERNAL = booleanPreferencesKey("capture_internal")
        val SAMPLE_RATE = intPreferencesKey("sample_rate")
        val AUDIO_CHANNELS = stringPreferencesKey("audio_channels")
        val AUDIO_BITRATE_KBPS = intPreferencesKey("audio_bitrate_kbps")
        val STREAM_SERVICE = stringPreferencesKey("stream_service")
        val STREAM_SERVER_URL = stringPreferencesKey("stream_server_url")
        val STREAM_KEY = stringPreferencesKey("stream_key")
        val LOW_LATENCY = booleanPreferencesKey("low_latency")
        val TRANSITION_TYPE = stringPreferencesKey("transition_type")
        val TRANSITION_DURATION_MS = intPreferencesKey("transition_duration_ms")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        StudioSettings(
            studioModeEnabled = prefs[Keys.STUDIO_MODE] ?: true,
            midnightMode = prefs[Keys.MIDNIGHT_MODE] ?: false,
            countdownSeconds = prefs[Keys.COUNTDOWN_SEC] ?: 3,
            confirmOnStop = prefs[Keys.CONFIRM_ON_STOP] ?: false,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            autoStopOnScreenOff = prefs[Keys.AUTO_STOP_SCREEN_OFF] ?: true,
            widgetVisibilityMode = prefs[Keys.WIDGET_VISIBILITY] ?: "AUTO_HIDE",
            activeProfileName = prefs[Keys.PROFILE_NAME] ?: "Default 1080p60",
            resolutionPreset = runCatching {
                ResolutionPreset.valueOf(prefs[Keys.RESOLUTION] ?: ResolutionPreset.FHD_1080.name)
            }.getOrDefault(ResolutionPreset.FHD_1080),
            fps = prefs[Keys.FPS] ?: 60,
            orientation = prefs[Keys.ORIENTATION] ?: "Auto",
            downscaleFilter = prefs[Keys.DOWNSCALE_FILTER] ?: "Bicubic",
            colorFormat = prefs[Keys.COLOR_FORMAT] ?: "NV12",
            encoder = prefs[Keys.ENCODER] ?: "H.264 AVC",
            rateControl = prefs[Keys.RATE_CONTROL] ?: "CBR",
            videoBitrateMbps = prefs[Keys.VIDEO_BITRATE_MBPS] ?: 8,
            keyframeIntervalSec = prefs[Keys.KEYFRAME_SEC] ?: 2,
            replayBufferSec = prefs[Keys.REPLAY_BUFFER_SEC] ?: 30,
            captureMic = prefs[Keys.CAPTURE_MIC] ?: true,
            captureInternalAudio = prefs[Keys.CAPTURE_INTERNAL] ?: true,
            sampleRateHz = prefs[Keys.SAMPLE_RATE] ?: 48000,
            audioChannels = prefs[Keys.AUDIO_CHANNELS] ?: "Stereo",
            audioBitrateKbps = prefs[Keys.AUDIO_BITRATE_KBPS] ?: 192,
            streamService = prefs[Keys.STREAM_SERVICE] ?: "Custom RTMP",
            streamServerUrl = prefs[Keys.STREAM_SERVER_URL] ?: "",
            streamKey = prefs[Keys.STREAM_KEY] ?: "",
            lowLatencyMode = prefs[Keys.LOW_LATENCY] ?: true,
            transitionType = runCatching {
                TransitionType.valueOf(prefs[Keys.TRANSITION_TYPE] ?: TransitionType.FADE.name)
            }.getOrDefault(TransitionType.FADE),
            transitionDurationMs = prefs[Keys.TRANSITION_DURATION_MS] ?: 350
        )
    }

    suspend fun update(transform: (StudioSettings) -> StudioSettings) {
        context.studioDataStore.edit { prefs ->
            val current = StudioSettings(
                studioModeEnabled = prefs[Keys.STUDIO_MODE] ?: false,
                midnightMode = prefs[Keys.MIDNIGHT_MODE] ?: false,
                countdownSeconds = prefs[Keys.COUNTDOWN_SEC] ?: 3,
                confirmOnStop = prefs[Keys.CONFIRM_ON_STOP] ?: false,
                keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
                autoStopOnScreenOff = prefs[Keys.AUTO_STOP_SCREEN_OFF] ?: true,
                widgetVisibilityMode = prefs[Keys.WIDGET_VISIBILITY] ?: "AUTO_HIDE",
                activeProfileName = prefs[Keys.PROFILE_NAME] ?: "Default 1080p60",
                resolutionPreset = runCatching {
                    ResolutionPreset.valueOf(prefs[Keys.RESOLUTION] ?: ResolutionPreset.FHD_1080.name)
                }.getOrDefault(ResolutionPreset.FHD_1080),
                fps = prefs[Keys.FPS] ?: 60,
                orientation = prefs[Keys.ORIENTATION] ?: "Auto",
                downscaleFilter = prefs[Keys.DOWNSCALE_FILTER] ?: "Bicubic",
                colorFormat = prefs[Keys.COLOR_FORMAT] ?: "NV12",
                encoder = prefs[Keys.ENCODER] ?: "H.264 AVC",
                rateControl = prefs[Keys.RATE_CONTROL] ?: "CBR",
                videoBitrateMbps = prefs[Keys.VIDEO_BITRATE_MBPS] ?: 8,
                keyframeIntervalSec = prefs[Keys.KEYFRAME_SEC] ?: 2,
                replayBufferSec = prefs[Keys.REPLAY_BUFFER_SEC] ?: 30,
                captureMic = prefs[Keys.CAPTURE_MIC] ?: true,
                captureInternalAudio = prefs[Keys.CAPTURE_INTERNAL] ?: true,
                sampleRateHz = prefs[Keys.SAMPLE_RATE] ?: 48000,
                audioChannels = prefs[Keys.AUDIO_CHANNELS] ?: "Stereo",
                audioBitrateKbps = prefs[Keys.AUDIO_BITRATE_KBPS] ?: 192,
                streamService = prefs[Keys.STREAM_SERVICE] ?: "Custom RTMP",
                streamServerUrl = prefs[Keys.STREAM_SERVER_URL] ?: "",
                streamKey = prefs[Keys.STREAM_KEY] ?: "",
                lowLatencyMode = prefs[Keys.LOW_LATENCY] ?: true,
                transitionType = runCatching {
                    TransitionType.valueOf(prefs[Keys.TRANSITION_TYPE] ?: TransitionType.FADE.name)
                }.getOrDefault(TransitionType.FADE),
                transitionDurationMs = prefs[Keys.TRANSITION_DURATION_MS] ?: 350
            )
            val next = transform(current)
            prefs[Keys.STUDIO_MODE] = next.studioModeEnabled
            prefs[Keys.MIDNIGHT_MODE] = next.midnightMode
            prefs[Keys.COUNTDOWN_SEC] = next.countdownSeconds
            prefs[Keys.CONFIRM_ON_STOP] = next.confirmOnStop
            prefs[Keys.KEEP_SCREEN_ON] = next.keepScreenOn
            prefs[Keys.AUTO_STOP_SCREEN_OFF] = next.autoStopOnScreenOff
            prefs[Keys.WIDGET_VISIBILITY] = next.widgetVisibilityMode
            prefs[Keys.PROFILE_NAME] = next.activeProfileName
            prefs[Keys.RESOLUTION] = next.resolutionPreset.name
            prefs[Keys.FPS] = next.fps
            prefs[Keys.ORIENTATION] = next.orientation
            prefs[Keys.DOWNSCALE_FILTER] = next.downscaleFilter
            prefs[Keys.COLOR_FORMAT] = next.colorFormat
            prefs[Keys.ENCODER] = next.encoder
            prefs[Keys.RATE_CONTROL] = next.rateControl
            prefs[Keys.VIDEO_BITRATE_MBPS] = next.videoBitrateMbps
            prefs[Keys.KEYFRAME_SEC] = next.keyframeIntervalSec
            prefs[Keys.REPLAY_BUFFER_SEC] = next.replayBufferSec
            prefs[Keys.CAPTURE_MIC] = next.captureMic
            prefs[Keys.CAPTURE_INTERNAL] = next.captureInternalAudio
            prefs[Keys.SAMPLE_RATE] = next.sampleRateHz
            prefs[Keys.AUDIO_CHANNELS] = next.audioChannels
            prefs[Keys.AUDIO_BITRATE_KBPS] = next.audioBitrateKbps
            prefs[Keys.STREAM_SERVICE] = next.streamService
            prefs[Keys.STREAM_SERVER_URL] = next.streamServerUrl
            prefs[Keys.STREAM_KEY] = next.streamKey
            prefs[Keys.LOW_LATENCY] = next.lowLatencyMode
            prefs[Keys.TRANSITION_TYPE] = next.transitionType.name
            prefs[Keys.TRANSITION_DURATION_MS] = next.transitionDurationMs
        }
    }
}
