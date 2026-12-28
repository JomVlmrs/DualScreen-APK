package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicExternalOn
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.capture.CaptureRuntimeState
import com.example.capture.CaptureStatus
import com.example.capture.DetectedMicDevice
import com.example.capture.DualScreenCaptureService
import com.example.capture.SignalStatus
import com.example.capture.WidgetRecordingVisibility
import com.example.data.AudioChannelEntity
import com.example.data.ResolutionPreset
import com.example.data.SceneEntity
import com.example.data.SourceEntity
import com.example.data.SourceType
import com.example.data.StudioSettings
import com.example.ui.DockTab
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.components.BroadcastMonitor
import com.example.ui.components.FloatingWidgetOptionsSheet
import com.example.ui.components.widgetModeInfoFor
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
fun StudioScreen(
    viewModel: StudioViewModel,
    uiState: StudioUiState,
    scenes: List<SceneEntity>,
    allSources: List<SourceEntity>,
    audioChannels: List<AudioChannelEntity>,
    detectedMics: List<DetectedMicDevice>,
    preferredMicDeviceId: Int?,
    settings: StudioSettings,
    captureState: CaptureRuntimeState,
    onRequestScreenCapture: (isReplayMode: Boolean) -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onToggleFloatingWidget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rootView = LocalView.current
    var showCreateSceneDialog by remember { mutableStateOf(false) }
    var showAddSourceSheet by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showWidgetOptionsSheet by remember { mutableStateOf(false) }
    var showPreviewMonitor by rememberSaveable { mutableStateOf(false) }
    var editingSource by remember { mutableStateOf<SourceEntity?>(null) }
    var editingAudioChannel by remember { mutableStateOf<AudioChannelEntity?>(null) }

    val previewScene = scenes.firstOrNull { it.id == uiState.previewSceneId } ?: scenes.firstOrNull()
    val programScene = scenes.firstOrNull { it.id == uiState.programSceneId } ?: scenes.firstOrNull()

    val previewSources = remember(allSources, previewScene?.id) {
        allSources.filter { it.sceneId == previewScene?.id }.sortedBy { it.zOrder }
    }
    val programSources = remember(allSources, programScene?.id) {
        allSources.filter { it.sceneId == programScene?.id }.sortedBy { it.zOrder }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && previewScene != null) {
            viewModel.addSource(
                sceneId = previewScene.id,
                name = "Image Overlay",
                type = SourceType.IMAGE,
                imageUri = uri.toString()
            )
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Clean Normal Screen Recorder Top Bar
            item {
                RecorderHeaderBar(
                    captureState = captureState,
                    onToggleFloatingWidget = onToggleFloatingWidget,
                    onTakeSnapshot = {
                        val bmp = captureViewBitmap(rootView)
                        if (bmp != null) viewModel.saveSnapshotBitmap(bmp)
                    }
                )
            }

            // 2. Hero Recorder Card (Big Circular Record/Stop Button + Timer + Live Mic Detection Pill)
            item {
                HeroRecorderCard(
                    settings = settings,
                    captureState = captureState,
                    detectedMics = detectedMics,
                    selectedMicId = preferredMicDeviceId,
                    micPermissionGranted = uiState.micPermissionGranted,
                    onStartRecording = { onRequestScreenCapture(false) },
                    onStopRecording = { viewModel.stopRecording() },
                    onPauseResume = { viewModel.togglePauseResume() },
                    onSaveReplay = { viewModel.saveReplayClip() },
                    onOpenQuality = { showQualityDialog = true },
                    onTapMicBanner = {
                        viewModel.refreshMicrophones()
                        if (!uiState.micPermissionGranted) {
                            onRequestMicPermission()
                        } else {
                            viewModel.selectDockTab(DockTab.MIXER)
                        }
                    }
                )
            }

            // 3. Classic 4-Tile Quick Controls Row
            item {
                val micOn = uiState.micPermissionGranted && settings.captureMic && !captureState.isMicMutedQuick
                val isReplay = captureState.status == CaptureStatus.REPLAY_BUFFER
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        icon = if (micOn) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        label = when {
                            !uiState.micPermissionGranted -> "Allow Mic"
                            captureState.isMicMutedQuick -> "Muted"
                            micOn -> "Mic On"
                            else -> "Mic Off"
                        },
                        tint = if (micOn) TallyEmerald else TallyRed,
                        highlighted = true,
                        onClick = {
                            if (!uiState.micPermissionGranted) {
                                onRequestMicPermission()
                            } else {
                                viewModel.toggleMicMuteLive()
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("mic_toggle_tile")
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.PictureInPictureAlt,
                        label = if (captureState.isFloatingWidgetVisible) "Float ON" else "Float",
                        tint = if (captureState.isFloatingWidgetVisible) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        highlighted = captureState.isFloatingWidgetVisible,
                        onClick = onToggleFloatingWidget,
                        modifier = Modifier.weight(1f).testTag("quick_float_tile")
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.Tune,
                        label = "${settings.resolutionPreset.label.substringBefore(" ")} ${settings.fps}",
                        tint = MaterialTheme.colorScheme.onSurface,
                        highlighted = false,
                        onClick = { showQualityDialog = true },
                        modifier = Modifier.weight(1f).testTag("quick_quality_tile")
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.Replay,
                        label = if (isReplay) "Save Clip" else "Replay",
                        tint = TallyCyan,
                        highlighted = isReplay,
                        onClick = if (isReplay) {
                            { viewModel.saveReplayClip() }
                        } else {
                            { onRequestScreenCapture(true) }
                        },
                        modifier = Modifier.weight(1f).testTag("replay_buffer_button")
                    )
                }
            }

            // 3b. Floating Widget Option Card with Clear Description (One-tap Switch + Options Sheet)
            item {
                val activeMode = remember(settings.widgetVisibilityMode) {
                    runCatching { WidgetRecordingVisibility.valueOf(settings.widgetVisibilityMode) }
                        .getOrDefault(WidgetRecordingVisibility.AUTO_HIDE)
                }
                val modeInfo = widgetModeInfoFor(activeMode)
                Surface(
                    onClick = { showWidgetOptionsSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    color = StudioSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = if (captureState.isFloatingWidgetVisible) modeInfo.accent.copy(alpha = 0.5f) else StudioBorderSubtle,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .testTag("floating_widget_option_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(modeInfo.accent.copy(alpha = if (captureState.isFloatingWidgetVisible) 0.18f else 0.08f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = modeInfo.icon,
                                contentDescription = null,
                                tint = modeInfo.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Floating Widget",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                BadgeChip(modeInfo.title, modeInfo.accent)
                            }
                            Text(
                                text = "${modeInfo.shortSummary} • Tap for options & guide",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = captureState.isFloatingWidgetVisible,
                            onCheckedChange = { onToggleFloatingWidget() },
                            modifier = Modifier.testTag("recorder_floating_widget_switch")
                        )
                    }
                }
            }

            // 4. Collapsible Scene Preview (Clean like a normal recorder, full Studio canvas one tap away!)
            item {
                val expanded = showPreviewMonitor || settings.studioModeEnabled
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPreviewMonitor = !expanded }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Scene Preview",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${programScene?.name ?: "No scene"} • ${programSources.count { it.isVisible }} visible layers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    onClick = {
                                        viewModel.toggleStudioMode()
                                        if (!settings.studioModeEnabled) showPreviewMonitor = true
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (settings.studioModeEnabled) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceElevated,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .border(
                                            1.dp,
                                            if (settings.studioModeEnabled) TallyCyan else StudioBorderSubtle,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .testTag("studio_mode_toggle")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Rounded.VerticalSplit,
                                            contentDescription = "Toggle Dual View",
                                            tint = if (settings.studioModeEnabled) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (settings.studioModeEnabled) "Dual ON" else "Dual",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (settings.studioModeEnabled) TallyCyan else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showPreviewMonitor = !expanded },
                                    modifier = Modifier.testTag("toggle_preview_expand")
                                ) {
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (expanded) "Hide preview" else "Show preview",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = expanded) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                            ) {
                                val isWide = maxWidth >= 600.dp
                                if (settings.studioModeEnabled) {
                                    if (isWide) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            BroadcastMonitor(
                                                label = "NEXT",
                                                accentColor = PreviewCyan,
                                                scene = previewScene,
                                                sources = previewSources,
                                                isLiveRecording = false,
                                                micLevelNormalized = captureState.micDbNormalized,
                                                cameraPermissionGranted = uiState.cameraPermissionGranted,
                                                selectedSourceId = uiState.selectedSourceId,
                                                interactive = true,
                                                transitionType = settings.transitionType,
                                                transitionDurationMs = settings.transitionDurationMs,
                                                onSelectSource = { sourceId ->
                                                    viewModel.selectSource(sourceId)
                                                    val src = previewSources.firstOrNull { it.id == sourceId }
                                                    if (src?.type == SourceType.CAMERA.name && !uiState.cameraPermissionGranted) {
                                                        onRequestCameraPermission()
                                                    }
                                                },
                                                onDragSource = { src, nx, ny ->
                                                    viewModel.updateSource(src.copy(xFraction = nx, yFraction = ny))
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                            Button(
                                                onClick = { viewModel.triggerTransition() },
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                                                modifier = Modifier.testTag("transition_button")
                                            ) {
                                                Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch Next scene Live", modifier = Modifier.size(20.dp))
                                            }
                                            BroadcastMonitor(
                                                label = "LIVE",
                                                accentColor = ProgramGreen,
                                                scene = programScene,
                                                sources = programSources,
                                                isLiveRecording = captureState.status == CaptureStatus.RECORDING,
                                                micLevelNormalized = captureState.micDbNormalized,
                                                cameraPermissionGranted = uiState.cameraPermissionGranted,
                                                selectedSourceId = null,
                                                interactive = false,
                                                transitionType = settings.transitionType,
                                                transitionDurationMs = settings.transitionDurationMs,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                BroadcastMonitor(
                                                    label = "NEXT",
                                                    accentColor = PreviewCyan,
                                                    scene = previewScene,
                                                    sources = previewSources,
                                                    isLiveRecording = false,
                                                    micLevelNormalized = captureState.micDbNormalized,
                                                    cameraPermissionGranted = uiState.cameraPermissionGranted,
                                                    selectedSourceId = uiState.selectedSourceId,
                                                    interactive = true,
                                                    transitionType = settings.transitionType,
                                                    transitionDurationMs = settings.transitionDurationMs,
                                                    onSelectSource = { sourceId ->
                                                        viewModel.selectSource(sourceId)
                                                        val src = previewSources.firstOrNull { it.id == sourceId }
                                                        if (src?.type == SourceType.CAMERA.name && !uiState.cameraPermissionGranted) {
                                                            onRequestCameraPermission()
                                                        }
                                                    },
                                                    onDragSource = { src, nx, ny ->
                                                        viewModel.updateSource(src.copy(xFraction = nx, yFraction = ny))
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                                BroadcastMonitor(
                                                    label = "LIVE",
                                                    accentColor = ProgramGreen,
                                                    scene = programScene,
                                                    sources = programSources,
                                                    isLiveRecording = captureState.status == CaptureStatus.RECORDING,
                                                    micLevelNormalized = captureState.micDbNormalized,
                                                    cameraPermissionGranted = uiState.cameraPermissionGranted,
                                                    selectedSourceId = null,
                                                    interactive = false,
                                                    transitionType = settings.transitionType,
                                                    transitionDurationMs = settings.transitionDurationMs,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            Button(
                                                onClick = { viewModel.triggerTransition() },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("transition_button")
                                            ) {
                                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = "Switch \"${previewScene?.name ?: "Scene"}\" to Live (${settings.transitionType.displayName})",
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    BroadcastMonitor(
                                        label = "LIVE",
                                        accentColor = if (captureState.status == CaptureStatus.RECORDING) TallyRed else TallyCyan,
                                        scene = programScene,
                                        sources = programSources,
                                        isLiveRecording = captureState.status == CaptureStatus.RECORDING,
                                        micLevelNormalized = captureState.micDbNormalized,
                                        cameraPermissionGranted = uiState.cameraPermissionGranted,
                                        selectedSourceId = uiState.selectedSourceId,
                                        interactive = true,
                                        transitionType = settings.transitionType,
                                        transitionDurationMs = settings.transitionDurationMs,
                                        onSelectSource = { sourceId ->
                                            viewModel.selectSource(sourceId)
                                            val src = programSources.firstOrNull { it.id == sourceId }
                                            if (src?.type == SourceType.CAMERA.name && !uiState.cameraPermissionGranted) {
                                                onRequestCameraPermission()
                                            }
                                        },
                                        onDragSource = { src, nx, ny ->
                                            viewModel.updateSource(src.copy(xFraction = nx, yFraction = ny))
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Same Full Studio Tools Content (Audio Mixer, Scenes, Layers, Effects)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tools & Audio",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                    DockTabBar(
                        activeTab = uiState.activeDockTab,
                        onSelectTab = { viewModel.selectDockTab(it) }
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StudioSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
                    ) {
                        when (uiState.activeDockTab) {
                            DockTab.MIXER -> MixerDockContent(
                                channels = audioChannels,
                                detectedMics = detectedMics,
                                selectedMicId = preferredMicDeviceId,
                                captureState = captureState,
                                micPermissionGranted = uiState.micPermissionGranted,
                                isAudioMonitorEnabled = uiState.isAudioMonitorEnabled,
                                onRequestMicPermission = onRequestMicPermission,
                                onSelectMic = { viewModel.selectMicDevice(it) },
                                onRefreshMics = { viewModel.refreshMicrophones() },
                                onToggleMonitor = { viewModel.toggleAudioMonitor() },
                                onUpdateChannel = { viewModel.updateAudioChannel(it) },
                                onOpenFilters = { editingAudioChannel = it }
                            )

                            DockTab.SCENES -> ScenesDockContent(
                                scenes = scenes,
                                previewSceneId = uiState.previewSceneId,
                                programSceneId = uiState.programSceneId,
                                studioModeEnabled = settings.studioModeEnabled,
                                onSelectScene = { viewModel.selectPreviewScene(it) },
                                onDuplicateScene = { viewModel.duplicateScene(it) },
                                onDeleteScene = { viewModel.deleteScene(it) },
                                onAddSceneClick = { showCreateSceneDialog = true }
                            )

                            DockTab.SOURCES -> SourcesDockContent(
                                hasActiveScene = previewScene != null,
                                sources = previewSources,
                                selectedSourceId = uiState.selectedSourceId,
                                onSelectSource = { viewModel.selectSource(it) },
                                onEditSource = { editingSource = it },
                                onToggleVisibility = { viewModel.updateSource(it.copy(isVisible = !it.isVisible)) },
                                onAddSourceClick = {
                                    if (previewScene == null) showCreateSceneDialog = true else showAddSourceSheet = true
                                },
                                onCreateSceneClick = { showCreateSceneDialog = true }
                            )

                            DockTab.TRANSITIONS -> TransitionsDockContent(
                                settings = settings,
                                onUpdateTransition = { type, duration ->
                                    viewModel.updateSettings {
                                        it.copy(transitionType = type, transitionDurationMs = duration)
                                    }
                                },
                                onPreviewTransition = { viewModel.triggerTransition() }
                            )
                        }
                    }
                }
            }
        }

        // Friendly Countdown Overlay
        AnimatedVisibility(
            visible = uiState.countdownRemaining > 0,
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xDD06070A))
                    .clickable { viewModel.cancelCountdown() },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = uiState.countdownRemaining.toString(),
                        style = MaterialTheme.typography.displayLarge.copy(fontSize = 88.sp),
                        color = TallyRed
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Get ready! Recording starts soon.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap anywhere to cancel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showQualityDialog) {
        QuickQualityDialog(
            current = settings,
            onDismiss = { showQualityDialog = false },
            onSelectPreset = { res, fps, mbps ->
                viewModel.updateSettings {
                    it.copy(resolutionPreset = res, fps = fps, videoBitrateMbps = mbps)
                }
                showQualityDialog = false
            }
        )
    }

    if (showWidgetOptionsSheet) {
        val currentMode = remember(settings.widgetVisibilityMode) {
            runCatching { WidgetRecordingVisibility.valueOf(settings.widgetVisibilityMode) }
                .getOrDefault(WidgetRecordingVisibility.AUTO_HIDE)
        }
        FloatingWidgetOptionsSheet(
            isWidgetVisible = captureState.isFloatingWidgetVisible,
            selectedMode = currentMode,
            onToggleWidget = onToggleFloatingWidget,
            onSelectMode = { viewModel.setWidgetVisibilityMode(it) },
            onDismiss = { showWidgetOptionsSheet = false }
        )
    }

    if (showCreateSceneDialog) {
        val suggestedName = if (scenes.isEmpty()) "Scene" else "Scene ${scenes.size + 1}"
        CreateSceneDialog(
            defaultSceneName = suggestedName,
            onDismiss = { showCreateSceneDialog = false },
            onCreate = { name, sub, accent ->
                viewModel.createScene(name, sub, accent)
                showCreateSceneDialog = false
            }
        )
    }

    if (showAddSourceSheet && previewScene != null) {
        AddSourceSheet(
            onDismiss = { showAddSourceSheet = false },
            onPickImageSource = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onSelectSourceType = { type, name ->
                viewModel.addSource(previewScene.id, name, type)
            }
        )
    }

    editingSource?.let { src ->
        SourcePropertiesDialog(
            source = src,
            onDismiss = { editingSource = null },
            onSave = { updated -> viewModel.updateSource(updated) },
            onMoveUp = { viewModel.moveSourceOrder(src, moveUp = true) },
            onMoveDown = { viewModel.moveSourceOrder(src, moveUp = false) },
            onDelete = { viewModel.deleteSource(src) }
        )
    }

    editingAudioChannel?.let { channel ->
        AudioFiltersDialog(
            channel = channel,
            onDismiss = { editingAudioChannel = null },
            onSave = { updated -> viewModel.updateAudioChannel(updated) }
        )
    }
}

@Composable
private fun RecorderHeaderBar(
    captureState: CaptureRuntimeState,
    onToggleFloatingWidget: () -> Unit,
    onTakeSnapshot: () -> Unit
) {
    val isRecording = captureState.status == CaptureStatus.RECORDING
    val isPaused = captureState.status == CaptureStatus.PAUSED
    val isReplay = captureState.status == CaptureStatus.REPLAY_BUFFER

    val statusColor = when {
        isRecording -> TallyRed
        isPaused -> TallyAmber
        isReplay -> TallyCyan
        else -> TallyEmerald
    }
    val statusText = when {
        isRecording -> "Recording"
        isPaused -> "Paused"
        isReplay -> "Replay Active"
        else -> "Ready to record"
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = "DualScreen",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                onClick = onToggleFloatingWidget,
                shape = RoundedCornerShape(10.dp),
                color = if (captureState.isFloatingWidgetVisible) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceElevated,
                modifier = Modifier
                    .height(48.dp)
                    .border(
                        1.dp,
                        if (captureState.isFloatingWidgetVisible) TallyCyan else StudioBorderSubtle,
                        RoundedCornerShape(10.dp)
                    )
                    .testTag("floating_widget_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.PictureInPictureAlt,
                        contentDescription = "Toggle Floating Widget",
                        tint = if (captureState.isFloatingWidgetVisible) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (captureState.isFloatingWidgetVisible) "Float ON" else "Float",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (captureState.isFloatingWidgetVisible) TallyCyan else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Surface(
                onClick = onTakeSnapshot,
                shape = RoundedCornerShape(10.dp),
                color = StudioSurfaceElevated,
                modifier = Modifier
                    .size(48.dp)
                    .border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
                    .testTag("snapshot_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.CameraAlt,
                        contentDescription = "Take Snapshot",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroRecorderCard(
    settings: StudioSettings,
    captureState: CaptureRuntimeState,
    detectedMics: List<DetectedMicDevice>,
    selectedMicId: Int?,
    micPermissionGranted: Boolean,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onPauseResume: () -> Unit,
    onSaveReplay: () -> Unit,
    onOpenQuality: () -> Unit,
    onTapMicBanner: () -> Unit
) {
    val isActive = captureState.status == CaptureStatus.RECORDING || captureState.status == CaptureStatus.PAUSED
    val isRecording = captureState.status == CaptureStatus.RECORDING
    val isPaused = captureState.status == CaptureStatus.PAUSED
    val isReplay = captureState.status == CaptureStatus.REPLAY_BUFFER

    val pulseScale by rememberInfiniteTransition(label = "hero_pulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse_scale"
    )
    val pulseAlpha by rememberInfiniteTransition(label = "hero_alpha").animateFloat(
        initialValue = 0.45f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    val glowColor = when {
        isRecording -> TallyRed
        isPaused -> TallyAmber
        isReplay -> TallyCyan
        else -> TallyRed.copy(alpha = 0.7f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        glowColor.copy(alpha = if (isActive || isReplay) 0.18f else 0.10f),
                        StudioSurface
                    )
                )
            )
            .border(
                width = 1.dp,
                color = if (isActive || isReplay) glowColor.copy(alpha = 0.55f) else StudioBorderSubtle,
                shape = RoundedCornerShape(22.dp)
            )
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Big tabular timer or clean ready readout
            Text(
                text = if (isActive || isReplay) {
                    DualScreenCaptureService.formatTimecode(captureState.elapsedMs)
                } else {
                    "00:00:00"
                },
                style = MonoTimecodeStyle.copy(
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                ),
                color = when {
                    isRecording -> TallyRed
                    isPaused -> TallyAmber
                    isReplay -> TallyCyan
                    else -> MaterialTheme.colorScheme.onSurface
                }
            )

            // Crisp quality pill
            Surface(
                onClick = onOpenQuality,
                shape = RoundedCornerShape(20.dp),
                color = StudioVoid,
                modifier = Modifier
                    .height(48.dp)
                    .border(1.dp, StudioBorderSubtle, RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${settings.resolutionPreset.label.substringBefore(" ")} • ${settings.fps} fps • ${settings.videoBitrateMbps} Mbps",
                        style = MonoMetricStyle.copy(fontSize = 11.sp),
                        color = TallyCyan
                    )
                }
            }

            // Large Circular Record / Stop Button (Classic Android Screen Recorder feel)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.padding(vertical = 4.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(112.dp)) {
                    if (isRecording || isReplay) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .scale(pulseScale)
                                .alpha(pulseAlpha)
                                .clip(CircleShape)
                                .background(glowColor)
                        )
                    }
                    Surface(
                        onClick = { if (isActive || isReplay) onStopRecording() else onStartRecording() },
                        shape = CircleShape,
                        color = TallyRed,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .size(92.dp)
                            .border(4.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                            .testTag("primary_record_button")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isActive || isReplay) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                                contentDescription = if (isActive || isReplay) "Stop Recording" else "Start Recording",
                                tint = TextOnRed,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = if (isActive || isReplay) "STOP" else "REC",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = TextOnRed
                            )
                        }
                    }
                }

                if (isActive) {
                    OutlinedButton(
                        onClick = onPauseResume,
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp).testTag("pause_resume_button"),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = if (isPaused) "Resume" else "Pause",
                                tint = TallyAmber,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = if (isPaused) "GO" else "PAUSE",
                                style = MonoMetricStyle.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                color = TallyAmber
                            )
                        }
                    }
                } else if (isReplay) {
                    Button(
                        onClick = onSaveReplay,
                        colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp).testTag("save_replay_button"),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.Save, contentDescription = "Save Clip", modifier = Modifier.size(22.dp))
                            Text("SAVE", style = MonoMetricStyle.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }

            // Always-visible Live Microphone Detection Banner right inside the hero card
            LiveMicDetectionBanner(
                detectedMics = detectedMics,
                selectedMicId = selectedMicId,
                captureState = captureState,
                micPermissionGranted = micPermissionGranted,
                onTap = onTapMicBanner
            )
        }
    }
}

@Composable
private fun LiveMicDetectionBanner(
    detectedMics: List<DetectedMicDevice>,
    selectedMicId: Int?,
    captureState: CaptureRuntimeState,
    micPermissionGranted: Boolean,
    onTap: () -> Unit
) {
    val activeMic = detectedMics.firstOrNull { it.id == selectedMicId }
        ?: detectedMics.firstOrNull { it.isExternal }
        ?: detectedMics.firstOrNull()

    val isExternal = activeMic?.isExternal == true
    val isMuted = captureState.isMicMutedQuick
    val icon = when {
        !micPermissionGranted || isMuted -> Icons.Rounded.MicOff
        activeMic?.isUsb == true -> Icons.Rounded.Usb
        activeMic?.isBluetooth == true -> Icons.Rounded.BluetoothAudio
        activeMic?.isWiredHeadset == true -> Icons.Rounded.HeadsetMic
        isExternal -> Icons.Rounded.MicExternalOn
        else -> Icons.Rounded.Mic
    }

    val accent = when {
        !micPermissionGranted -> TallyAmber
        isMuted -> TallyRed
        captureState.signalStatus == SignalStatus.CLIPPING -> TallyRed
        captureState.signalStatus == SignalStatus.ACTIVE -> TallyEmerald
        isExternal -> TallyCyan
        else -> TallyEmerald
    }

    val statusTag = when {
        !micPermissionGranted -> "ENABLE"
        isMuted -> "MUTED"
        captureState.signalStatus == SignalStatus.CLIPPING -> "CLIP"
        captureState.signalStatus == SignalStatus.ACTIVE -> "LIVE"
        isExternal -> "PLUGGED IN"
        detectedMics.isEmpty() -> "NO MIC"
        else -> "DETECTED"
    }

    Surface(
        onClick = onTap,
        shape = RoundedCornerShape(12.dp),
        color = StudioVoid,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .testTag("live_mic_detection_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (!micPermissionGranted) {
                        "Tap to detect & enable microphone"
                    } else {
                        "${activeMic?.name ?: "No Mic"} • ${detectedMics.size} found"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = statusTag,
                    style = MonoMetricStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) tint.copy(alpha = 0.14f) else StudioSurfaceElevated,
        modifier = modifier
            .height(58.dp)
            .border(1.dp, if (highlighted) tint.copy(alpha = 0.6f) else StudioBorderSubtle, RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                color = if (highlighted) tint else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuickQualityDialog(
    current: StudioSettings,
    onDismiss: () -> Unit,
    onSelectPreset: (ResolutionPreset, Int, Int) -> Unit
) {
    data class QualityOption(val title: String, val desc: String, val res: ResolutionPreset, val fps: Int, val mbps: Int)
    val options = listOf(
        QualityOption("Save Space", "720p • 30 fps • 4 Mbps — small files", ResolutionPreset.HD_720, 30, 4),
        QualityOption("Standard HD", "1080p • 30 fps • 6 Mbps — everyday recording", ResolutionPreset.FHD_1080, 30, 6),
        QualityOption("Smooth Gaming", "1080p • 60 fps • 10 Mbps — crisp motion", ResolutionPreset.FHD_1080, 60, 10),
        QualityOption("Ultra Crisp", "1440p • 60 fps • 16 Mbps — max clarity", ResolutionPreset.QHD_1440, 60, 16)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Recording Quality") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Pick a ready-made quality preset. Fine-tune encoders anytime in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                options.forEach { opt ->
                    val selected = current.resolutionPreset == opt.res && current.fps == opt.fps
                    Surface(
                        onClick = { onSelectPreset(opt.res, opt.fps, opt.mbps) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (selected) TallyCyan else StudioBorderSubtle, RoundedCornerShape(10.dp))
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                text = opt.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) TallyCyan else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = opt.desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun captureViewBitmap(view: View): Bitmap? {
    if (view.width <= 0 || view.height <= 0) return null
    return runCatching {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        view.draw(canvas)
        bitmap
    }.getOrNull()
}
