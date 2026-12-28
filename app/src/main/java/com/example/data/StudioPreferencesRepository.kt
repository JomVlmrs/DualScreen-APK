package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.plugins.ObsPluginConfig
import com.example.plugins.VideoLutPreset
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
    // Hotkeys (Keyboard & Mouse OBS-style bindings)
    val hotkeysEnabled: Boolean = true,
    val hotkeyBindingsRaw: String = "",
    // OBS Plugins & WebSocket Bridge
    val pluginConfig: ObsPluginConfig = ObsPluginConfig(),
    val defaultSceneSeeded: Boolean = false,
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
        val HOTKEYS_ENABLED = booleanPreferencesKey("hotkeys_enabled")
        val HOTKEY_BINDINGS = stringPreferencesKey("hotkey_bindings_raw")
        val PLUGIN_HIGH_PASS = booleanPreferencesKey("plugin_voice_high_pass")
        val PLUGIN_VOICE_EQ = booleanPreferencesKey("plugin_voice_clarity_eq")
        val PLUGIN_AUTO_DUCK = booleanPreferencesKey("plugin_auto_duck")
        val PLUGIN_LUT = stringPreferencesKey("plugin_video_lut")
        val PLUGIN_VIGNETTE = floatPreferencesKey("plugin_vignette")
        val OBS_WS_HOST = stringPreferencesKey("obs_ws_host")
        val OBS_WS_PORT = intPreferencesKey("obs_ws_port")
        val OBS_WS_PASS = stringPreferencesKey("obs_ws_password")
        val OBS_SYNC_MUTE = booleanPreferencesKey("obs_sync_mute")
        val OBS_SYNC_REC = booleanPreferencesKey("obs_sync_rec")
        val DEFAULT_SCENE_SEEDED = booleanPreferencesKey("default_scene_seeded")
    }

    private fun readSettings(prefs: Preferences): StudioSettings = StudioSettings(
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
        transitionDurationMs = prefs[Keys.TRANSITION_DURATION_MS] ?: 350,
        hotkeysEnabled = prefs[Keys.HOTKEYS_ENABLED] ?: true,
        hotkeyBindingsRaw = prefs[Keys.HOTKEY_BINDINGS] ?: "",
        pluginConfig = ObsPluginConfig(
            voiceHighPassEnabled = prefs[Keys.PLUGIN_HIGH_PASS] ?: true,
            voiceClarityEqEnabled = prefs[Keys.PLUGIN_VOICE_EQ] ?: true,
            storytellingAutoDuckEnabled = prefs[Keys.PLUGIN_AUTO_DUCK] ?: true,
            videoLutPreset = VideoLutPreset.fromId(prefs[Keys.PLUGIN_LUT]),
            vignetteStrength = (prefs[Keys.PLUGIN_VIGNETTE] ?: 0f).coerceIn(0f, 0.75f),
            obsWsHost = prefs[Keys.OBS_WS_HOST] ?: "192.168.1.100",
            obsWsPort = prefs[Keys.OBS_WS_PORT] ?: 4455,
            obsWsPassword = prefs[Keys.OBS_WS_PASS] ?: "",
            syncMuteWithObs = prefs[Keys.OBS_SYNC_MUTE] ?: true,
            syncRecordWithObs = prefs[Keys.OBS_SYNC_REC] ?: false
        ),
        defaultSceneSeeded = prefs[Keys.DEFAULT_SCENE_SEEDED] ?: false
    )

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map(::readSettings)

    suspend fun update(transform: (StudioSettings) -> StudioSettings) {
        context.studioDataStore.edit { prefs ->
            val current = readSettings(prefs)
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
            prefs[Keys.HOTKEYS_ENABLED] = next.hotkeysEnabled
            prefs[Keys.HOTKEY_BINDINGS] = next.hotkeyBindingsRaw
            prefs[Keys.PLUGIN_HIGH_PASS] = next.pluginConfig.voiceHighPassEnabled
            prefs[Keys.PLUGIN_VOICE_EQ] = next.pluginConfig.voiceClarityEqEnabled
            prefs[Keys.PLUGIN_AUTO_DUCK] = next.pluginConfig.storytellingAutoDuckEnabled
            prefs[Keys.PLUGIN_LUT] = next.pluginConfig.videoLutPreset.id
            prefs[Keys.PLUGIN_VIGNETTE] = next.pluginConfig.vignetteStrength
            prefs[Keys.OBS_WS_HOST] = next.pluginConfig.obsWsHost
            prefs[Keys.OBS_WS_PORT] = next.pluginConfig.obsWsPort
            prefs[Keys.OBS_WS_PASS] = next.pluginConfig.obsWsPassword
            prefs[Keys.OBS_SYNC_MUTE] = next.pluginConfig.syncMuteWithObs
            prefs[Keys.OBS_SYNC_REC] = next.pluginConfig.syncRecordWithObs
            prefs[Keys.DEFAULT_SCENE_SEEDED] = next.defaultSceneSeeded
        }
    }
}
