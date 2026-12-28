package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Output
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoSettings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.capture.DeviceCapabilities
import com.example.capture.WidgetRecordingVisibility
import com.example.data.ResolutionPreset
import com.example.data.StudioSettings
import com.example.input.ConnectedPeripheral
import com.example.input.HotkeyAction
import com.example.input.HotkeyBinding
import com.example.input.HotkeyCaptureBridge
import com.example.ui.StudioUiState
import com.example.ui.components.FloatingWidgetAndroidNote
import com.example.ui.components.FloatingWidgetModeOptionList
import com.example.ui.components.HotkeysPanelContent
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyEmerald
import com.example.ui.theme.TextOnAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: StudioSettings,
    uiState: StudioUiState,
    isFloatingWidgetVisible: Boolean,
    connectedPeripherals: List<ConnectedPeripheral>,
    hotkeyBindings: Map<HotkeyAction, HotkeyBinding?>,
    onToggleFloatingWidget: () -> Unit,
    onUpdateSettings: ((StudioSettings) -> StudioSettings) -> Unit,
    onSetWidgetVisibilityMode: (WidgetRecordingVisibility) -> Unit,
    onBindHotkey: (HotkeyAction, HotkeyBinding?) -> Unit,
    onResetHotkeys: () -> Unit,
    onOptimizeDevice: () -> Unit,
    onApplyRedmiNote12: () -> Unit,
    onTestRtmp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val codecs = remember { DeviceCapabilities.inspectCodecs() }
    val hardware = remember(context) { DeviceCapabilities.inspectDevice(context) }
    var showStreamKey by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { HotkeyCaptureBridge.isTextInputFocused = false }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Profile: ${settings.activeProfileName} • ${settings.resolutionPreset.label} @ ${settings.fps} fps",
                    style = MonoMetricStyle,
                    color = TallyCyan
                )
            }
        }

        // AUTO OPTIMIZE FOR CURRENT DEVICE & REDMI NOTE 12 4G
        item {
            SettingsCard(title = "Device Optimization", icon = Icons.Rounded.AutoFixHigh) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioVoid)
                        .border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = TallyCyan,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = hardware.displayName,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = String.format(
                                java.util.Locale.US,
                                "%.1f GB RAM • %d×%d %dHz • %s",
                                hardware.totalRamGb,
                                hardware.screenWidth,
                                hardware.screenHeight,
                                hardware.refreshRateHz,
                                if (hardware.hasHardwareH264) "HW H.264" else "SW Codec"
                            ),
                            style = MonoMetricStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onOptimizeDevice,
                    colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("optimize_device_button")
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Optimize for This Device", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onApplyRedmiNote12,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("redmi_note_12_preset_button")
                ) {
                    Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = TallyEmerald, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Apply Redmi Note 12 4G Safe Mode", color = TallyEmerald)
                }

                Text(
                    text = "Redmi Note 12 4G mode tunes Snapdragon 685 for zero-drop recording: 1080p • 30 fps • 6 Mbps H.264 AVC • NV12 • CBR • Single View.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                uiState.lastOptimizationMessage?.let { msg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = TallyEmerald,
                            modifier = Modifier.size(18.dp).padding(top = 1.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // FLOATING WIDGET OPTIONS WITH DESCRIPTIONS
        item {
            val currentMode = remember(settings.widgetVisibilityMode) {
                runCatching { WidgetRecordingVisibility.valueOf(settings.widgetVisibilityMode) }
                    .getOrDefault(WidgetRecordingVisibility.AUTO_HIDE)
            }
            SettingsCard(title = "Floating Widget", icon = Icons.Rounded.PictureInPictureAlt) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Show Floating Bubble", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Draggable quick-control pill with Record/Stop, Pause, and one-tap green/red Mic Mute over any app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isFloatingWidgetVisible,
                        onCheckedChange = { onToggleFloatingWidget() },
                        modifier = Modifier.testTag("settings_floating_widget_switch")
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "While Recording",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FloatingWidgetModeOptionList(
                    selectedMode = currentMode,
                    onSelectMode = onSetWidgetVisibilityMode
                )

                FloatingWidgetAndroidNote()
            }
        }

        // KEYBOARD & MOUSE HOTKEYS (OBS STUDIO STYLE)
        item {
            SettingsCard(title = "Hotkeys (Keyboard & Mouse)", icon = Icons.Rounded.Keyboard) {
                HotkeysPanelContent(
                    peripherals = connectedPeripherals,
                    hotkeysEnabled = settings.hotkeysEnabled,
                    bindings = hotkeyBindings,
                    onToggleEnabled = { enabled ->
                        onUpdateSettings { it.copy(hotkeysEnabled = enabled) }
                    },
                    onBindAction = onBindHotkey,
                    onResetDefaults = onResetHotkeys
                )
            }
        }

        // ONE-TAP QUICK PRESETS
        item {
            SettingsCard(title = "Quick Presets", icon = Icons.Rounded.VideoSettings) {
                Text(
                    text = "Choose a ready-made setup — no manual tweaking required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(
                        Triple("Small Files", ResolutionPreset.HD_720 to 30, 4),
                        Triple("Everyday HD", ResolutionPreset.FHD_1080 to 30, 6),
                        Triple("Gaming 60fps", ResolutionPreset.FHD_1080 to 60, 10),
                        Triple("Ultra Crisp", ResolutionPreset.QHD_1440 to 60, 16)
                    )
                    presets.forEach { (label, resFps, mbps) ->
                        val (res, fps) = resFps
                        val active = settings.resolutionPreset == res && settings.fps == fps
                        FilterChip(
                            selected = active,
                            onClick = {
                                onUpdateSettings {
                                    it.copy(resolutionPreset = res, fps = fps, videoBitrateMbps = mbps)
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }

        // GENERAL
        item {
            SettingsCard(title = "General", icon = Icons.Rounded.Settings) {
                SettingsSwitch(
                    title = "Studio Mode (Dual Pane)",
                    subtitle = "Show separate Preview & Program monitors with Transition bar",
                    checked = settings.studioModeEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(studioModeEnabled = v) } }
                )
                SettingsSwitch(
                    title = "Midnight OLED Surface",
                    subtitle = "Deepen studio panels to pure black",
                    checked = settings.midnightMode,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(midnightMode = v) } }
                )
                SettingsSwitch(
                    title = "Keep Screen On",
                    subtitle = "Prevent display sleep while studio workspace is open",
                    checked = settings.keepScreenOn,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(keepScreenOn = v) } }
                )
                Spacer(Modifier.height(4.dp))
                Text("Countdown Before Recording", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 3, 5, 10).forEach { sec ->
                        FilterChip(
                            selected = settings.countdownSeconds == sec,
                            onClick = { onUpdateSettings { it.copy(countdownSeconds = sec) } },
                            label = { Text(if (sec == 0) "Off" else "${sec}s") }
                        )
                    }
                }
            }
        }

        // VIDEO
        item {
            SettingsCard(title = "Video", icon = Icons.Rounded.VideoSettings) {
                Text("Output Resolution", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResolutionPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.resolutionPreset == preset,
                            onClick = { onUpdateSettings { it.copy(resolutionPreset = preset) } },
                            label = { Text(preset.label) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Frame Rate (FPS)", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 48, 60).forEach { fps ->
                        FilterChip(
                            selected = settings.fps == fps,
                            onClick = { onUpdateSettings { it.copy(fps = fps) } },
                            label = { Text("$fps FPS") }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Downscale Filter", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Bilinear", "Bicubic", "Lanczos").forEach { filter ->
                        FilterChip(
                            selected = settings.downscaleFilter == filter,
                            onClick = { onUpdateSettings { it.copy(downscaleFilter = filter) } },
                            label = { Text(filter) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Color Format", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("NV12", "YUV420").forEach { fmt ->
                        FilterChip(
                            selected = settings.colorFormat == fmt,
                            onClick = { onUpdateSettings { it.copy(colorFormat = fmt) } },
                            label = { Text(fmt) }
                        )
                    }
                }
            }
        }

        // OUTPUT & ENCODER
        item {
            SettingsCard(title = "Output & Recording", icon = Icons.Rounded.Output) {
                Text("Video Encoder", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("H.264 AVC", "H.265 HEVC").forEach { enc ->
                        FilterChip(
                            selected = settings.encoder == enc,
                            onClick = { onUpdateSettings { it.copy(encoder = enc) } },
                            label = { Text(enc) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Rate Control", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("CBR", "VBR").forEach { rc ->
                        FilterChip(
                            selected = settings.rateControl == rc,
                            onClick = { onUpdateSettings { it.copy(rateControl = rc) } },
                            label = { Text(rc) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Video Bitrate", style = MaterialTheme.typography.bodyMedium)
                    Text("${settings.videoBitrateMbps} Mbps", style = MonoMetricStyle, color = TallyCyan)
                }
                Slider(
                    value = settings.videoBitrateMbps.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(videoBitrateMbps = v.toInt()) } },
                    valueRange = 2f..24f,
                    steps = 21
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Replay Buffer Window", style = MaterialTheme.typography.bodyMedium)
                    Text("${settings.replayBufferSec} sec", style = MonoMetricStyle, color = TallyCyan)
                }
                Slider(
                    value = settings.replayBufferSec.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(replayBufferSec = v.toInt()) } },
                    valueRange = 15f..120f
                )
                SettingsSwitch(
                    title = "Record Microphone Audio",
                    subtitle = "Capture live commentary track alongside video",
                    checked = settings.captureMic,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(captureMic = v) } }
                )
            }
        }

        // AUDIO
        item {
            SettingsCard(title = "Audio", icon = Icons.Rounded.Audiotrack) {
                Text("Sample Rate", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(44100, 48000).forEach { hz ->
                        FilterChip(
                            selected = settings.sampleRateHz == hz,
                            onClick = { onUpdateSettings { it.copy(sampleRateHz = hz) } },
                            label = { Text(if (hz == 48000) "48 kHz" else "44.1 kHz") }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Channels", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Stereo", "Mono").forEach { ch ->
                        FilterChip(
                            selected = settings.audioChannels == ch,
                            onClick = { onUpdateSettings { it.copy(audioChannels = ch) } },
                            label = { Text(ch) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("AAC Audio Bitrate", style = MaterialTheme.typography.bodyMedium)
                    Text("${settings.audioBitrateKbps} kbps", style = MonoMetricStyle, color = TallyCyan)
                }
                Slider(
                    value = settings.audioBitrateKbps.toFloat(),
                    onValueChange = { v -> onUpdateSettings { it.copy(audioBitrateKbps = (v.toInt() / 32) * 32) } },
                    valueRange = 64f..320f
                )
            }
        }

        // STREAM (RTMP/SRT Config + real TCP reachability check)
        item {
            SettingsCard(title = "Stream Endpoint", icon = Icons.Rounded.Podcasts) {
                Text(
                    text = "Configure your RTMP/SRT ingest server and verify network reachability directly from your device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Custom RTMP", "YouTube", "Twitch", "Kick", "Facebook Live").forEach { svc ->
                        FilterChip(
                            selected = settings.streamService == svc,
                            onClick = {
                                val defaultUrl = when (svc) {
                                    "YouTube" -> "rtmp://a.rtmp.youtube.com/live2"
                                    "Twitch" -> "rtmp://live.twitch.tv/app"
                                    "Facebook Live" -> "rtmps://live-api-s.facebook.com:443/rtmp/"
                                    else -> settings.streamServerUrl
                                }
                                onUpdateSettings { it.copy(streamService = svc, streamServerUrl = defaultUrl) }
                            },
                            label = { Text(svc) }
                        )
                    }
                }
                OutlinedTextField(
                    value = settings.streamServerUrl,
                    onValueChange = { url -> onUpdateSettings { it.copy(streamServerUrl = url) } },
                    label = { Text("Server URL") },
                    placeholder = { Text("rtmp://live.example.com/app") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { HotkeyCaptureBridge.isTextInputFocused = it.isFocused }
                        .testTag("stream_server_url_input")
                )
                OutlinedTextField(
                    value = settings.streamKey,
                    onValueChange = { key -> onUpdateSettings { it.copy(streamKey = key) } },
                    label = { Text("Stream Key") },
                    singleLine = true,
                    visualTransformation = if (showStreamKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showStreamKey = !showStreamKey }) {
                            Icon(
                                imageVector = if (showStreamKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle stream key visibility"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { HotkeyCaptureBridge.isTextInputFocused = it.isFocused }
                )
                SettingsSwitch(
                    title = "Low-Latency Mode",
                    subtitle = "Prioritize tighter keyframe pacing for live ingest",
                    checked = settings.lowLatencyMode,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(lowLatencyMode = v) } }
                )
                Button(
                    onClick = onTestRtmp,
                    enabled = !uiState.rtmpCheckInProgress,
                    colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_rtmp_button")
                ) {
                    if (uiState.rtmpCheckInProgress) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = TextOnAccent, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("Test Endpoint Connection")
                }
                uiState.rtmpStatusMessage?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioVoid)
                            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(8.dp))
                            .padding(10.dp)
                    ) {
                        Text(msg, style = MonoMetricStyle, color = if (msg.contains("reachable", true)) TallyEmerald else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }

        // HARDWARE CAPABILITIES / ABOUT
        item {
            SettingsCard(title = "About & Hardware Codecs", icon = Icons.Rounded.Info) {
                Text("DualScreen v1.0.0", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Local MediaProjection screen recorder & OBS-style scene compositor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "H.264 Encoders: ${codecs.h264Encoders.size} available",
                    style = MonoMetricStyle,
                    color = TallyEmerald
                )
                Text(
                    text = codecs.h264Encoders.take(3).joinToString(", ").ifEmpty { "None reported" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "H.265/HEVC Encoders: ${codecs.hevcEncoders.size} available",
                    style = MonoMetricStyle,
                    color = if (codecs.hevcEncoders.isNotEmpty()) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "AAC Audio Encoders: ${codecs.aacEncoders.size} available",
                    style = MonoMetricStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StudioSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = TallyCyan)
            }
            content()
        }
    }
}

@Composable
private fun SettingsSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
