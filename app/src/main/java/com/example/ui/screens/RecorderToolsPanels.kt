package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.capture.CaptureRuntimeState
import com.example.capture.CaptureStatus
import com.example.capture.DetectedMicDevice
import com.example.data.AudioChannelEntity
import com.example.data.SceneEntity
import com.example.data.SourceEntity
import com.example.data.SourceType
import com.example.data.StudioSettings
import com.example.data.TransitionType
import com.example.ui.DockTab
import com.example.ui.components.AudioChannelStrip
import com.example.ui.components.DetectedMicPanel
import com.example.ui.components.parseHexColor
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.PreviewCyan
import com.example.ui.theme.ProgramGreen
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyAmber
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyRed
import com.example.ui.theme.TextOnAccent

@Composable
internal fun DockTabBar(
    activeTab: DockTab,
    onSelectTab: (DockTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioVoid)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val entries: List<Pair<DockTab, ImageVector>> = listOf(
            DockTab.MIXER to Icons.Rounded.GraphicEq,
            DockTab.SCENES to Icons.Rounded.Layers,
            DockTab.SOURCES to Icons.Rounded.Title,
            DockTab.TRANSITIONS to Icons.Rounded.AutoAwesomeMotion
        )
        entries.forEach { (tab, icon) ->
            val selected = tab == activeTab
            Surface(
                onClick = { onSelectTab(tab) },
                shape = RoundedCornerShape(9.dp),
                color = if (selected) StudioSurfaceElevated else Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("dock_tab_${tab.name.lowercase()}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun ScenesDockContent(
    scenes: List<SceneEntity>,
    previewSceneId: Long,
    programSceneId: Long,
    studioModeEnabled: Boolean,
    onSelectScene: (Long) -> Unit,
    onDuplicateScene: (SceneEntity) -> Unit,
    onDeleteScene: (SceneEntity) -> Unit,
    onAddSceneClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Your Scenes", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = if (studioModeEnabled) "Tap a scene to load it in Next" else "Tap a scene to use it right away",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                onClick = onAddSceneClick,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.height(48.dp).testTag("add_scene_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", style = MaterialTheme.typography.labelLarge, color = TallyCyan)
                }
            }
        }

        if (scenes.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp, horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(32.dp)
                )
                Text("No scenes yet", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Recording works straight away with no setup. Add a scene anytime to organize custom layouts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onAddSceneClick,
                    colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp).testTag("empty_add_scene_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Scene", fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            scenes.forEach { scene ->
                val isPreview = scene.id == previewSceneId
                val isProgram = scene.id == programSceneId
                val accent = parseHexColor(scene.accentHex, TallyCyan)
                var menuExpanded by remember { mutableStateOf(false) }

                Surface(
                    onClick = { onSelectScene(scene.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isProgram || isPreview) StudioSurfaceElevated else StudioVoid.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isProgram || isPreview) 1.5.dp else 1.dp,
                            color = when {
                                isProgram -> ProgramGreen
                                isPreview && studioModeEnabled -> PreviewCyan
                                else -> StudioBorderSubtle
                            },
                            shape = RoundedCornerShape(12.dp)
                        )
                        .testTag("scene_item_${scene.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = scene.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isProgram) {
                                    Spacer(Modifier.width(6.dp))
                                    BadgeChip("LIVE", ProgramGreen)
                                } else if (isPreview && studioModeEnabled) {
                                    Spacer(Modifier.width(6.dp))
                                    BadgeChip("NEXT", PreviewCyan)
                                }
                            }
                            Text(
                                text = scene.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Scene options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("Duplicate") },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onDuplicateScene(scene)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete", color = TallyRed) },
                                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = TallyRed) },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteScene(scene)
                                    }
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
internal fun SourcesDockContent(
    hasActiveScene: Boolean,
    sources: List<SourceEntity>,
    selectedSourceId: Long?,
    onSelectSource: (Long) -> Unit,
    onEditSource: (SourceEntity) -> Unit,
    onToggleVisibility: (SourceEntity) -> Unit,
    onAddSourceClick: () -> Unit,
    onCreateSceneClick: () -> Unit
) {
    val displayList = remember(sources) { sources.sortedByDescending { it.zOrder } }

    Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Screen Layers", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Add Facecam, Text, Image, Clock, or Audio bars",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                onClick = onAddSourceClick,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.height(48.dp).testTag("add_source_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", style = MaterialTheme.typography.labelLarge, color = TallyCyan)
                }
            }
        }

        if (!hasActiveScene) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Create a scene first", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Add a scene before placing layers on your preview.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onCreateSceneClick,
                    colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Add Scene", fontWeight = FontWeight.SemiBold)
                }
            }
        } else if (displayList.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("This scene is empty", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Add Display Capture, Facecam, Image, or Text layers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onAddSourceClick,
                    colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Layer", fontWeight = FontWeight.SemiBold)
                }
            }
        } else {
            displayList.forEach { source ->
                val selected = source.id == selectedSourceId
                val type = runCatching { SourceType.valueOf(source.type) }.getOrDefault(SourceType.COLOR)
                val icon = when (type) {
                    SourceType.DISPLAY -> Icons.Rounded.ScreenShare
                    SourceType.CAMERA -> Icons.Rounded.Videocam
                    SourceType.IMAGE -> Icons.Rounded.Image
                    SourceType.TEXT -> Icons.Rounded.Title
                    SourceType.COLOR -> Icons.Rounded.ColorLens
                    SourceType.CLOCK -> Icons.Rounded.Schedule
                    SourceType.AUDIO_BAR -> Icons.Rounded.GraphicEq
                }

                Surface(
                    onClick = { onSelectSource(source.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) StudioSurfaceElevated else StudioVoid.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) TallyCyan else StudioBorderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = source.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (source.isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (source.isLocked) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = TallyAmber, modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(
                                text = if (source.isVisible) type.displayName else "${type.displayName} • Hidden",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onToggleVisibility(source) }) {
                            Icon(
                                imageVector = if (source.isVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = if (source.isVisible) "Hide ${source.name}" else "Show ${source.name}",
                                tint = if (source.isVisible) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onEditSource(source) }) {
                            Text("Edit", color = TallyCyan, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MixerDockContent(
    channels: List<AudioChannelEntity>,
    detectedMics: List<DetectedMicDevice>,
    selectedMicId: Int?,
    captureState: CaptureRuntimeState,
    micPermissionGranted: Boolean,
    isAudioMonitorEnabled: Boolean,
    onRequestMicPermission: () -> Unit,
    onSelectMic: (Int?) -> Unit,
    onRefreshMics: () -> Unit,
    onToggleMonitor: () -> Unit,
    onUpdateChannel: (AudioChannelEntity) -> Unit,
    onOpenFilters: (AudioChannelEntity) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DetectedMicPanel(
            detectedMics = detectedMics,
            selectedMicId = selectedMicId,
            activeMicName = captureState.activeMicName,
            signalStatus = captureState.signalStatus,
            micDbValue = captureState.micDbValue,
            micPermissionGranted = micPermissionGranted,
            isMonitoring = isAudioMonitorEnabled || captureState.status != CaptureStatus.IDLE,
            onSelectMic = onSelectMic,
            onRefreshMics = onRefreshMics,
            onToggleMonitor = onToggleMonitor,
            onRequestPermission = onRequestMicPermission
        )

        channels.forEach { channel ->
            val isLiveBus = channel.channelType == "MIC" || channel.channelType == "MASTER"
            AudioChannelStrip(
                channel = channel,
                liveLeftLevel = if (isLiveBus) captureState.micLeftNormalized else 0f,
                liveRightLevel = if (isLiveBus) captureState.micRightNormalized else 0f,
                livePeakLeft = if (isLiveBus) captureState.micPeakLeftNormalized else 0f,
                livePeakRight = if (isLiveBus) captureState.micPeakRightNormalized else 0f,
                onVolumeChange = { onUpdateChannel(channel.copy(volume = it)) },
                onToggleMute = { onUpdateChannel(channel.copy(isMuted = !channel.isMuted)) },
                onOpenFilters = { onOpenFilters(channel) }
            )
        }
    }
}

@Composable
internal fun TransitionsDockContent(
    settings: StudioSettings,
    onUpdateTransition: (TransitionType, Int) -> Unit,
    onPreviewTransition: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text("Scene Switch Effect", style = MaterialTheme.typography.titleSmall)
            Text(
                "Choose how scenes blend when you switch between them.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TransitionType.entries.forEach { type ->
                val selected = settings.transitionType == type
                Surface(
                    onClick = { onUpdateTransition(type, settings.transitionDurationMs) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else StudioVoid,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .border(1.dp, if (selected) TallyCyan else StudioBorderSubtle, RoundedCornerShape(10.dp))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = type.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant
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
                Text("Speed", style = MaterialTheme.typography.bodyMedium)
                Text("${settings.transitionDurationMs} ms", style = MonoMetricStyle, color = TallyCyan)
            }
            Slider(
                value = settings.transitionDurationMs.toFloat(),
                onValueChange = { onUpdateTransition(settings.transitionType, it.toInt()) },
                valueRange = 100f..1200f
            )
        }

        Button(
            onClick = onPreviewTransition,
            colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Preview Effect Now", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun BadgeChip(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.2f))
            .border(1.dp, color, RoundedCornerShape(4.dp))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text = label,
            style = MonoMetricStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = color
        )
    }
}
