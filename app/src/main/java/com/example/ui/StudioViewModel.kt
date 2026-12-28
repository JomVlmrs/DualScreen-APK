package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DualScreenApp
import com.example.capture.CaptureRuntimeState
import com.example.capture.CaptureStateHolder
import com.example.capture.CaptureStatus
import com.example.capture.DetectedMicDevice
import com.example.capture.DeviceCapabilities
import com.example.capture.DualScreenCaptureService
import com.example.capture.FloatingWidgetService
import com.example.capture.WidgetRecordingVisibility
import com.example.data.AudioChannelEntity
import com.example.data.RecordingEntity
import com.example.data.SceneEntity
import com.example.data.SourceEntity
import com.example.data.SourceType
import com.example.data.StudioSettings
import com.example.data.TransitionType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DockTab(val label: String) {
    SCENES("Scenes"),
    SOURCES("Layers"),
    MIXER("Mixer"),
    TRANSITIONS("Effects")
}

data class StudioUiState(
    val previewSceneId: Long = 0L,
    val programSceneId: Long = 0L,
    val selectedSourceId: Long? = null,
    val activeDockTab: DockTab = DockTab.MIXER,
    val countdownRemaining: Int = 0,
    val isTransitioning: Boolean = false,
    val lastTransitionToken: Long = 0L,
    val statusBanner: String? = null,
    val lastOptimizationMessage: String? = null,
    val rtmpCheckInProgress: Boolean = false,
    val rtmpStatusMessage: String? = null,
    val micPermissionGranted: Boolean = false,
    val cameraPermissionGranted: Boolean = false,
    val isAudioMonitorEnabled: Boolean = false
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as DualScreenApp).container
    private val repository = container.studioRepository
    private val prefsRepo = container.preferencesRepository
    private val audioMeter = container.audioMeterManager

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val scenes: StateFlow<List<SceneEntity>> = repository.scenes.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val allSources: StateFlow<List<SourceEntity>> = repository.allSources.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val audioChannels: StateFlow<List<AudioChannelEntity>> = repository.audioChannels.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val recordings: StateFlow<List<RecordingEntity>> = repository.recordings.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val settings: StateFlow<StudioSettings> = prefsRepo.settingsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), StudioSettings()
    )

    val captureState: StateFlow<CaptureRuntimeState> = CaptureStateHolder.state

    val detectedMics: StateFlow<List<DetectedMicDevice>> = audioMeter.detectedMics
    val preferredMicDeviceId: StateFlow<Int?> = audioMeter.preferredDeviceId

    private var countdownJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            repository.syncMediaStoreRecordings()
        }
        viewModelScope.launch {
            audioMeter.plugEventMessage.collect { eventMsg ->
                if (eventMsg != null) {
                    postBanner(eventMsg)
                    audioMeter.consumePlugEvent()
                }
            }
        }
        viewModelScope.launch {
            prefsRepo.settingsFlow
                .map { it.widgetVisibilityMode }
                .distinctUntilChanged()
                .collect { modeStr ->
                    val mode = runCatching { WidgetRecordingVisibility.valueOf(modeStr) }
                        .getOrDefault(WidgetRecordingVisibility.AUTO_HIDE)
                    CaptureStateHolder.update { it.copy(widgetVisibilityMode = mode) }
                }
        }
        viewModelScope.launch {
            CaptureStateHolder.state
                .map { it.isMicMutedQuick }
                .distinctUntilChanged()
                .collect { muted ->
                    val micChannel = audioChannels.value.firstOrNull { it.channelType == "MIC" }
                    if (micChannel != null && micChannel.isMuted != muted) {
                        repository.updateAudioChannel(micChannel.copy(isMuted = muted))
                    }
                }
        }
        viewModelScope.launch {
            repository.scenes.collect { list ->
                if (list.isNotEmpty()) {
                    _uiState.update { current ->
                        val previewValid = list.any { it.id == current.previewSceneId }
                        val programValid = list.any { it.id == current.programSceneId }
                        current.copy(
                            previewSceneId = if (previewValid) current.previewSceneId else list.first().id,
                            programSceneId = if (programValid) current.programSceneId else list.first().id
                        )
                    }
                } else {
                    _uiState.update { current ->
                        current.copy(
                            previewSceneId = 0L,
                            programSceneId = 0L,
                            selectedSourceId = null
                        )
                    }
                }
            }
        }
    }

    fun syncPermissions(micGranted: Boolean, cameraGranted: Boolean) {
        _uiState.update {
            it.copy(
                micPermissionGranted = micGranted,
                cameraPermissionGranted = cameraGranted
            )
        }
        audioMeter.refreshDetectedMicrophones()
        if (micGranted && _uiState.value.isAudioMonitorEnabled && captureState.value.status == CaptureStatus.IDLE) {
            audioMeter.startMonitoring()
        }
    }

    fun toggleAudioMonitor() {
        val next = !_uiState.value.isAudioMonitorEnabled
        _uiState.update { it.copy(isAudioMonitorEnabled = next) }
        if (next && captureState.value.status == CaptureStatus.IDLE) {
            audioMeter.startMonitoring()
        } else {
            audioMeter.stopMonitoring()
        }
    }

    fun selectMicDevice(deviceId: Int?) {
        audioMeter.selectPreferredDevice(deviceId)
        val label = detectedMics.value.firstOrNull { it.id == deviceId }?.name ?: "Auto (System Default)"
        postBanner("Microphone set to $label")
    }

    fun refreshMicrophones() {
        val list = audioMeter.refreshDetectedMicrophones()
        postBanner("Detected ${list.size} microphone input(s)")
    }

    fun selectDockTab(tab: DockTab) {
        _uiState.update { it.copy(activeDockTab = tab) }
        // Automatically activate live mic VU meter when opening the Audio mixer tab (just like OBS Studio)
        if (tab == DockTab.MIXER && _uiState.value.micPermissionGranted && captureState.value.status == CaptureStatus.IDLE) {
            if (!_uiState.value.isAudioMonitorEnabled) {
                _uiState.update { it.copy(isAudioMonitorEnabled = true) }
            }
            audioMeter.startMonitoring()
        }
    }

    fun selectPreviewScene(sceneId: Long) {
        _uiState.update {
            it.copy(
                previewSceneId = sceneId,
                selectedSourceId = null,
                // In single-canvas mode (Studio Mode off), selecting a scene immediately updates Program
                programSceneId = if (!settings.value.studioModeEnabled) sceneId else it.programSceneId
            )
        }
    }

    fun triggerTransition(overrideType: TransitionType? = null) {
        val previewId = _uiState.value.previewSceneId
        if (previewId == 0L) return
        val duration = settings.value.transitionDurationMs.toLong().coerceIn(80L, 1200L)
        viewModelScope.launch {
            if (overrideType != null) {
                prefsRepo.update { it.copy(transitionType = overrideType) }
            }
            _uiState.update {
                it.copy(
                    isTransitioning = true,
                    programSceneId = previewId,
                    lastTransitionToken = System.currentTimeMillis()
                )
            }
            val sceneName = scenes.value.firstOrNull { it.id == previewId }?.name ?: "Scene"
            CaptureStateHolder.update { it.copy(activeSceneName = sceneName) }
            delay(duration)
            _uiState.update { it.copy(isTransitioning = false) }
        }
    }

    fun toggleStudioMode() {
        viewModelScope.launch {
            val nextEnabled = !settings.value.studioModeEnabled
            prefsRepo.update { it.copy(studioModeEnabled = nextEnabled) }
            if (!nextEnabled) {
                _uiState.update { it.copy(programSceneId = it.previewSceneId) }
            }
        }
    }

    // Scene CRUD
    fun createScene(name: String, subtitle: String, accentHex: String) {
        viewModelScope.launch {
            val nextNum = scenes.value.size + 1
            val finalName = name.trim().ifEmpty { if (nextNum == 1) "Scene" else "Scene $nextNum" }
            val newId = repository.createScene(finalName, subtitle, accentHex, scenes.value.size)
            _uiState.update {
                it.copy(
                    previewSceneId = newId,
                    programSceneId = if (!settings.value.studioModeEnabled || scenes.value.isEmpty()) newId else it.programSceneId,
                    selectedSourceId = null,
                    statusBanner = "Created empty scene \"$finalName\""
                )
            }
        }
    }

    fun renameScene(scene: SceneEntity, newName: String) {
        viewModelScope.launch {
            repository.updateScene(scene.copy(name = newName.trim().ifEmpty { scene.name }))
        }
    }

    fun duplicateScene(scene: SceneEntity) {
        viewModelScope.launch {
            val newId = repository.duplicateScene(scene, scenes.value.size)
            _uiState.update { it.copy(previewSceneId = newId, statusBanner = "Duplicated \"${scene.name}\"") }
        }
    }

    fun deleteScene(scene: SceneEntity) {
        viewModelScope.launch {
            repository.deleteScene(scene)
            postBanner("Deleted \"${scene.name}\"")
        }
    }

    // Source CRUD
    fun selectSource(sourceId: Long?) {
        _uiState.update { it.copy(selectedSourceId = sourceId) }
    }

    fun addSource(
        sceneId: Long,
        name: String,
        type: SourceType,
        textContent: String = "",
        imageUri: String = "",
        tintHex: String = "#151822"
    ) {
        viewModelScope.launch {
            val currentSources = allSources.value.filter { it.sceneId == sceneId }
            val nextZ = (currentSources.maxOfOrNull { it.zOrder } ?: -1) + 1
            val source = when (type) {
                SourceType.DISPLAY -> SourceEntity(
                    sceneId = sceneId, name = name, type = type.name, zOrder = nextZ,
                    xFraction = 0f, yFraction = 0f, widthFraction = 1f, heightFraction = 1f
                )
                SourceType.CAMERA -> SourceEntity(
                    sceneId = sceneId, name = name, type = type.name, zOrder = nextZ,
                    xFraction = 0.68f, yFraction = 0.08f, widthFraction = 0.27f, heightFraction = 0.36f,
                    cornerRadiusDp = 10f, borderHex = "#22D3EE", borderWidthDp = 1.5f
                )
                SourceType.IMAGE -> SourceEntity(
                    sceneId = sceneId, name = name, type = type.name, zOrder = nextZ,
                    xFraction = 0.06f, yFraction = 0.08f, widthFraction = 0.28f, heightFraction = 0.28f,
                    cornerRadiusDp = 8f, imageUri = imageUri
                )
                SourceType.TEXT -> SourceEntity(
                    sceneId = sceneId, name = name, type = type.name, zOrder = nextZ,
                    xFraction = 0.08f, yFraction = 0.74f, widthFraction = 0.60f, heightFraction = 0.16f,
                    textContent = textContent.ifBlank { "LIVE ON DUALSCREEN" },
                    tintHex = "#0C0E14", borderHex = "#22D3EE", borderWidthDp = 1f, cornerRadiusDp = 6f
                )
                SourceType.COLOR -> SourceEntity(
                    sceneId = sceneId, name = name, type = type.name, zOrder = 0,
                    xFraction = 0f, yFraction = 0f, widthFraction = 1f, heightFraction = 1f,
                    tintHex = tintHex
                )
                SourceType.CLOCK -> SourceEntity(
                    sceneId = sceneId, name = name, type = type.name, zOrder = nextZ,
                    xFraction = 0.70f, yFraction = 0.06f, widthFraction = 0.25f, heightFraction = 0.12f,
                    tintHex = "#0C0E14", cornerRadiusDp = 6f
                )
                SourceType.AUDIO_BAR -> SourceEntity(
                    sceneId = sceneId, name = name, type = type.name, zOrder = nextZ,
                    xFraction = 0.62f, yFraction = 0.85f, widthFraction = 0.34f, heightFraction = 0.08f,
                    borderHex = "#10B981"
                )
            }
            val id = repository.addSource(source)
            _uiState.update { it.copy(selectedSourceId = id) }
            postBanner("Added $name")
        }
    }

    fun updateSource(source: SourceEntity) {
        viewModelScope.launch { repository.updateSource(source) }
    }

    fun moveSourceOrder(source: SourceEntity, moveUp: Boolean) {
        viewModelScope.launch {
            val siblings = allSources.value
                .filter { it.sceneId == source.sceneId }
                .sortedBy { it.zOrder }
                .toMutableList()
            val idx = siblings.indexOfFirst { it.id == source.id }
            if (idx == -1) return@launch
            val swapIdx = if (moveUp) idx + 1 else idx - 1
            if (swapIdx !in siblings.indices) return@launch
            val temp = siblings[idx]
            siblings[idx] = siblings[swapIdx]
            siblings[swapIdx] = temp
            siblings.forEachIndexed { index, item ->
                repository.updateSource(item.copy(zOrder = index))
            }
        }
    }

    fun deleteSource(source: SourceEntity) {
        viewModelScope.launch {
            repository.deleteSource(source)
            if (_uiState.value.selectedSourceId == source.id) {
                _uiState.update { it.copy(selectedSourceId = null) }
            }
        }
    }

    // Audio mixer
    fun updateAudioChannel(channel: AudioChannelEntity) {
        viewModelScope.launch {
            repository.updateAudioChannel(channel)
            if (channel.channelType == "MIC") {
                val prevMuted = CaptureStateHolder.state.value.isMicMutedQuick
                if (prevMuted != channel.isMuted) {
                    CaptureStateHolder.update { it.copy(isMicMutedQuick = channel.isMuted) }
                    if (captureState.value.status != CaptureStatus.IDLE) {
                        val app = getApplication<Application>()
                        app.startService(Intent(app, DualScreenCaptureService::class.java).apply {
                            action = DualScreenCaptureService.ACTION_TOGGLE_MIC_MUTE
                            putExtra(DualScreenCaptureService.EXTRA_SET_MUTED, channel.isMuted)
                        })
                    }
                }
            }
        }
    }

    // Settings
    fun updateSettings(transform: (StudioSettings) -> StudioSettings) {
        viewModelScope.launch { prefsRepo.update(transform) }
    }

    fun setWidgetVisibilityMode(mode: WidgetRecordingVisibility) {
        CaptureStateHolder.update { it.copy(widgetVisibilityMode = mode) }
        viewModelScope.launch {
            prefsRepo.update { it.copy(widgetVisibilityMode = mode.name) }
        }
    }

    fun optimizeForCurrentDevice() {
        viewModelScope.launch {
            val result = DeviceCapabilities.optimizeForCurrentDevice(getApplication())
            prefsRepo.update(result.applyTo)
            _uiState.update {
                it.copy(
                    lastOptimizationMessage = "${result.profileTitle}: ${result.appliedSummary}\n${result.reason}",
                    statusBanner = "Optimized for ${result.snapshot.displayName} (${result.profileTitle})"
                )
            }
        }
    }

    fun applyRedmiNote12Profile() {
        viewModelScope.launch {
            val snap = DeviceCapabilities.inspectDevice(getApplication())
            val result = DeviceCapabilities.redmiNote12SafeProfile(snap)
            prefsRepo.update(result.applyTo)
            _uiState.update {
                it.copy(
                    lastOptimizationMessage = "${result.profileTitle}: ${result.appliedSummary}\n${result.reason}",
                    statusBanner = "Applied Redmi Note 12 4G compatible profile"
                )
            }
        }
    }

    // Recording lifecycle
    fun startRecordingWithCountdown(
        resultCode: Int,
        resultData: Intent,
        isReplayMode: Boolean
    ) {
        val currentSettings = settings.value
        val seconds = if (isReplayMode) 0 else currentSettings.countdownSeconds
        countdownJob?.cancel()

        if (seconds <= 0) {
            dispatchStartService(resultCode, resultData, isReplayMode)
            return
        }

        countdownJob = viewModelScope.launch {
            for (sec in seconds downTo 1) {
                _uiState.update { it.copy(countdownRemaining = sec) }
                delay(1000L)
            }
            _uiState.update { it.copy(countdownRemaining = 0) }
            dispatchStartService(resultCode, resultData, isReplayMode)
        }
    }

    fun cancelCountdown() {
        countdownJob?.cancel()
        _uiState.update { it.copy(countdownRemaining = 0) }
    }

    private fun dispatchStartService(resultCode: Int, resultData: Intent, isReplayMode: Boolean) {
        val app = getApplication<Application>()
        val cfg = settings.value
        val activeScene = scenes.value.firstOrNull { it.id == _uiState.value.programSceneId }
            ?: scenes.value.firstOrNull()

        val micMutedQuick = captureState.value.isMicMutedQuick
        val micChannelMuted = audioChannels.value
            .firstOrNull { it.channelType == "MIC" }?.isMuted ?: false

        val intent = Intent(app, DualScreenCaptureService::class.java).apply {
            action = DualScreenCaptureService.ACTION_START
            putExtra(DualScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
            putExtra(DualScreenCaptureService.EXTRA_RESULT_DATA, resultData)
            putExtra(DualScreenCaptureService.EXTRA_SCENE_NAME, activeScene?.name ?: "Gameplay + Cam")
            putExtra(DualScreenCaptureService.EXTRA_SHORT_EDGE, cfg.resolutionPreset.shortEdge)
            putExtra(DualScreenCaptureService.EXTRA_FPS, cfg.fps)
            putExtra(DualScreenCaptureService.EXTRA_BITRATE_MBPS, cfg.videoBitrateMbps)
            putExtra(DualScreenCaptureService.EXTRA_AUDIO_BITRATE_KBPS, cfg.audioBitrateKbps)
            putExtra(DualScreenCaptureService.EXTRA_SAMPLE_RATE, cfg.sampleRateHz)
            putExtra(DualScreenCaptureService.EXTRA_ENCODER, cfg.encoder)
            putExtra(DualScreenCaptureService.EXTRA_CAPTURE_MIC, cfg.captureMic && !micChannelMuted && !micMutedQuick)
            putExtra(DualScreenCaptureService.EXTRA_PREFERRED_MIC_ID, preferredMicDeviceId.value ?: -1)
            putExtra(DualScreenCaptureService.EXTRA_IS_REPLAY_MODE, isReplayMode)
            putExtra(DualScreenCaptureService.EXTRA_REPLAY_SEC, cfg.replayBufferSec)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            app.startForegroundService(intent)
        } else {
            app.startService(intent)
        }
    }

    fun showFloatingWidget() {
        val app = getApplication<Application>()
        app.startService(Intent(app, FloatingWidgetService::class.java).apply {
            action = FloatingWidgetService.ACTION_SHOW
        })
    }

    fun hideFloatingWidget() {
        val app = getApplication<Application>()
        app.startService(Intent(app, FloatingWidgetService::class.java).apply {
            action = FloatingWidgetService.ACTION_HIDE
        })
    }

    fun stopRecording() {
        val app = getApplication<Application>()
        val intent = Intent(app, DualScreenCaptureService::class.java).apply {
            action = DualScreenCaptureService.ACTION_STOP
        }
        app.startService(intent)
    }

    fun togglePauseResume() {
        val app = getApplication<Application>()
        val intent = Intent(app, DualScreenCaptureService::class.java).apply {
            action = DualScreenCaptureService.ACTION_PAUSE_RESUME
        }
        app.startService(intent)
    }

    fun saveReplayClip() {
        val app = getApplication<Application>()
        val intent = Intent(app, DualScreenCaptureService::class.java).apply {
            action = DualScreenCaptureService.ACTION_SAVE_REPLAY
        }
        app.startService(intent)
    }

    fun toggleMicMuteLive() {
        val currentMuted = captureState.value.isMicMutedQuick
        val nextMuted = !currentMuted
        if (captureState.value.status != CaptureStatus.IDLE) {
            val app = getApplication<Application>()
            app.startService(Intent(app, DualScreenCaptureService::class.java).apply {
                action = DualScreenCaptureService.ACTION_TOGGLE_MIC_MUTE
                putExtra(DualScreenCaptureService.EXTRA_SET_MUTED, nextMuted)
            })
        } else {
            CaptureStateHolder.update { it.copy(isMicMutedQuick = nextMuted) }
            if (!nextMuted && !settings.value.captureMic) {
                viewModelScope.launch { prefsRepo.update { it.copy(captureMic = true) } }
            }
        }
        postBanner(if (nextMuted) "Microphone muted" else "Microphone unmuted")
    }

    fun saveSnapshotBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val result = DeviceCapabilities.saveBitmapSnapshot(getApplication(), bitmap)
            result.onSuccess { postBanner(it) }
                .onFailure { postBanner("Snapshot failed: ${it.message}") }
        }
    }

    fun testRtmpEndpoint() {
        val url = settings.value.streamServerUrl
        viewModelScope.launch {
            _uiState.update { it.copy(rtmpCheckInProgress = true, rtmpStatusMessage = null) }
            val result = DeviceCapabilities.testRtmpReachability(url)
            _uiState.update {
                it.copy(
                    rtmpCheckInProgress = false,
                    rtmpStatusMessage = result.fold(
                        onSuccess = { msg -> msg },
                        onFailure = { err -> err.message ?: "Connection failed" }
                    )
                )
            }
        }
    }

    // Recordings CRUD
    fun refreshRecordings() {
        viewModelScope.launch { repository.syncMediaStoreRecordings() }
    }

    fun renameRecording(recording: RecordingEntity, newTitle: String) {
        viewModelScope.launch { repository.renameRecording(recording, newTitle) }
    }

    fun deleteRecording(recording: RecordingEntity) {
        viewModelScope.launch {
            repository.deleteRecording(recording)
            postBanner("Deleted \"${recording.title}\"")
        }
    }

    fun postBanner(message: String) {
        _uiState.update { it.copy(statusBanner = message) }
    }

    fun consumeBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun consumeCaptureMessages() {
        CaptureStateHolder.clearMessages()
    }

    override fun onCleared() {
        audioMeter.release()
        super.onCleared()
    }
}
