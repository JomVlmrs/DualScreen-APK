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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicExternalOn
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.data.TransitionType
import com.example.input.ConnectedPeripheral
import com.example.input.HotkeyAction
import com.example.input.HotkeyBinding
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.plugins.ObsWsStatus
import com.example.plugins.VideoLutPreset
import com.example.ui.DockTab
import com.example.ui.StudioUiState
import com.example.ui.StudioViewModel
import com.example.ui.components.BroadcastMonitor
import com.example.ui.components.FloatingWidgetOptionsSheet
import com.example.ui.components.HotkeysModalSheet
import com.example.ui.components.ObsPluginsDockContent
import com.example.ui.components.ObsPluginsModalSheet
import com.example.ui.components.parseHexColor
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
    connectedPeripherals: List<ConnectedPeripheral>,
    hotkeyBindings: Map<HotkeyAction, HotkeyBinding?>,
    settings: StudioSettings,
    captureState: CaptureRuntimeState,
    onRequestScreenCapture: (isReplayMode: Boolean) -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onToggleFloatingWidget: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onRequestExit: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val rootView = LocalView.current
    var showCreateSceneDialog by remember { mutableStateOf(false) }
    var renamingScene by remember { mutableStateOf<SceneEntity?>(null) }
    var showAddSourceSheet by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showWidgetOptionsSheet by remember { mutableStateOf(false) }
    var showHotkeysSheet by remember { mutableStateOf(false) }
    var showPluginsSheet by remember { mutableStateOf(false) }
    var editingSource by remember { mutableStateOf<SourceEntity?>(null) }
    var editingAudioChannel by remember { mutableStateOf<AudioChannelEntity?>(null) }

    val installedPlugins by viewModel.installedPlugins.collectAsStateWithLifecycle()
    val obsWsState by viewModel.obsWsState.collectAsStateWithLifecycle()
    val hasActivePlugins = installedPlugins.any { it.enabled } ||
        settings.pluginConfig.videoLutPreset != VideoLutPreset.NATURAL ||
        settings.pluginConfig.vignetteStrength > 0.01f ||
        obsWsState.status == ObsWsStatus.CONNECTED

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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isDesktopWide = maxWidth >= 720.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Sleek OBS Broadcast Top Bar
            item {
                ObsStudioTopBar(
                    captureState = captureState,
                    studioModeEnabled = settings.studioModeEnabled,
                    hasConnectedPeripherals = connectedPeripherals.isNotEmpty(),
                    hasActivePlugins = hasActivePlugins,
                    onToggleStudioMode = { viewModel.toggleStudioMode() },
                    onToggleFloatingWidget = onToggleFloatingWidget,
                    onLongClickFloatingOptions = { showWidgetOptionsSheet = true },
                    onOpenPlugins = { showPluginsSheet = true },
                    onOpenHotkeys = { showHotkeysSheet = true },
                    onTakeSnapshot = {
                        val bmp = captureViewBitmap(rootView)
                        if (bmp != null) viewModel.saveSnapshotBitmap(bmp)
                    },
                    onRequestExit = onRequestExit
                )
            }

            // 2. Always-Visible OBS Broadcast Stage (Single Program View OR Dual Preview/Program Studio Mode)
            item {
                ObsBroadcastStage(
                    studioModeEnabled = settings.studioModeEnabled,
                    isWide = isDesktopWide,
                    previewScene = previewScene,
                    programScene = programScene,
                    previewSources = previewSources,
                    programSources = programSources,
                    selectedSourceId = uiState.selectedSourceId,
                    cameraPermissionGranted = uiState.cameraPermissionGranted,
                    captureState = captureState,
                    settings = settings,
                    onSelectSource = { sourceId ->
                        viewModel.selectSource(sourceId)
                        val activeList = if (settings.studioModeEnabled) previewSources else programSources
                        val src = activeList.firstOrNull { it.id == sourceId }
                        if (src?.type == SourceType.CAMERA.name && !uiState.cameraPermissionGranted) {
                            onRequestCameraPermission()
                        }
                    },
                    onDragSource = { src, nx, ny ->
                        viewModel.updateSource(src.copy(xFraction = nx, yFraction = ny))
                    },
                    onResizeSource = { src, nw, nh ->
                        viewModel.updateSource(src.copy(widthFraction = nw, heightFraction = nh))
                    },
                    onScaleSource = { src, nextScale ->
                        viewModel.updateSource(src.copy(scale = nextScale))
                    },
                    onEditSource = { editingSource = it },
                    onTriggerTransition = { type -> viewModel.triggerTransition(type) }
                )
            }

            // 3. Signature One-Tap Transport Command Deck (Right under stage for instant thumb access)
            item {
                TransportCommandDeck(
                    settings = settings,
                    captureState = captureState,
                    micPermissionGranted = uiState.micPermissionGranted,
                    onStartRecording = { onRequestScreenCapture(false) },
                    onStopRecording = { viewModel.stopRecording() },
                    onPauseResume = { viewModel.togglePauseResume() },
                    onStartReplayBuffer = { onRequestScreenCapture(true) },
                    onSaveReplay = { viewModel.saveReplayClip() },
                    onToggleMicMute = {
                        if (!uiState.micPermissionGranted) {
                            onRequestMicPermission()
                        } else {
                            viewModel.toggleMicMuteLive()
                        }
                    },
                    onOpenQuality = { showQualityDialog = true }
                )
            }

            // 4. Effortless Scene Switcher Pills, Live Mic Routing & Audio/Plugin Quick Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickSceneStrip(
                        scenes = scenes,
                        previewSceneId = uiState.previewSceneId,
                        programSceneId = uiState.programSceneId,
                        studioModeEnabled = settings.studioModeEnabled,
                        onSelectScene = { viewModel.selectPreviewScene(it) },
                        onCreateSceneClick = { showCreateSceneDialog = true },
                        onQuickTemplate = { viewModel.createTemplateScene(it) }
                    )

                    LiveMicDetectionBanner(
                        detectedMics = detectedMics,
                        selectedMicId = preferredMicDeviceId,
                        captureState = captureState,
                        micPermissionGranted = uiState.micPermissionGranted,
                        onRequestMicPermission = onRequestMicPermission,
                        onSelectMic = { viewModel.selectMicDevice(it) },
                        onRefreshMics = { viewModel.refreshMicrophones() }
                    )

                    StorytellingAudioOverlayStrip(
                        captureInternalAudio = settings.captureInternalAudio,
                        widgetVisibilityMode = settings.widgetVisibilityMode,
                        isFloatingWidgetVisible = captureState.isFloatingWidgetVisible,
                        activePluginCount = installedPlugins.count { it.enabled },
                        activeLutName = settings.pluginConfig.videoLutPreset
                            .takeIf { it != VideoLutPreset.NATURAL }?.displayName,
                        onToggleInternalAudio = {
                            viewModel.updateSettings { s -> s.copy(captureInternalAudio = !s.captureInternalAudio) }
                        },
                        onOpenWidgetOptions = { showWidgetOptionsSheet = true },
                        onOpenPlugins = { showPluginsSheet = true }
                    )
                }
            }

            // 5. OBS Docks: Side-by-Side Multi-Column on Tablets/Wide, Clean Tabbed Deck on Phones
            if (isDesktopWide) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = StudioSurface,
                            modifier = Modifier.weight(1f).border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
                        ) {
                            ScenesDockContent(
                                scenes = scenes,
                                previewSceneId = uiState.previewSceneId,
                                programSceneId = uiState.programSceneId,
                                studioModeEnabled = settings.studioModeEnabled,
                                onSelectScene = { viewModel.selectPreviewScene(it) },
                                onMoveScene = { s, up -> viewModel.moveSceneOrder(s, up) },
                                onRenameScene = { renamingScene = it },
                                onDuplicateScene = { viewModel.duplicateScene(it) },
                                onDeleteScene = { viewModel.deleteScene(it) },
                                onAddSceneClick = { showCreateSceneDialog = true },
                                onQuickTemplateScene = { viewModel.createTemplateScene(it) }
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = StudioSurface,
                            modifier = Modifier.weight(1.1f).border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
                        ) {
                            SourcesDockContent(
                                hasActiveScene = previewScene != null,
                                sources = previewSources,
                                selectedSourceId = uiState.selectedSourceId,
                                onSelectSource = { viewModel.selectSource(it) },
                                onEditSource = { editingSource = it },
                                onToggleVisibility = { viewModel.updateSource(it.copy(isVisible = !it.isVisible)) },
                                onToggleLock = { viewModel.updateSource(it.copy(isLocked = !it.isLocked)) },
                                onMoveSourceOrder = { s, up -> viewModel.moveSourceOrder(s, up) },
                                onDuplicateSource = { viewModel.duplicateSource(it) },
                                onFitSource = { viewModel.fitSourceToScreen(it) },
                                onCenterSource = { viewModel.centerSource(it) },
                                onResetSourceTransform = { viewModel.resetSourceTransform(it) },
                                onDeleteSource = { viewModel.deleteSource(it) },
                                onAddSourceClick = {
                                    if (previewScene == null) showCreateSceneDialog = true else showAddSourceSheet = true
                                },
                                onCreateSceneClick = { showCreateSceneDialog = true }
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = StudioSurface,
                            modifier = Modifier.weight(1.25f).border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
                        ) {
                            MixerDockContent(
                                channels = audioChannels,
                                captureState = captureState,
                                micPermissionGranted = uiState.micPermissionGranted,
                                isAudioMonitorEnabled = uiState.isAudioMonitorEnabled,
                                onRequestMicPermission = onRequestMicPermission,
                                onRefreshMics = { viewModel.refreshMicrophones() },
                                onToggleMonitor = { viewModel.toggleAudioMonitor() },
                                onUpdateChannel = { viewModel.updateAudioChannel(it) },
                                onOpenFilters = { editingAudioChannel = it }
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = StudioSurface,
                                modifier = Modifier.fillMaxWidth().border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
                            ) {
                                TransitionsDockContent(
                                    settings = settings,
                                    onUpdateTransition = { type, duration ->
                                        viewModel.updateSettings {
                                            it.copy(transitionType = type, transitionDurationMs = duration)
                                        }
                                    },
                                    onTriggerTransition = { type -> viewModel.triggerTransition(type) }
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = StudioSurface,
                                modifier = Modifier.fillMaxWidth().border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
                            ) {
                                ControlsDockContent(
                                    settings = settings,
                                    captureState = captureState,
                                    onStartRecording = { onRequestScreenCapture(false) },
                                    onStopRecording = { viewModel.stopRecording() },
                                    onPauseResume = { viewModel.togglePauseResume() },
                                    onStartReplayBuffer = { onRequestScreenCapture(true) },
                                    onSaveReplay = { viewModel.saveReplayClip() },
                                    onToggleStudioMode = { viewModel.toggleStudioMode() },
                                    onToggleFloatingWidget = onToggleFloatingWidget,
                                    onOpenWidgetOptions = { showWidgetOptionsSheet = true },
                                    onOpenQuality = { showQualityDialog = true },
                                    onOpenHotkeys = { showHotkeysSheet = true },
                                    onOpenPlugins = { showPluginsSheet = true },
                                    onOpenSettings = onOpenSettings,
                                    onExitStudio = onRequestExit
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                DockTab.SCENES -> ScenesDockContent(
                                    scenes = scenes,
                                    previewSceneId = uiState.previewSceneId,
                                    programSceneId = uiState.programSceneId,
                                    studioModeEnabled = settings.studioModeEnabled,
                                    onSelectScene = { viewModel.selectPreviewScene(it) },
                                    onMoveScene = { s, up -> viewModel.moveSceneOrder(s, up) },
                                    onRenameScene = { renamingScene = it },
                                    onDuplicateScene = { viewModel.duplicateScene(it) },
                                    onDeleteScene = { viewModel.deleteScene(it) },
                                    onAddSceneClick = { showCreateSceneDialog = true },
                                    onQuickTemplateScene = { viewModel.createTemplateScene(it) }
                                )

                                DockTab.SOURCES -> SourcesDockContent(
                                    hasActiveScene = previewScene != null,
                                    sources = previewSources,
                                    selectedSourceId = uiState.selectedSourceId,
                                    onSelectSource = { viewModel.selectSource(it) },
                                    onEditSource = { editingSource = it },
                                    onToggleVisibility = { viewModel.updateSource(it.copy(isVisible = !it.isVisible)) },
                                    onToggleLock = { viewModel.updateSource(it.copy(isLocked = !it.isLocked)) },
                                    onMoveSourceOrder = { s, up -> viewModel.moveSourceOrder(s, up) },
                                    onDuplicateSource = { viewModel.duplicateSource(it) },
                                    onFitSource = { viewModel.fitSourceToScreen(it) },
                                    onCenterSource = { viewModel.centerSource(it) },
                                    onResetSourceTransform = { viewModel.resetSourceTransform(it) },
                                    onDeleteSource = { viewModel.deleteSource(it) },
                                    onAddSourceClick = {
                                        if (previewScene == null) showCreateSceneDialog = true else showAddSourceSheet = true
                                    },
                                    onCreateSceneClick = { showCreateSceneDialog = true }
                                )

                                DockTab.MIXER -> MixerDockContent(
                                    channels = audioChannels,
                                    captureState = captureState,
                                    micPermissionGranted = uiState.micPermissionGranted,
                                    isAudioMonitorEnabled = uiState.isAudioMonitorEnabled,
                                    onRequestMicPermission = onRequestMicPermission,
                                    onRefreshMics = { viewModel.refreshMicrophones() },
                                    onToggleMonitor = { viewModel.toggleAudioMonitor() },
                                    onUpdateChannel = { viewModel.updateAudioChannel(it) },
                                    onOpenFilters = { editingAudioChannel = it }
                                )

                                DockTab.TRANSITIONS -> TransitionsDockContent(
                                    settings = settings,
                                    onUpdateTransition = { type, duration ->
                                        viewModel.updateSettings {
                                            it.copy(transitionType = type, transitionDurationMs = duration)
                                        }
                                    },
                                    onTriggerTransition = { type -> viewModel.triggerTransition(type) }
                                )

                                DockTab.PLUGINS -> ObsPluginsDockContent(
                                    pluginConfig = settings.pluginConfig,
                                    installedPlugins = installedPlugins,
                                    obsWsState = obsWsState,
                                    onInstallPluginZip = { viewModel.installPluginZip(it) },
                                    onTogglePluginEnabled = { id, en -> viewModel.toggleInstalledPlugin(id, en) },
                                    onUninstallPlugin = { viewModel.uninstallPlugin(it) },
                                    onAddOverlayFromPlugin = { path, label -> viewModel.addOverlayFromPlugin(path, label) },
                                    onApplyLutProfile = { viewModel.applyLutProfile(it) },
                                    onUpdatePluginConfig = { viewModel.updatePluginConfig(it) },
                                    onConnectObsWs = { viewModel.connectObsWebSocket() },
                                    onDisconnectObsWs = { viewModel.disconnectObsWebSocket() },
                                    onSyncObsRemote = { viewModel.syncObsRemoteState() },
                                    onTriggerObsRecordToggle = { viewModel.triggerObsRemoteRecordToggle() },
                                    onTriggerObsReplaySave = { viewModel.triggerObsRemoteReplaySave() },
                                    onSelectObsRemoteScene = { viewModel.selectObsRemoteScene(it) },
                                    onExportObsCollection = { viewModel.exportObsCollectionToUri(it) },
                                    onImportObsCollection = { viewModel.importObsCollectionFromUri(it) }
                                )

                                DockTab.CONTROLS -> ControlsDockContent(
                                    settings = settings,
                                    captureState = captureState,
                                    onStartRecording = { onRequestScreenCapture(false) },
                                    onStopRecording = { viewModel.stopRecording() },
                                    onPauseResume = { viewModel.togglePauseResume() },
                                    onStartReplayBuffer = { onRequestScreenCapture(true) },
                                    onSaveReplay = { viewModel.saveReplayClip() },
                                    onToggleStudioMode = { viewModel.toggleStudioMode() },
                                    onToggleFloatingWidget = onToggleFloatingWidget,
                                    onOpenWidgetOptions = { showWidgetOptionsSheet = true },
                                    onOpenQuality = { showQualityDialog = true },
                                    onOpenHotkeys = { showHotkeysSheet = true },
                                    onOpenPlugins = { showPluginsSheet = true },
                                    onOpenSettings = onOpenSettings,
                                    onExitStudio = onRequestExit
                                )
                            }
                        }
                    }
                }
            }

            // 6. Live OBS Status Bar Footer
            item {
                ObsStatusBar(
                    settings = settings,
                    captureState = captureState
                )
            }
        }

        // Countdown Overlay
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

    renamingScene?.let { scene ->
        RenameSceneDialog(
            initialName = scene.name,
            onDismiss = { renamingScene = null },
            onRename = { nextName -> viewModel.renameScene(scene, nextName) }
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

    if (showHotkeysSheet) {
        HotkeysModalSheet(
            peripherals = connectedPeripherals,
            hotkeysEnabled = settings.hotkeysEnabled,
            bindings = hotkeyBindings,
            onToggleEnabled = { enabled ->
                viewModel.updateSettings { it.copy(hotkeysEnabled = enabled) }
            },
            onBindAction = { action, binding ->
                viewModel.setHotkeyBinding(action, binding)
            },
            onResetDefaults = { viewModel.resetHotkeysToDefaults() },
            onDismiss = { showHotkeysSheet = false }
        )
    }

    if (showPluginsSheet) {
        ObsPluginsModalSheet(
            pluginConfig = settings.pluginConfig,
            installedPlugins = installedPlugins,
            obsWsState = obsWsState,
            onInstallPluginZip = { viewModel.installPluginZip(it) },
            onTogglePluginEnabled = { id, en -> viewModel.toggleInstalledPlugin(id, en) },
            onUninstallPlugin = { viewModel.uninstallPlugin(it) },
            onAddOverlayFromPlugin = { path, label -> viewModel.addOverlayFromPlugin(path, label) },
            onApplyLutProfile = { viewModel.applyLutProfile(it) },
            onUpdatePluginConfig = { viewModel.updatePluginConfig(it) },
            onConnectObsWs = { viewModel.connectObsWebSocket() },
            onDisconnectObsWs = { viewModel.disconnectObsWebSocket() },
            onSyncObsRemote = { viewModel.syncObsRemoteState() },
            onTriggerObsRecordToggle = { viewModel.triggerObsRemoteRecordToggle() },
            onTriggerObsReplaySave = { viewModel.triggerObsRemoteReplaySave() },
            onSelectObsRemoteScene = { viewModel.selectObsRemoteScene(it) },
            onExportObsCollection = { viewModel.exportObsCollectionToUri(it) },
            onImportObsCollection = { viewModel.importObsCollectionFromUri(it) },
            onDismiss = { showPluginsSheet = false }
        )
    }
}

@Composable
private fun ObsStudioTopBar(
    captureState: CaptureRuntimeState,
    studioModeEnabled: Boolean,
    hasConnectedPeripherals: Boolean,
    hasActivePlugins: Boolean,
    onToggleStudioMode: () -> Unit,
    onToggleFloatingWidget: () -> Unit,
    onLongClickFloatingOptions: () -> Unit,
    onOpenPlugins: () -> Unit,
    onOpenHotkeys: () -> Unit,
    onTakeSnapshot: () -> Unit,
    onRequestExit: () -> Unit
) {
    val isRec = captureState.status == CaptureStatus.RECORDING
    val isPaused = captureState.status == CaptureStatus.PAUSED
    val isReplay = captureState.status == CaptureStatus.REPLAY_BUFFER

    val statusColor = when {
        isRec -> TallyRed
        isPaused -> TallyAmber
        isReplay -> TallyCyan
        else -> TallyEmerald
    }
    val statusText = when {
        isRec -> "ON AIR"
        isPaused -> "PAUSED"
        isReplay -> "REPLAY"
        else -> "STANDBY"
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.linearGradient(listOf(TallyCyan, Color(0xFF0EA5E9)))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "DS",
                    style = MonoMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    color = StudioVoid
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "DualScreen Studio",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(statusColor))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "$statusText • ${if (studioModeEnabled) "Studio Mode" else "Single View"}",
                        style = MonoMetricStyle.copy(fontSize = 10.sp),
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                onClick = onToggleStudioMode,
                shape = RoundedCornerShape(10.dp),
                color = if (studioModeEnabled) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceElevated,
                modifier = Modifier
                    .height(48.dp)
                    .border(
                        1.dp,
                        if (studioModeEnabled) TallyCyan else StudioBorderSubtle,
                        RoundedCornerShape(10.dp)
                    )
                    .testTag("studio_mode_toggle")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.VerticalSplit,
                        contentDescription = "Toggle Studio Mode",
                        tint = if (studioModeEnabled) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (studioModeEnabled) "Studio" else "Single",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (studioModeEnabled) TallyCyan else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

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
                    modifier = Modifier.padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.PictureInPictureAlt,
                        contentDescription = "Toggle Floating Widget",
                        tint = if (captureState.isFloatingWidgetVisible) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Float",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (captureState.isFloatingWidgetVisible) TallyCyan else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Surface(
                onClick = onOpenPlugins,
                shape = RoundedCornerShape(10.dp),
                color = if (hasActivePlugins) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceElevated,
                modifier = Modifier
                    .size(48.dp)
                    .border(
                        1.dp,
                        if (hasActivePlugins) TallyCyan else StudioBorderSubtle,
                        RoundedCornerShape(10.dp)
                    )
                    .testTag("open_plugins_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Extension,
                        contentDescription = "OBS Plugins & Zip Manager",
                        tint = if (hasActivePlugins) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Surface(
                onClick = onOpenHotkeys,
                shape = RoundedCornerShape(10.dp),
                color = StudioSurfaceElevated,
                modifier = Modifier
                    .size(48.dp)
                    .border(
                        1.dp,
                        if (hasConnectedPeripherals) TallyEmerald.copy(alpha = 0.7f) else StudioBorderSubtle,
                        RoundedCornerShape(10.dp)
                    )
                    .testTag("open_hotkeys_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Keyboard,
                        contentDescription = "Mouse & Keyboard Hotkeys",
                        tint = if (hasConnectedPeripherals) TallyEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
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
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Surface(
                onClick = onRequestExit,
                shape = RoundedCornerShape(10.dp),
                color = StudioSurfaceElevated,
                modifier = Modifier
                    .size(48.dp)
                    .border(1.dp, TallyRed.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .testTag("exit_studio_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.PowerSettingsNew,
                        contentDescription = "Exit Studio",
                        tint = TallyRed,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ObsBroadcastStage(
    studioModeEnabled: Boolean,
    isWide: Boolean,
    previewScene: SceneEntity?,
    programScene: SceneEntity?,
    previewSources: List<SourceEntity>,
    programSources: List<SourceEntity>,
    selectedSourceId: Long?,
    cameraPermissionGranted: Boolean,
    captureState: CaptureRuntimeState,
    settings: StudioSettings,
    onSelectSource: (Long?) -> Unit,
    onDragSource: (SourceEntity, Float, Float) -> Unit,
    onResizeSource: (SourceEntity, Float, Float) -> Unit,
    onScaleSource: (SourceEntity, Float) -> Unit,
    onEditSource: (SourceEntity) -> Unit,
    onTriggerTransition: (TransitionType?) -> Unit
) {
    if (studioModeEnabled) {
        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BroadcastMonitor(
                    label = "PREVIEW",
                    accentColor = PreviewCyan,
                    scene = previewScene,
                    sources = previewSources,
                    isLiveRecording = false,
                    micLevelNormalized = captureState.micDbNormalized,
                    cameraPermissionGranted = cameraPermissionGranted,
                    selectedSourceId = selectedSourceId,
                    interactive = true,
                    transitionType = settings.transitionType,
                    transitionDurationMs = settings.transitionDurationMs,
                    videoLutPreset = settings.pluginConfig.videoLutPreset,
                    vignetteStrength = settings.pluginConfig.vignetteStrength,
                    onSelectSource = onSelectSource,
                    onDragSource = onDragSource,
                    onResizeSource = onResizeSource,
                    onScaleSource = onScaleSource,
                    onSecondaryClickSource = onEditSource,
                    modifier = Modifier.weight(1f)
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.width(104.dp)
                ) {
                    Button(
                        onClick = { onTriggerTransition(null) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("transition_button")
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Transition to Program", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Go", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onTriggerTransition(TransitionType.CUT) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Cut", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onTriggerTransition(TransitionType.FADE) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Fade", style = MaterialTheme.typography.labelMedium)
                    }
                }

                BroadcastMonitor(
                    label = "PROGRAM",
                    accentColor = ProgramGreen,
                    scene = programScene,
                    sources = programSources,
                    isLiveRecording = captureState.status == CaptureStatus.RECORDING,
                    micLevelNormalized = captureState.micDbNormalized,
                    cameraPermissionGranted = cameraPermissionGranted,
                    selectedSourceId = null,
                    interactive = false,
                    transitionType = settings.transitionType,
                    transitionDurationMs = settings.transitionDurationMs,
                    videoLutPreset = settings.pluginConfig.videoLutPreset,
                    vignetteStrength = settings.pluginConfig.vignetteStrength,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BroadcastMonitor(
                        label = "PREVIEW",
                        accentColor = PreviewCyan,
                        scene = previewScene,
                        sources = previewSources,
                        isLiveRecording = false,
                        micLevelNormalized = captureState.micDbNormalized,
                        cameraPermissionGranted = cameraPermissionGranted,
                        selectedSourceId = selectedSourceId,
                        interactive = true,
                        transitionType = settings.transitionType,
                        transitionDurationMs = settings.transitionDurationMs,
                        videoLutPreset = settings.pluginConfig.videoLutPreset,
                        vignetteStrength = settings.pluginConfig.vignetteStrength,
                        onSelectSource = onSelectSource,
                        onDragSource = onDragSource,
                        onResizeSource = onResizeSource,
                        onScaleSource = onScaleSource,
                        onSecondaryClickSource = onEditSource,
                        modifier = Modifier.weight(1f)
                    )
                    BroadcastMonitor(
                        label = "PROGRAM",
                        accentColor = ProgramGreen,
                        scene = programScene,
                        sources = programSources,
                        isLiveRecording = captureState.status == CaptureStatus.RECORDING,
                        micLevelNormalized = captureState.micDbNormalized,
                        cameraPermissionGranted = cameraPermissionGranted,
                        selectedSourceId = null,
                        interactive = false,
                        transitionType = settings.transitionType,
                        transitionDurationMs = settings.transitionDurationMs,
                        videoLutPreset = settings.pluginConfig.videoLutPreset,
                        vignetteStrength = settings.pluginConfig.vignetteStrength,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onTriggerTransition(TransitionType.CUT) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Cut", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = { onTriggerTransition(null) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("transition_button")
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Transition -> ${previewScene?.name ?: "Program"} (${settings.transitionType.displayName})",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    } else {
        BroadcastMonitor(
            label = "PROGRAM",
            accentColor = if (captureState.status == CaptureStatus.RECORDING) TallyRed else TallyCyan,
            scene = programScene,
            sources = programSources,
            isLiveRecording = captureState.status == CaptureStatus.RECORDING,
            micLevelNormalized = captureState.micDbNormalized,
            cameraPermissionGranted = cameraPermissionGranted,
            selectedSourceId = selectedSourceId,
            interactive = true,
            transitionType = settings.transitionType,
            transitionDurationMs = settings.transitionDurationMs,
            videoLutPreset = settings.pluginConfig.videoLutPreset,
            vignetteStrength = settings.pluginConfig.vignetteStrength,
            onSelectSource = onSelectSource,
            onDragSource = onDragSource,
            onResizeSource = onResizeSource,
            onScaleSource = onScaleSource,
            onSecondaryClickSource = onEditSource,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun QuickSceneStrip(
    scenes: List<SceneEntity>,
    previewSceneId: Long,
    programSceneId: Long,
    studioModeEnabled: Boolean,
    onSelectScene: (Long) -> Unit,
    onCreateSceneClick: () -> Unit,
    onQuickTemplate: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (scenes.isEmpty()) {
            Surface(
                onClick = { onQuickTemplate("DISPLAY") },
                shape = RoundedCornerShape(10.dp),
                color = StudioSurfaceElevated,
                modifier = Modifier.height(48.dp).border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Screen Scene", style = MaterialTheme.typography.labelMedium)
                }
            }
            Surface(
                onClick = { onQuickTemplate("GAMING_PIP") },
                shape = RoundedCornerShape(10.dp),
                color = StudioSurfaceElevated,
                modifier = Modifier.height(48.dp).border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = TallyEmerald, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Screen + Cam Scene", style = MaterialTheme.typography.labelMedium)
                }
            }
        } else {
            scenes.forEach { scene ->
                val isProg = scene.id == programSceneId
                val isPrev = scene.id == previewSceneId
                val accent = parseHexColor(scene.accentHex, TallyCyan)
                val borderCol = when {
                    isProg -> ProgramGreen
                    isPrev && studioModeEnabled -> PreviewCyan
                    else -> StudioBorderSubtle
                }
                Surface(
                    onClick = { onSelectScene(scene.id) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isProg || isPrev) StudioSurfaceElevated else StudioVoid,
                    modifier = Modifier
                        .height(48.dp)
                        .border(if (isProg || isPrev) 1.5.dp else 1.dp, borderCol, RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accent))
                        Text(
                            text = scene.name,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isProg || isPrev) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isProg) ProgramGreen else if (isPrev && studioModeEnabled) PreviewCyan else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        Surface(
            onClick = onCreateSceneClick,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.height(48.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add new scene", tint = TallyCyan, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(3.dp))
                Text("Scene", style = MaterialTheme.typography.labelMedium, color = TallyCyan)
            }
        }
    }
}

@Composable
private fun TransportCommandDeck(
    settings: StudioSettings,
    captureState: CaptureRuntimeState,
    micPermissionGranted: Boolean,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onPauseResume: () -> Unit,
    onStartReplayBuffer: () -> Unit,
    onSaveReplay: () -> Unit,
    onToggleMicMute: () -> Unit,
    onOpenQuality: () -> Unit
) {
    val isActive = captureState.status == CaptureStatus.RECORDING || captureState.status == CaptureStatus.PAUSED
    val isRecording = captureState.status == CaptureStatus.RECORDING
    val isPaused = captureState.status == CaptureStatus.PAUSED
    val isReplay = captureState.status == CaptureStatus.REPLAY_BUFFER
    val micOn = micPermissionGranted && settings.captureMic && !captureState.isMicMutedQuick

    val pulseScale by rememberInfiniteTransition(label = "deck_pulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "deck_scale"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = when {
                    isRecording -> TallyRed.copy(alpha = 0.65f)
                    isPaused -> TallyAmber.copy(alpha = 0.65f)
                    isReplay -> TallyCyan.copy(alpha = 0.65f)
                    else -> StudioBorderSubtle
                },
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Signature Tactile Start / Stop Recording Pill
            Surface(
                onClick = { if (isActive || isReplay) onStopRecording() else onStartRecording() },
                shape = RoundedCornerShape(12.dp),
                color = TallyRed,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .weight(1.45f)
                    .height(52.dp)
                    .testTag("primary_record_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .then(if (isRecording) Modifier.scale(pulseScale) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isActive || isReplay) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                            contentDescription = if (isActive || isReplay) "Stop Recording" else "Start Recording",
                            tint = TextOnRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = if (isActive || isReplay) "STOP" else "START REC",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = TextOnRed
                        )
                        Text(
                            text = if (isActive || isReplay) {
                                DualScreenCaptureService.formatTimecode(captureState.elapsedMs)
                            } else {
                                "${settings.resolutionPreset.shortEdge}p • ${settings.fps} fps"
                            },
                            style = MonoTimecodeStyle.copy(fontSize = 10.sp),
                            color = TextOnRed.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            // Pause or Replay Quick Button
            if (isActive) {
                Surface(
                    onClick = onPauseResume,
                    shape = RoundedCornerShape(12.dp),
                    color = StudioSurfaceElevated,
                    modifier = Modifier
                        .height(52.dp)
                        .border(1.dp, TallyAmber.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .testTag("pause_resume_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = if (isPaused) "Resume" else "Pause",
                            tint = TallyAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isPaused) "Resume" else "Pause",
                            style = MaterialTheme.typography.labelMedium,
                            color = TallyAmber
                        )
                    }
                }
            } else {
                Surface(
                    onClick = if (isReplay) onSaveReplay else onStartReplayBuffer,
                    shape = RoundedCornerShape(12.dp),
                    color = if (isReplay) TallyCyan.copy(alpha = 0.16f) else StudioSurfaceElevated,
                    modifier = Modifier
                        .height(52.dp)
                        .border(1.dp, if (isReplay) TallyCyan else StudioBorderSubtle, RoundedCornerShape(12.dp))
                        .testTag(if (isReplay) "save_replay_button" else "replay_buffer_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isReplay) Icons.Rounded.Save else Icons.Rounded.Replay,
                            contentDescription = if (isReplay) "Save Replay" else "Replay Buffer",
                            tint = TallyCyan,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isReplay) "Save" else "Replay",
                            style = MaterialTheme.typography.labelMedium,
                            color = TallyCyan
                        )
                    }
                }
            }

            // One-Tap Mic Mute Button
            Surface(
                onClick = onToggleMicMute,
                shape = RoundedCornerShape(12.dp),
                color = (if (micOn) TallyEmerald else TallyRed).copy(alpha = 0.16f),
                modifier = Modifier
                    .height(52.dp)
                    .border(
                        1.dp,
                        (if (micOn) TallyEmerald else TallyRed).copy(alpha = 0.65f),
                        RoundedCornerShape(12.dp)
                    )
                    .testTag("mic_toggle_tile")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (micOn) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                        contentDescription = if (micOn) "Mute Microphone" else "Unmute Microphone",
                        tint = if (micOn) TallyEmerald else TallyRed,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = when {
                            !micPermissionGranted -> "Mic"
                            micOn -> "Mic"
                            else -> "Muted"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (micOn) TallyEmerald else TallyRed
                    )
                }
            }

            // Quality Gear Quick Button
            Surface(
                onClick = onOpenQuality,
                shape = RoundedCornerShape(12.dp),
                color = StudioSurfaceElevated,
                modifier = Modifier
                    .size(52.dp)
                    .border(1.dp, StudioBorderSubtle, RoundedCornerShape(12.dp))
                    .testTag("quick_quality_tile")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Recording Quality",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveMicDetectionBanner(
    detectedMics: List<DetectedMicDevice>,
    selectedMicId: Int?,
    captureState: CaptureRuntimeState,
    micPermissionGranted: Boolean,
    onRequestMicPermission: () -> Unit,
    onSelectMic: (Int?) -> Unit,
    onRefreshMics: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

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
        else -> "READY"
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = {
                if (!micPermissionGranted) {
                    onRequestMicPermission()
                } else {
                    onRefreshMics()
                    menuExpanded = true
                }
            },
            shape = RoundedCornerShape(12.dp),
            color = StudioSurface,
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
                            "Tap to allow microphone"
                        } else if (selectedMicId == null) {
                            "Mic: Auto (${activeMic?.name ?: "No Mic"})"
                        } else {
                            "Mic: ${activeMic?.name ?: "Built-in Mic"}"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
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
                    if (micPermissionGranted) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Choose microphone",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = {
                    Column {
                        Text("Auto (System Default)", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Auto-switches when headset/USB/BT mic plugs in",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                trailingIcon = {
                    if (selectedMicId == null) Icon(Icons.Rounded.Check, contentDescription = null, tint = TallyCyan)
                },
                onClick = {
                    onSelectMic(null)
                    menuExpanded = false
                }
            )
            detectedMics.forEach { device ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(device.name, fontWeight = FontWeight.Medium)
                            val rateText = device.sampleRates.maxOrNull()?.let { " • ${it / 1000} kHz" }.orEmpty()
                            Text(
                                "${device.typeLabel}$rateText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (device.isExternal) Icons.Rounded.MicExternalOn else Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = if (device.isExternal) TallyEmerald else TallyCyan
                        )
                    },
                    trailingIcon = {
                        if (selectedMicId == device.id) Icon(Icons.Rounded.Check, contentDescription = null, tint = TallyCyan)
                    },
                    onClick = {
                        onSelectMic(device.id)
                        menuExpanded = false
                    }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Rescan Microphones") },
                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null, tint = TallyCyan) },
                onClick = {
                    onRefreshMics()
                    menuExpanded = false
                }
            )
        }
    }
}

@Composable
private fun StorytellingAudioOverlayStrip(
    captureInternalAudio: Boolean,
    widgetVisibilityMode: String,
    isFloatingWidgetVisible: Boolean,
    activePluginCount: Int,
    activeLutName: String?,
    onToggleInternalAudio: () -> Unit,
    onOpenWidgetOptions: () -> Unit,
    onOpenPlugins: () -> Unit
) {
    val activeMode = remember(widgetVisibilityMode) {
        runCatching { WidgetRecordingVisibility.valueOf(widgetVisibilityMode) }
            .getOrDefault(WidgetRecordingVisibility.AUTO_HIDE)
    }
    val modeInfo = widgetModeInfoFor(activeMode)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            onClick = onToggleInternalAudio,
            shape = RoundedCornerShape(10.dp),
            color = if (captureInternalAudio) TallyEmerald.copy(alpha = 0.12f) else StudioSurface,
            modifier = Modifier
                .height(48.dp)
                .border(
                    1.dp,
                    if (captureInternalAudio) TallyEmerald.copy(alpha = 0.55f) else StudioBorderSubtle,
                    RoundedCornerShape(10.dp)
                )
                .testTag("toggle_game_audio_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (captureInternalAudio) TallyEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (captureInternalAudio) "Game Audio: ON" else "Game Audio: OFF",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (captureInternalAudio) TallyEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        Surface(
            onClick = onOpenWidgetOptions,
            shape = RoundedCornerShape(10.dp),
            color = StudioSurface,
            modifier = Modifier
                .height(48.dp)
                .border(
                    1.dp,
                    if (isFloatingWidgetVisible) modeInfo.accent.copy(alpha = 0.6f) else StudioBorderSubtle,
                    RoundedCornerShape(10.dp)
                )
                .testTag("floating_widget_option_card")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = modeInfo.icon,
                    contentDescription = null,
                    tint = modeInfo.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = when (activeMode) {
                        WidgetRecordingVisibility.AUTO_HIDE -> "Pill: Auto-Hide"
                        WidgetRecordingVisibility.GHOST -> "Cutscene Mic Pill"
                        WidgetRecordingVisibility.VISIBLE -> "Pill: Visible"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
        }

        Surface(
            onClick = onOpenPlugins,
            shape = RoundedCornerShape(10.dp),
            color = if (activePluginCount > 0 || activeLutName != null) TallyCyan.copy(alpha = 0.14f) else StudioSurface,
            modifier = Modifier
                .height(48.dp)
                .border(
                    1.dp,
                    if (activePluginCount > 0 || activeLutName != null) TallyCyan.copy(alpha = 0.6f) else StudioBorderSubtle,
                    RoundedCornerShape(10.dp)
                )
                .testTag("quick_plugins_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = if (activePluginCount > 0 || activeLutName != null) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = when {
                        activeLutName != null -> "LUT: $activeLutName"
                        activePluginCount > 0 -> "$activePluginCount Plugin${if (activePluginCount == 1) "" else "s"} Active"
                        else -> "OBS Plugins (.zip)"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (activePluginCount > 0 || activeLutName != null) TallyCyan else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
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
