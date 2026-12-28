package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesomeMotion
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.capture.CaptureRuntimeState
import com.example.capture.CaptureStatus
import com.example.capture.DualScreenCaptureService
import com.example.capture.SignalStatus
import com.example.data.AudioChannelEntity
import com.example.data.SceneEntity
import com.example.data.SourceEntity
import com.example.data.SourceType
import com.example.data.StudioSettings
import com.example.data.TransitionType
import com.example.ui.DockTab
import com.example.ui.components.AudioChannelStrip
import com.example.ui.components.parseHexColor
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.PreviewCyan
import com.example.ui.theme.ProgramGreen
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyAmber
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyEmerald
import com.example.ui.theme.TallyRed
import com.example.ui.theme.TextOnAccent
import com.example.ui.theme.TextOnRed

@Composable
internal fun DockTabBar(
    activeTab: DockTab,
    onSelectTab: (DockTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioVoid)
            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
            .horizontalScroll(rememberScrollState())
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val entries: List<Pair<DockTab, ImageVector>> = listOf(
            DockTab.SCENES to Icons.Rounded.Layers,
            DockTab.SOURCES to Icons.Rounded.Title,
            DockTab.MIXER to Icons.Rounded.GraphicEq,
            DockTab.TRANSITIONS to Icons.Rounded.AutoAwesomeMotion,
            DockTab.PLUGINS to Icons.Rounded.Extension,
            DockTab.CONTROLS to Icons.Rounded.Tune
        )
        entries.forEach { (tab, icon) ->
            val selected = tab == activeTab
            Surface(
                onClick = { onSelectTab(tab) },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) StudioSurfaceElevated else Color.Transparent,
                modifier = Modifier
                    .height(48.dp)
                    .then(
                        if (selected) Modifier.border(1.dp, TallyCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        else Modifier
                    )
                    .testTag("dock_tab_${tab.name.lowercase()}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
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
    onMoveScene: (SceneEntity, Boolean) -> Unit,
    onRenameScene: (SceneEntity) -> Unit,
    onDuplicateScene: (SceneEntity) -> Unit,
    onDeleteScene: (SceneEntity) -> Unit,
    onAddSceneClick: () -> Unit,
    onQuickTemplateScene: (String) -> Unit
) {
    val activeScene = scenes.firstOrNull { it.id == previewSceneId }

    Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Scenes Dock", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = if (studioModeEnabled) {
                        "Tap to queue in PREVIEW without changing LIVE"
                    } else {
                        "Tap any scene to transition it LIVE immediately"
                    },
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
                    Text("New Scene", style = MaterialTheme.typography.labelLarge, color = TallyCyan)
                }
            }
        }

        if (scenes.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioVoid.copy(alpha = 0.65f))
                    .border(1.dp, StudioBorderSubtle, RoundedCornerShape(12.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = TallyCyan.copy(alpha = 0.75f),
                    modifier = Modifier.size(30.dp)
                )
                Text("Start Fresh or Pick a Quick Scene", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Recording captures your screen even with zero scenes, or create a 1-tap studio layout:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onQuickTemplateScene("DISPLAY") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Screen Only", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onQuickTemplateScene("GAMING_PIP") },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("Screen + Cam", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Button(
                    onClick = onAddSceneClick,
                    colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("empty_add_scene_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Create Empty Scene", fontWeight = FontWeight.SemiBold)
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
                        .pointerHoverIcon(PointerIcon.Hand)
                        .pointerInput(scene.id) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                        menuExpanded = true
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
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
                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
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
                                    BadgeChip("PROGRAM", ProgramGreen)
                                }
                                if (isPreview && studioModeEnabled) {
                                    Spacer(Modifier.width(6.dp))
                                    BadgeChip("PREVIEW", PreviewCyan)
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
                                    text = { Text("Rename") },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onRenameScene(scene)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Duplicate") },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onDuplicateScene(scene)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Move Up") },
                                    leadingIcon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onMoveScene(scene, true)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Move Down") },
                                    leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onMoveScene(scene, false)
                                    }
                                )
                                HorizontalDivider()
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

            // OBS Classic Bottom Dock Action Bar
            if (activeScene != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioVoid)
                        .border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onAddSceneClick) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add Scene", tint = TallyCyan)
                    }
                    IconButton(onClick = { onDeleteScene(activeScene) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove Scene", tint = TallyRed)
                    }
                    IconButton(onClick = { onRenameScene(activeScene) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Rename Scene", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onMoveScene(activeScene, true) }) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move Scene Up", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onMoveScene(activeScene, false) }) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move Scene Down", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onDuplicateScene(activeScene) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate Scene", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SourcesDockContent(
    hasActiveScene: Boolean,
    sources: List<SourceEntity>,
    selectedSourceId: Long?,
    onSelectSource: (Long) -> Unit,
    onEditSource: (SourceEntity) -> Unit,
    onToggleVisibility: (SourceEntity) -> Unit,
    onToggleLock: (SourceEntity) -> Unit,
    onMoveSourceOrder: (SourceEntity, Boolean) -> Unit,
    onDuplicateSource: (SourceEntity) -> Unit,
    onFitSource: (SourceEntity) -> Unit,
    onCenterSource: (SourceEntity) -> Unit,
    onResetSourceTransform: (SourceEntity) -> Unit,
    onDeleteSource: (SourceEntity) -> Unit,
    onAddSourceClick: () -> Unit,
    onCreateSceneClick: () -> Unit
) {
    val displayList = remember(sources) { sources.sortedByDescending { it.zOrder } }
    val selectedSource = remember(displayList, selectedSourceId) {
        displayList.firstOrNull { it.id == selectedSourceId }
    }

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
                Text("Sources Dock", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Stack Display, Facecam, Image, Text, Clock & Audio layers",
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
                    Text("Add Source", style = MaterialTheme.typography.labelLarge, color = TallyCyan)
                }
            }
        }

        if (!hasActiveScene) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("No active scene selected", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Create a scene first to manage and compose layers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onCreateSceneClick,
                    colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Create Scene", fontWeight = FontWeight.SemiBold)
                }
            }
        } else if (displayList.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("This scene has 0 sources", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Add Display Capture, Facecam, Image, Clock, or Text overlays.",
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
                    Text("Add First Source", fontWeight = FontWeight.SemiBold)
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
                        .pointerHoverIcon(PointerIcon.Hand)
                        .pointerInput(source.id) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                        onSelectSource(source.id)
                                        onEditSource(source)
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) TallyRed else StudioBorderSubtle,
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(icon, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = source.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (source.isVisible) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                        IconButton(onClick = { onToggleLock(source) }) {
                            Icon(
                                imageVector = if (source.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = if (source.isLocked) "Unlock ${source.name}" else "Lock ${source.name}",
                                tint = if (source.isLocked) TallyAmber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onEditSource(source) }) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Properties for ${source.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // OBS Source Toolbar & Quick Transform Pills when a layer is selected
            if (selectedSource != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioVoid)
                        .border(1.dp, TallyRed.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Transform: ${selectedSource.name}",
                            style = MonoMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = TallyCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row {
                            IconButton(onClick = { onMoveSourceOrder(selectedSource, true) }) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Bring forward", tint = TallyCyan)
                            }
                            IconButton(onClick = { onMoveSourceOrder(selectedSource, false) }) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Send backward", tint = TallyCyan)
                            }
                            IconButton(onClick = { onDuplicateSource(selectedSource) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate source", tint = MaterialTheme.colorScheme.onSurface)
                            }
                            IconButton(onClick = { onDeleteSource(selectedSource) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete source", tint = TallyRed)
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TransformQuickChip("Fit Screen", Icons.Rounded.Fullscreen) { onFitSource(selectedSource) }
                        TransformQuickChip("Center", Icons.Rounded.CenterFocusStrong) { onCenterSource(selectedSource) }
                        TransformQuickChip("Reset", Icons.Rounded.RestartAlt) { onResetSourceTransform(selectedSource) }
                        TransformQuickChip("Properties", Icons.Rounded.CropFree) { onEditSource(selectedSource) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransformQuickChip(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = StudioSurfaceElevated,
        modifier = Modifier
            .height(48.dp)
            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(8.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun MixerDockContent(
    channels: List<AudioChannelEntity>,
    captureState: CaptureRuntimeState,
    micPermissionGranted: Boolean,
    isAudioMonitorEnabled: Boolean,
    onRequestMicPermission: () -> Unit,
    onRefreshMics: () -> Unit,
    onToggleMonitor: () -> Unit,
    onUpdateChannel: (AudioChannelEntity) -> Unit,
    onOpenFilters: (AudioChannelEntity) -> Unit
) {
    val isMonitoring = isAudioMonitorEnabled || captureState.status != CaptureStatus.IDLE

    Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(StudioVoid)
                .border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text("OBS Audio Mixer", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = when {
                        !micPermissionGranted -> "Tap Allow Mic to enable hardware metering"
                        captureState.isMicMutedQuick -> "Mic muted • Sys audio ${if (captureState.isSysAudioActive) "LIVE" else "standby"}"
                        isMonitoring -> "Mic ${String.format(java.util.Locale.US, "%.0f", captureState.micDbValue)} dBFS • Master ${String.format(java.util.Locale.US, "%.0f", captureState.masterDbValue)} dBFS"
                        else -> "Live meter paused"
                    },
                    style = MonoMetricStyle.copy(fontSize = 11.sp),
                    color = when {
                        !micPermissionGranted -> TallyAmber
                        captureState.isMicMutedQuick -> TallyRed
                        captureState.signalStatus == SignalStatus.ACTIVE -> TallyEmerald
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!micPermissionGranted) {
                    Surface(
                        onClick = onRequestMicPermission,
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text("Allow Mic", style = MaterialTheme.typography.labelMedium, color = TallyCyan)
                        }
                    }
                } else {
                    Surface(
                        onClick = onToggleMonitor,
                        shape = RoundedCornerShape(8.dp),
                        color = if (isMonitoring) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceElevated,
                        modifier = Modifier.height(48.dp).testTag("toggle_live_meter_chip")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                            Text(
                                text = if (isMonitoring) "Meter ON" else "Meter OFF",
                                style = MonoMetricStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = if (isMonitoring) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onRefreshMics,
                    modifier = Modifier.testTag("refresh_mics_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Scan for microphones",
                        tint = TallyCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Show only the 3 real audio buses driven by live PCM DSP streams: MIC, SYSTEM, MASTER
        val realBuses = remember(channels) {
            channels.filter { it.channelType in listOf("MIC", "SYSTEM", "MASTER") }
                .distinctBy { it.channelType }
        }
        val micChannel = realBuses.firstOrNull { it.channelType == "MIC" }
        val sysChannel = realBuses.firstOrNull { it.channelType == "SYSTEM" }
        val masterChannel = realBuses.firstOrNull { it.channelType == "MASTER" }

        realBuses.forEach { channel ->
            val (liveL, liveR, peakL, peakR, displayName) = when (channel.channelType) {
                "MIC" -> {
                    val active = !captureState.isMicMutedQuick && !channel.isMuted
                    val mult = if (active) 1f else 0f
                    BusMeterQuad(
                        captureState.micLeftNormalized * mult,
                        captureState.micRightNormalized * mult,
                        captureState.micPeakLeftNormalized * mult,
                        captureState.micPeakRightNormalized * mult,
                        "Mic/Aux (${captureState.activeMicName})"
                    )
                }
                "SYSTEM" -> {
                    val active = captureState.isSysAudioActive && !channel.isMuted
                    val mult = if (active) 1f else 0f
                    BusMeterQuad(
                        captureState.sysLeftNormalized * mult,
                        captureState.sysRightNormalized * mult,
                        captureState.sysPeakLeftNormalized * mult,
                        captureState.sysPeakRightNormalized * mult,
                        if (captureState.isSysAudioActive) "Desktop / Device Audio (LIVE)" else "Desktop / Device Audio"
                    )
                }
                else -> {
                    val isIdle = captureState.status == CaptureStatus.IDLE
                    val active = (masterChannel?.isMuted != true)
                    val l = if (!active) 0f else if (isIdle) {
                        if (!captureState.isMicMutedQuick && (micChannel?.isMuted != true)) {
                            captureState.micLeftNormalized * (micChannel?.volume ?: 1f)
                        } else 0f
                    } else captureState.masterLeftNormalized
                    val r = if (!active) 0f else if (isIdle) {
                        if (!captureState.isMicMutedQuick && (micChannel?.isMuted != true)) {
                            captureState.micRightNormalized * (micChannel?.volume ?: 1f)
                        } else 0f
                    } else captureState.masterRightNormalized
                    val pL = if (!active) 0f else if (isIdle) l else captureState.masterPeakLeftNormalized
                    val pR = if (!active) 0f else if (isIdle) r else captureState.masterPeakRightNormalized
                    BusMeterQuad(l, r, pL, pR, "Master Mix Bus")
                }
            }

            AudioChannelStrip(
                channel = channel.copy(name = displayName),
                liveLeftLevel = liveL,
                liveRightLevel = liveR,
                livePeakLeft = peakL,
                livePeakRight = peakR,
                onVolumeChange = { onUpdateChannel(channel.copy(volume = it)) },
                onToggleMute = { onUpdateChannel(channel.copy(isMuted = !channel.isMuted)) },
                onOpenFilters = { onOpenFilters(channel) }
            )
        }
    }
}

private data class BusMeterQuad(
    val left: Float,
    val right: Float,
    val peakLeft: Float,
    val peakRight: Float,
    val label: String
)

@Composable
internal fun TransitionsDockContent(
    settings: StudioSettings,
    onUpdateTransition: (TransitionType, Int) -> Unit,
    onTriggerTransition: (TransitionType?) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column {
            Text("Scene Transitions Dock", style = MaterialTheme.typography.titleSmall)
            Text(
                "Used live in both the recorded video and Studio Mode when switching scenes.",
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
                Text("Duration", style = MaterialTheme.typography.bodyMedium)
                Text("${settings.transitionDurationMs} ms", style = MonoMetricStyle, color = TallyCyan)
            }
            Slider(
                value = settings.transitionDurationMs.toFloat(),
                onValueChange = { onUpdateTransition(settings.transitionType, it.toInt()) },
                valueRange = 100f..1200f
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onTriggerTransition(TransitionType.CUT) },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text("Quick Cut", fontWeight = FontWeight.SemiBold)
            }
            Button(
                onClick = { onTriggerTransition(null) },
                colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1.4f).height(48.dp)
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Run ${settings.transitionType.displayName}", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
internal fun ControlsDockContent(
    settings: StudioSettings,
    captureState: CaptureRuntimeState,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onPauseResume: () -> Unit,
    onStartReplayBuffer: () -> Unit,
    onSaveReplay: () -> Unit,
    onToggleStudioMode: () -> Unit,
    onToggleFloatingWidget: () -> Unit,
    onOpenWidgetOptions: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenHotkeys: () -> Unit,
    onOpenPlugins: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onExitStudio: () -> Unit = {}
) {
    val isActive = captureState.status == CaptureStatus.RECORDING || captureState.status == CaptureStatus.PAUSED
    val isPaused = captureState.status == CaptureStatus.PAUSED
    val isReplay = captureState.status == CaptureStatus.REPLAY_BUFFER

    Column(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("Controls Dock", style = MaterialTheme.typography.titleSmall)

        // Start / Stop Recording
        Button(
            onClick = { if (isActive || isReplay) onStopRecording() else onStartRecording() },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isActive || isReplay) TallyRed else StudioSurfaceElevated,
                contentColor = if (isActive || isReplay) TextOnRed else MaterialTheme.colorScheme.onSurface
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .border(1.dp, if (isActive) TallyRed else StudioBorderSubtle, RoundedCornerShape(10.dp))
        ) {
            Icon(
                imageVector = if (isActive || isReplay) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                contentDescription = null,
                tint = if (isActive || isReplay) TextOnRed else TallyRed,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isActive || isReplay) "Stop Recording" else "Start Recording",
                fontWeight = FontWeight.SemiBold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isActive) {
                OutlinedButton(
                    onClick = onPauseResume,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                        tint = TallyAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isPaused) "Resume" else "Pause", maxLines = 1)
                }
            } else {
                OutlinedButton(
                    onClick = if (isReplay) onSaveReplay else onStartReplayBuffer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(
                        imageVector = if (isReplay) Icons.Rounded.Save else Icons.Rounded.Replay,
                        contentDescription = null,
                        tint = TallyCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isReplay) "Save Replay" else "Replay Buffer", maxLines = 1)
                }
            }

            OutlinedButton(
                onClick = onToggleStudioMode,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerticalSplit,
                    contentDescription = null,
                    tint = if (settings.studioModeEnabled) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (settings.studioModeEnabled) "Studio: ON" else "Studio Mode", maxLines = 1)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onToggleFloatingWidget,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PictureInPictureAlt,
                    contentDescription = null,
                    tint = if (captureState.isFloatingWidgetVisible) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (captureState.isFloatingWidgetVisible) "Float: ON" else "Float Widget", maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenWidgetOptions,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Text("Float Stealth Mode", maxLines = 1)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenQuality,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("${settings.resolutionPreset.shortEdge}p${settings.fps}", maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenHotkeys,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Rounded.Keyboard, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Hotkeys", maxLines = 1)
            }
            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Settings", maxLines = 1)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenPlugins,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("controls_plugins_button")
            ) {
                Icon(Icons.Rounded.Extension, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("OBS Plugins", fontWeight = FontWeight.Medium, color = TallyCyan, maxLines = 1)
            }
            OutlinedButton(
                onClick = onExitStudio,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = TallyRed),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("controls_exit_studio_button")
            ) {
                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, tint = TallyRed, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Exit Studio", fontWeight = FontWeight.SemiBold, color = TallyRed, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun ObsStatusBar(
    settings: StudioSettings,
    captureState: CaptureRuntimeState,
    modifier: Modifier = Modifier
) {
    val isRec = captureState.status == CaptureStatus.RECORDING
    val isPaused = captureState.status == CaptureStatus.PAUSED
    val isReplay = captureState.status == CaptureStatus.REPLAY_BUFFER
    val dotColor = when {
        isRec -> TallyRed
        isPaused -> TallyAmber
        isReplay -> TallyCyan
        else -> TallyEmerald
    }
    val modeLabel = when {
        isRec -> "REC"
        isPaused -> "PAUSED"
        isReplay -> "REPLAY"
        else -> "IDLE"
    }
    val fpsNow = if (isRec || isReplay) {
        captureState.renderedFps.takeIf { it > 0 } ?: settings.fps
    } else {
        settings.fps
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = StudioSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                Text(
                    text = "$modeLabel ${DualScreenCaptureService.formatTimecode(captureState.elapsedMs)}",
                    style = MonoTimecodeStyle.copy(fontSize = 11.sp),
                    color = dotColor
                )
            }
            Text(
                text = "${settings.resolutionPreset.shortEdge}p • $fpsNow fps • ${settings.videoBitrateMbps}M • ${captureState.encoderLabel.substringBefore(" ")}",
                style = MonoMetricStyle.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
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
