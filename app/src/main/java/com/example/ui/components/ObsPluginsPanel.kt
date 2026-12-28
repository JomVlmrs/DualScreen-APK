package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.input.HotkeyCaptureBridge
import com.example.plugins.InstalledLutProfile
import com.example.plugins.InstalledObsPlugin
import com.example.plugins.ObsPluginConfig
import com.example.plugins.ObsWsRuntimeState
import com.example.plugins.ObsWsStatus
import com.example.plugins.VideoLutPreset
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyAmber
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyEmerald
import com.example.ui.theme.TallyRed
import com.example.ui.theme.TextOnAccent
import kotlin.math.roundToInt

@Composable
fun ObsPluginsDockContent(
    pluginConfig: ObsPluginConfig,
    installedPlugins: List<InstalledObsPlugin>,
    obsWsState: ObsWsRuntimeState,
    onInstallPluginZip: (Uri) -> Unit,
    onTogglePluginEnabled: (String, Boolean) -> Unit,
    onUninstallPlugin: (String) -> Unit,
    onAddOverlayFromPlugin: (String, String) -> Unit,
    onApplyLutProfile: (InstalledLutProfile) -> Unit,
    onUpdatePluginConfig: ((ObsPluginConfig) -> ObsPluginConfig) -> Unit,
    onConnectObsWs: () -> Unit,
    onDisconnectObsWs: () -> Unit,
    onSyncObsRemote: () -> Unit,
    onTriggerObsRecordToggle: () -> Unit,
    onTriggerObsReplaySave: () -> Unit,
    onSelectObsRemoteScene: (String) -> Unit,
    onExportObsCollection: (Uri) -> Unit,
    onImportObsCollection: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    DisposableEffect(Unit) {
        onDispose { HotkeyCaptureBridge.isTextInputFocused = false }
    }

    val zipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onInstallPluginZip(uri)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportObsCollection(uri)
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportObsCollection(uri)
    }

    var hostText by remember { mutableStateOf(pluginConfig.obsWsHost) }
    var portText by remember { mutableStateOf(pluginConfig.obsWsPort.toString()) }
    var passwordText by remember { mutableStateOf(pluginConfig.obsWsPassword) }

    androidx.compose.runtime.LaunchedEffect(pluginConfig.obsWsHost, pluginConfig.obsWsPort, pluginConfig.obsWsPassword) {
        if (!HotkeyCaptureBridge.isTextInputFocused) {
            if (hostText != pluginConfig.obsWsHost) hostText = pluginConfig.obsWsHost
            if (portText != pluginConfig.obsWsPort.toString()) portText = pluginConfig.obsWsPort.toString()
            if (passwordText != pluginConfig.obsWsPassword) passwordText = pluginConfig.obsWsPassword
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Automatic .zip Plugin Installer Header Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioVoid)
                .border(1.dp, TallyCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(TallyCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderZip,
                        contentDescription = null,
                        tint = TallyCyan,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OBS Plugin Zip Installer",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Upload any OBS .zip pack — automatically extracts .cube LUTs, PNG/WebP overlays, audio presets & .json scenes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    zipPicker.launch(
                        arrayOf(
                            "application/zip",
                            "application/x-zip-compressed",
                            "application/octet-stream",
                            "*/*"
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("upload_plugin_zip_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Upload Plugin (.zip)", fontWeight = FontWeight.Bold)
            }
        }

        // 2. Installed Zip Plugins Manager
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Installed Plugins (${installedPlugins.size})", style = MaterialTheme.typography.titleSmall)
                if (installedPlugins.isNotEmpty()) {
                    Text(
                        text = "${installedPlugins.count { it.enabled }} active",
                        style = MonoMetricStyle.copy(fontSize = 10.sp),
                        color = TallyEmerald
                    )
                }
            }

            if (installedPlugins.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StudioVoid.copy(alpha = 0.65f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = "No .zip plugins uploaded yet. Tap Upload Plugin (.zip) to auto-install overlay packs, color LUTs, or OBS scene bundles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                installedPlugins.forEach { plugin ->
                    InstalledPluginCard(
                        plugin = plugin,
                        onToggleEnabled = { enabled -> onTogglePluginEnabled(plugin.id, enabled) },
                        onUninstall = { onUninstallPlugin(plugin.id) },
                        onAddOverlay = onAddOverlayFromPlugin,
                        onApplyLut = onApplyLutProfile
                    )
                }
            }
        }

        HorizontalDivider(color = StudioBorderSubtle)

        // 3. Built-in OBS Audio DSP Plugins
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = TallyEmerald, modifier = Modifier.size(18.dp))
                Text("Audio DSP Plugins (YouTube Voice)", style = MaterialTheme.typography.titleSmall)
            }

            PluginSwitchRow(
                title = "80Hz High-Pass Filter",
                subtitle = "Cuts handling thumps & low wind rumble on mic",
                checked = pluginConfig.voiceHighPassEnabled,
                onCheckedChange = { v -> onUpdatePluginConfig { it.copy(voiceHighPassEnabled = v) } },
                testTag = "plugin_hpf_switch"
            )
            PluginSwitchRow(
                title = "Voice Clarity EQ",
                subtitle = "Adds crisp broadcast presence boost for narration",
                checked = pluginConfig.voiceClarityEqEnabled,
                onCheckedChange = { v -> onUpdatePluginConfig { it.copy(voiceClarityEqEnabled = v) } },
                testTag = "plugin_clarity_eq_switch"
            )
            PluginSwitchRow(
                title = "Storytelling Auto-Duck (-8dB)",
                subtitle = "Ducks game audio automatically while you speak",
                checked = pluginConfig.storytellingAutoDuckEnabled,
                onCheckedChange = { v -> onUpdatePluginConfig { it.copy(storytellingAutoDuckEnabled = v) } },
                testTag = "plugin_autoduck_switch"
            )
        }

        HorizontalDivider(color = StudioBorderSubtle)

        // 4. OpenGL ES Video Shader LUT & Vignette Plugins
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(18.dp))
                Text("OpenGL Video Shader LUTs", style = MaterialTheme.typography.titleSmall)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VideoLutPreset.entries.forEach { preset ->
                    val selected = pluginConfig.videoLutPreset == preset
                    Surface(
                        onClick = { onUpdatePluginConfig { it.copy(videoLutPreset = preset) } },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else StudioVoid,
                        modifier = Modifier
                            .height(48.dp)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) TallyCyan else StudioBorderSubtle,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .testTag("lut_preset_${preset.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(lutSwatchColor(preset))
                            )
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) TallyCyan else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Cinema Vignette", style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = "${(pluginConfig.vignetteStrength * 100f).roundToInt()}%",
                        style = MonoMetricStyle,
                        color = TallyCyan
                    )
                }
                Slider(
                    value = pluginConfig.vignetteStrength.coerceIn(0f, 0.75f),
                    onValueChange = { v -> onUpdatePluginConfig { it.copy(vignetteStrength = v) } },
                    valueRange = 0f..0.75f
                )
            }
        }

        HorizontalDivider(color = StudioBorderSubtle)

        // 5. OBS Studio Scene Collection (.json) Portable Compatibility
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = TallyAmber, modifier = Modifier.size(18.dp))
                Text("OBS Scene Collection (.json)", style = MaterialTheme.typography.titleSmall)
            }
            Text(
                text = "Import or export portable OBS Studio JSON layouts between desktop OBS and mobile.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("import_obs_json_button")
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Import .json", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { exportJsonLauncher.launch("dualscreen_obs_scenes.json") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_obs_json_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Export .json", maxLines = 1)
                }
            }
        }

        HorizontalDivider(color = StudioBorderSubtle)

        // 6. Desktop OBS Studio WebSocket v5 Bridge
        ObsWebSocketSection(
            pluginConfig = pluginConfig,
            obsWsState = obsWsState,
            hostText = hostText,
            portText = portText,
            passwordText = passwordText,
            onHostChange = {
                hostText = it
                onUpdatePluginConfig { cfg -> cfg.copy(obsWsHost = it.trim()) }
            },
            onPortChange = {
                portText = it.filter { ch -> ch.isDigit() }
                val parsed = portText.toIntOrNull()
                if (parsed != null && parsed in 1..65535) {
                    onUpdatePluginConfig { cfg -> cfg.copy(obsWsPort = parsed) }
                }
            },
            onPasswordChange = {
                passwordText = it
                onUpdatePluginConfig { cfg -> cfg.copy(obsWsPassword = it) }
            },
            onToggleSyncMute = { v -> onUpdatePluginConfig { it.copy(syncMuteWithObs = v) } },
            onToggleSyncRecord = { v -> onUpdatePluginConfig { it.copy(syncRecordWithObs = v) } },
            onConnectObsWs = onConnectObsWs,
            onDisconnectObsWs = onDisconnectObsWs,
            onSyncObsRemote = onSyncObsRemote,
            onTriggerObsRecordToggle = onTriggerObsRecordToggle,
            onTriggerObsReplaySave = onTriggerObsReplaySave,
            onSelectObsRemoteScene = onSelectObsRemoteScene
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstalledPluginCard(
    plugin: InstalledObsPlugin,
    onToggleEnabled: (Boolean) -> Unit,
    onUninstall: () -> Unit,
    onAddOverlay: (String, String) -> Unit,
    onApplyLut: (InstalledLutProfile) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StudioVoid,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (plugin.enabled) TallyCyan.copy(alpha = 0.45f) else StudioBorderSubtle,
                RoundedCornerShape(12.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = plugin.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        BadgeChip(label = plugin.category.uppercase(), color = TallyCyan)
                    }
                    Text(
                        text = "v${plugin.version} • ${plugin.author} • ${plugin.summaryText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Switch(
                    checked = plugin.enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("plugin_toggle_${plugin.id}")
                )

                IconButton(
                    onClick = onUninstall,
                    modifier = Modifier.testTag("plugin_uninstall_${plugin.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Uninstall ${plugin.name}",
                        tint = TallyRed
                    )
                }
            }

            if (plugin.enabled && plugin.overlayPaths.isNotEmpty()) {
                Text(
                    text = "Tap an extracted overlay to drop onto your active scene:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    plugin.overlayPaths.forEachIndexed { idx, path ->
                        val rawName = Uri.parse(path).lastPathSegment?.substringAfter('_', "Overlay ${idx + 1}")
                            ?: "Overlay ${idx + 1}"
                        Surface(
                            onClick = { onAddOverlay(path, rawName) },
                            shape = RoundedCornerShape(8.dp),
                            color = StudioSurfaceElevated,
                            modifier = Modifier
                                .height(48.dp)
                                .border(1.dp, StudioBorderSubtle, RoundedCornerShape(8.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AsyncImage(
                                    model = Uri.parse(path),
                                    contentDescription = rawName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(StudioSurface)
                                )
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(15.dp))
                                Text(
                                    text = rawName.substringBeforeLast('.').take(16),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (plugin.enabled && plugin.lutProfiles.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    plugin.lutProfiles.forEach { lut ->
                        Surface(
                            onClick = { onApplyLut(lut) },
                            shape = RoundedCornerShape(8.dp),
                            color = StudioSurfaceElevated,
                            modifier = Modifier
                                .height(48.dp)
                                .border(1.dp, TallyCyan.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(15.dp))
                                Text("Apply ${lut.name}", style = MaterialTheme.typography.labelSmall, color = TallyCyan)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ObsWebSocketSection(
    pluginConfig: ObsPluginConfig,
    obsWsState: ObsWsRuntimeState,
    hostText: String,
    portText: String,
    passwordText: String,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onToggleSyncMute: (Boolean) -> Unit,
    onToggleSyncRecord: (Boolean) -> Unit,
    onConnectObsWs: () -> Unit,
    onDisconnectObsWs: () -> Unit,
    onSyncObsRemote: () -> Unit,
    onTriggerObsRecordToggle: () -> Unit,
    onTriggerObsReplaySave: () -> Unit,
    onSelectObsRemoteScene: (String) -> Unit
) {
    val statusColor = when (obsWsState.status) {
        ObsWsStatus.CONNECTED -> TallyEmerald
        ObsWsStatus.CONNECTING -> TallyAmber
        ObsWsStatus.ERROR -> TallyRed
        ObsWsStatus.DISCONNECTED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (obsWsState.status == ObsWsStatus.CONNECTED) Icons.Rounded.Link else Icons.Rounded.LinkOff,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(18.dp)
                )
                Text("Desktop OBS WebSocket v5", style = MaterialTheme.typography.titleSmall)
            }
            BadgeChip(label = obsWsState.status.label.uppercase(), color = statusColor)
        }

        Text(
            text = obsWsState.lastMessage,
            style = MaterialTheme.typography.bodySmall,
            color = statusColor
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = hostText,
                onValueChange = onHostChange,
                label = { Text("OBS PC IP / Host") },
                singleLine = true,
                modifier = Modifier
                    .weight(1.7f)
                    .onFocusChanged { HotkeyCaptureBridge.isTextInputFocused = it.isFocused }
            )
            OutlinedTextField(
                value = portText,
                onValueChange = onPortChange,
                label = { Text("Port") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { HotkeyCaptureBridge.isTextInputFocused = it.isFocused }
            )
        }

        OutlinedTextField(
            value = passwordText,
            onValueChange = onPasswordChange,
            label = { Text("WebSocket Password (optional)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { HotkeyCaptureBridge.isTextInputFocused = it.isFocused }
        )

        PluginSwitchRow(
            title = "Sync Cutscene Mic Mute with OBS",
            subtitle = "Muting mic on mobile also mutes OBS desktop mic",
            checked = pluginConfig.syncMuteWithObs,
            onCheckedChange = onToggleSyncMute,
            testTag = "plugin_sync_mute_obs"
        )
        PluginSwitchRow(
            title = "Sync Start/Stop Record with OBS",
            subtitle = "Mobile record button triggers paired desktop OBS",
            checked = pluginConfig.syncRecordWithObs,
            onCheckedChange = onToggleSyncRecord,
            testTag = "plugin_sync_record_obs"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (obsWsState.status == ObsWsStatus.CONNECTED || obsWsState.status == ObsWsStatus.CONNECTING) {
                OutlinedButton(
                    onClick = onDisconnectObsWs,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("obs_ws_disconnect_button")
                ) {
                    Text("Disconnect", color = TallyRed)
                }
            } else {
                Button(
                    onClick = onConnectObsWs,
                    colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("obs_ws_connect_button")
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Connect to OBS", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (obsWsState.status == ObsWsStatus.CONNECTED) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSyncObsRemote,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Sync", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onTriggerObsRecordToggle,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(
                        Icons.Rounded.FiberManualRecord,
                        contentDescription = null,
                        tint = if (obsWsState.isRemoteRecording) TallyRed else TallyEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (obsWsState.isRemoteRecording) "OBS Stop" else "OBS Rec", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onTriggerObsReplaySave,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Replay", maxLines = 1)
                }
            }

            if (obsWsState.remoteScenes.isNotEmpty()) {
                Text("Remote OBS Scenes", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    obsWsState.remoteScenes.forEach { sceneName ->
                        val active = sceneName == obsWsState.currentProgramScene
                        Surface(
                            onClick = { onSelectObsRemoteScene(sceneName) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else StudioVoid,
                            modifier = Modifier
                                .height(48.dp)
                                .border(
                                    1.dp,
                                    if (active) TallyEmerald else StudioBorderSubtle,
                                    RoundedCornerShape(8.dp)
                                )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sceneName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) TallyEmerald else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PluginSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = RoundedCornerShape(10.dp),
        color = StudioVoid.copy(alpha = 0.7f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun BadgeChip(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.2f))
            .border(1.dp, color, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MonoMetricStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

private fun lutSwatchColor(preset: VideoLutPreset): Color = when (preset) {
    VideoLutPreset.NATURAL -> Color(0xFF94A3B8)
    VideoLutPreset.YOUTUBE_POP -> Color(0xFF22D3EE)
    VideoLutPreset.CINEMATIC_WARM -> Color(0xFFF59E0B)
    VideoLutPreset.STORY_NOIR -> Color(0xFF64748B)
    VideoLutPreset.CRISP_DAYLIGHT -> Color(0xFF38BDF8)
}

@Composable
fun ObsPluginsModalSheet(
    pluginConfig: ObsPluginConfig,
    installedPlugins: List<InstalledObsPlugin>,
    obsWsState: ObsWsRuntimeState,
    onInstallPluginZip: (Uri) -> Unit,
    onTogglePluginEnabled: (String, Boolean) -> Unit,
    onUninstallPlugin: (String) -> Unit,
    onAddOverlayFromPlugin: (String, String) -> Unit,
    onApplyLutProfile: (InstalledLutProfile) -> Unit,
    onUpdatePluginConfig: ((ObsPluginConfig) -> ObsPluginConfig) -> Unit,
    onConnectObsWs: () -> Unit,
    onDisconnectObsWs: () -> Unit,
    onSyncObsRemote: () -> Unit,
    onTriggerObsRecordToggle: () -> Unit,
    onTriggerObsReplaySave: () -> Unit,
    onSelectObsRemoteScene: (String) -> Unit,
    onExportObsCollection: (Uri) -> Unit,
    onImportObsCollection: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xB806070A))
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = StudioSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, StudioBorderSubtle, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StudioVoid)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Extension, contentDescription = null, tint = TallyCyan)
                            Column {
                                Text("OBS Plugins & Zip Manager", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Auto-install .zip packs, Audio DSP, Shader LUTs & OBS Link",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_plugins_modal_button")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close Plugins")
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        ObsPluginsDockContent(
                            pluginConfig = pluginConfig,
                            installedPlugins = installedPlugins,
                            obsWsState = obsWsState,
                            onInstallPluginZip = onInstallPluginZip,
                            onTogglePluginEnabled = onTogglePluginEnabled,
                            onUninstallPlugin = onUninstallPlugin,
                            onAddOverlayFromPlugin = onAddOverlayFromPlugin,
                            onApplyLutProfile = onApplyLutProfile,
                            onUpdatePluginConfig = onUpdatePluginConfig,
                            onConnectObsWs = onConnectObsWs,
                            onDisconnectObsWs = onDisconnectObsWs,
                            onSyncObsRemote = onSyncObsRemote,
                            onTriggerObsRecordToggle = onTriggerObsRecordToggle,
                            onTriggerObsReplaySave = onTriggerObsReplaySave,
                            onSelectObsRemoteScene = onSelectObsRemoteScene,
                            onExportObsCollection = onExportObsCollection,
                            onImportObsCollection = onImportObsCollection
                        )
                    }
                }
            }
        }
    }
}
