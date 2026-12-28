package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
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
import com.example.input.ConnectedPeripheral
import com.example.input.HotkeyAction
import com.example.input.HotkeyBinding
import com.example.input.HotkeyCodec
import com.example.plugins.InstalledLutProfile
import com.example.plugins.InstalledObsPlugin
import com.example.plugins.ObsPluginBridge
import com.example.plugins.ObsPluginConfig
import com.example.plugins.ObsSceneCollectionCodec
import com.example.plugins.ObsWsRuntimeState
import com.example.plugins.ObsWsStatus
import com.example.plugins.ObsZipPluginManager
import com.example.plugins.VideoLutPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class DockTab(val label: String) {
    SCENES("Scenes"),
    SOURCES("Sources"),
    MIXER("Audio Mixer"),
    TRANSITIONS("Transitions"),
    PLUGINS("Plugins"),
    CONTROLS("Controls")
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
    private val inputPeripherals = container.inputPeripheralManager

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

    val hotkeyBindings: StateFlow<Map<HotkeyAction, HotkeyBinding?>> = prefsRepo.settingsFlow
        .map { HotkeyCodec.deserialize(it.hotkeyBindingsRaw) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HotkeyCodec.defaultBindings())

    val connectedPeripherals: StateFlow<List<ConnectedPeripheral>> = inputPeripherals.peripherals

    val captureState: StateFlow<CaptureRuntimeState> = CaptureStateHolder.state

    val detectedMics: StateFlow<List<DetectedMicDevice>> = audioMeter.detectedMics
    val preferredMicDeviceId: StateFlow<Int?> = audioMeter.preferredDeviceId
    val installedPlugins: StateFlow<List<InstalledObsPlugin>> = ObsZipPluginManager.plugins
    val obsWsState: StateFlow<ObsWsRuntimeState> = ObsPluginBridge.wsState

    private var countdownJob: Job? = null
    private var syncedInitialMicFromDb = false

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            val initialSettings = prefsRepo.settingsFlow.first()
            val seededNow = repository.ensureDefaultMobileSceneIfNeeded(initialSettings.defaultSceneSeeded)
            if (seededNow) {
                prefsRepo.update { it.copy(defaultSceneSeeded = true) }
            }
            ObsZipPluginManager.ensureLoaded(getApplication())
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
            inputPeripherals.deviceNotice.collect { notice ->
                if (notice != null) {
                    postBanner(notice)
                    inputPeripherals.consumeNotice()
                }
            }
        }
        viewModelScope.launch {
            prefsRepo.settingsFlow
                .map { Triple(it.widgetVisibilityMode, it.transitionType to it.transitionDurationMs, it.pluginConfig) }
                .distinctUntilChanged()
                .collect { (modeStr, transPair, pluginCfg) ->
                    val mode = runCatching { WidgetRecordingVisibility.valueOf(modeStr) }
                        .getOrDefault(WidgetRecordingVisibility.AUTO_HIDE)
                    CaptureStateHolder.update {
                        it.copy(
                            widgetVisibilityMode = mode,
                            programTransitionType = transPair.first,
                            programTransitionDurationMs = transPair.second,
                            voiceHighPassEnabled = pluginCfg.voiceHighPassEnabled,
                            voiceClarityEqEnabled = pluginCfg.voiceClarityEqEnabled,
                            storytellingAutoDuckEnabled = pluginCfg.storytellingAutoDuckEnabled,
                            videoLutPreset = pluginCfg.videoLutPreset,
                            vignetteStrength = pluginCfg.vignetteStrength
                        )
                    }
                }
        }
        viewModelScope.launch {
            combine(
                _uiState.map { it.programSceneId }.distinctUntilChanged(),
                repository.allSources,
                repository.scenes
            ) { programId, sources, sceneList ->
                val scene = sceneList.firstOrNull { it.id == programId }
                val layers = if (programId != 0L) {
                    sources.filter { it.sceneId == programId }.sortedBy { it.zOrder }
                } else {
                    emptyList()
                }
                scene?.name to layers
            }.collect { (sceneName, layers) ->
                CaptureStateHolder.update {
                    it.copy(
                        activeSceneName = sceneName ?: "Mobile Screen",
                        programSources = layers
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.audioChannels.collect { channels ->
                val micChannel = channels.firstOrNull { it.channelType == "MIC" }
                val sysChannel = channels.firstOrNull { it.channelType == "SYSTEM" }
                val masterChannel = channels.firstOrNull { it.channelType == "MASTER" }
                CaptureStateHolder.update { state ->
                    val nextMuted = if (!syncedInitialMicFromDb && micChannel != null) {
                        syncedInitialMicFromDb = true
                        micChannel.isMuted
                    } else {
                        state.isMicMutedQuick
                    }
                    state.copy(
                        micGain = micChannel?.volume ?: state.micGain,
                        micNoiseGate = micChannel?.noiseGateEnabled ?: state.micNoiseGate,
                        micCompressor = micChannel?.compressorEnabled ?: state.micCompressor,
                        micLimiter = micChannel?.limiterEnabled ?: state.micLimiter,
                        micMonoDownmix = micChannel?.monoDownmix ?: state.micMonoDownmix,
                        micSyncOffsetMs = micChannel?.syncOffsetMs ?: state.micSyncOffsetMs,
                        isMicMutedQuick = nextMuted,
                        sysGain = sysChannel?.volume ?: state.sysGain,
                        isSysMuted = sysChannel?.isMuted ?: state.isSysMuted,
                        sysNoiseGate = sysChannel?.noiseGateEnabled ?: state.sysNoiseGate,
                        sysCompressor = sysChannel?.compressorEnabled ?: state.sysCompressor,
                        sysLimiter = sysChannel?.limiterEnabled ?: state.sysLimiter,
                        sysMonoDownmix = sysChannel?.monoDownmix ?: state.sysMonoDownmix,
                        sysSyncOffsetMs = sysChannel?.syncOffsetMs ?: state.sysSyncOffsetMs,
                        isMasterMuted = masterChannel?.isMuted ?: state.isMasterMuted,
                        masterGain = masterChannel?.volume ?: state.masterGain,
                        masterCompressor = masterChannel?.compressorEnabled ?: state.masterCompressor,
                        masterLimiter = masterChannel?.limiterEnabled ?: state.masterLimiter,
                        masterMonoDownmix = masterChannel?.monoDownmix ?: state.masterMonoDownmix
                    )
                }
            }
        }
        viewModelScope.launch {
            CaptureStateHolder.state
                .map { it.status }
                .distinctUntilChanged()
                .collect { status ->
                    if (status == CaptureStatus.IDLE &&
                        _uiState.value.isAudioMonitorEnabled &&
                        _uiState.value.micPermissionGranted
                    ) {
                        audioMeter.startMonitoring()
                    }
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
        val label = if (list.size == 1) list.first().name else "${list.size} microphone inputs"
        postBanner("Active input: $label")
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
        val singleView = !settings.value.studioModeEnabled
        val prevProgram = _uiState.value.programSceneId
        if (singleView && prevProgram != sceneId) {
            val token = System.currentTimeMillis()
            val sceneName = scenes.value.firstOrNull { it.id == sceneId }?.name ?: "Scene"
            val layers = allSources.value.filter { it.sceneId == sceneId }.sortedBy { it.zOrder }
            CaptureStateHolder.update {
                it.copy(
                    activeSceneName = sceneName,
                    programSources = layers,
                    programTransitionType = settings.value.transitionType,
                    programTransitionDurationMs = settings.value.transitionDurationMs,
                    programTransitionToken = token
                )
            }
        }
        _uiState.update {
            it.copy(
                previewSceneId = sceneId,
                selectedSourceId = null,
                programSceneId = if (singleView) sceneId else it.programSceneId
            )
        }
    }

    fun cycleScene(delta: Int) {
        val list = scenes.value
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == _uiState.value.previewSceneId }.coerceAtLeast(0)
        val nextIdx = (currentIdx + delta).mod(list.size)
        val target = list[nextIdx]
        selectPreviewScene(target.id)
        postBanner("Scene: ${target.name}")
    }

    fun switchSceneByIndex(index: Int) {
        val target = scenes.value.getOrNull(index) ?: return
        selectPreviewScene(target.id)
        postBanner("Scene: ${target.name}")
    }

    fun setHotkeyBinding(action: HotkeyAction, binding: HotkeyBinding?) {
        viewModelScope.launch {
            val updated = hotkeyBindings.value.toMutableMap()
            var replacedAction: HotkeyAction? = null
            if (binding != null) {
                updated.forEach { (existingAction, existingBinding) ->
                    if (existingAction != action && existingBinding == binding) {
                        updated[existingAction] = null
                        replacedAction = existingAction
                    }
                }
            }
            updated[action] = binding
            val serialized = HotkeyCodec.serialize(updated)
            prefsRepo.update { it.copy(hotkeyBindingsRaw = serialized) }
            val msg = when {
                binding == null -> "Cleared hotkey for ${action.title}"
                replacedAction != null -> "Bound ${binding.formatLabel()} to ${action.title} (cleared from ${replacedAction!!.title})"
                else -> "Bound ${binding.formatLabel()} to ${action.title}"
            }
            postBanner(msg)
        }
    }

    fun resetHotkeysToDefaults() {
        viewModelScope.launch {
            prefsRepo.update { it.copy(hotkeyBindingsRaw = "") }
            postBanner("Reset hotkeys to OBS defaults")
        }
    }

    fun triggerTransition(overrideType: TransitionType? = null) {
        val previewId = _uiState.value.previewSceneId
        if (previewId == 0L) return
        val activeType = overrideType ?: settings.value.transitionType
        val duration = settings.value.transitionDurationMs.toLong().coerceIn(80L, 1500L)
        viewModelScope.launch {
            if (overrideType != null) {
                prefsRepo.update { it.copy(transitionType = overrideType) }
            }
            val token = System.currentTimeMillis()
            val sceneName = scenes.value.firstOrNull { it.id == previewId }?.name ?: "Scene"
            val nextLayers = allSources.value.filter { it.sceneId == previewId }.sortedBy { it.zOrder }

            CaptureStateHolder.update {
                it.copy(
                    activeSceneName = sceneName,
                    programSources = nextLayers,
                    programTransitionType = activeType,
                    programTransitionDurationMs = duration.toInt(),
                    programTransitionToken = token
                )
            }

            _uiState.update {
                it.copy(
                    isTransitioning = true,
                    programSceneId = previewId,
                    lastTransitionToken = token
                )
            }
            delay(duration)
            _uiState.update { it.copy(isTransitioning = false) }
        }
    }

    fun toggleStudioMode() {
        viewModelScope.launch {
            val nextEnabled = !settings.value.studioModeEnabled
            prefsRepo.update { it.copy(studioModeEnabled = nextEnabled) }
            if (!nextEnabled) {
                val previewId = _uiState.value.previewSceneId
                val sceneName = scenes.value.firstOrNull { it.id == previewId }?.name ?: "Scene"
                val layers = allSources.value.filter { it.sceneId == previewId }.sortedBy { it.zOrder }
                CaptureStateHolder.update {
                    it.copy(
                        activeSceneName = sceneName,
                        programSources = layers,
                        programTransitionToken = System.currentTimeMillis()
                    )
                }
                _uiState.update { it.copy(programSceneId = previewId) }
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

    fun createTemplateScene(templateKey: String) {
        viewModelScope.launch {
            val isPip = templateKey == "GAMING_PIP"
            val name = if (isPip) "Screen + Cam" else "Display Main"
            val sub = if (isPip) "Display + Facecam PIP" else "Full Screen Capture"
            val accent = if (isPip) "#10B981" else "#22D3EE"
            val newId = repository.createScene(name, sub, accent, scenes.value.size)
            repository.addSource(
                SourceEntity(
                    sceneId = newId,
                    name = "Display Capture",
                    type = SourceType.DISPLAY.name,
                    zOrder = 0,
                    xFraction = 0f,
                    yFraction = 0f,
                    widthFraction = 1f,
                    heightFraction = 1f
                )
            )
            if (isPip) {
                repository.addSource(
                    SourceEntity(
                        sceneId = newId,
                        name = "Facecam PIP",
                        type = SourceType.CAMERA.name,
                        zOrder = 1,
                        xFraction = 0.68f,
                        yFraction = 0.08f,
                        widthFraction = 0.27f,
                        heightFraction = 0.36f,
                        cornerRadiusDp = 10f,
                        borderHex = "#22D3EE",
                        borderWidthDp = 1.5f
                    )
                )
            }
            _uiState.update {
                it.copy(
                    previewSceneId = newId,
                    programSceneId = if (!settings.value.studioModeEnabled || scenes.value.isEmpty()) newId else it.programSceneId,
                    selectedSourceId = null,
                    statusBanner = "Created \"$name\" scene"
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

    fun moveSceneOrder(scene: SceneEntity, moveUp: Boolean) {
        viewModelScope.launch {
            val ordered = scenes.value.sortedBy { it.sortOrder }.toMutableList()
            val idx = ordered.indexOfFirst { it.id == scene.id }
            if (idx == -1) return@launch
            val swapIdx = if (moveUp) idx - 1 else idx + 1
            if (swapIdx !in ordered.indices) return@launch
            val tmp = ordered[idx]
            ordered[idx] = ordered[swapIdx]
            ordered[swapIdx] = tmp
            ordered.forEachIndexed { index, item ->
                repository.updateScene(item.copy(sortOrder = index))
            }
        }
    }

    fun duplicateSource(source: SourceEntity) {
        viewModelScope.launch {
            val currentSources = allSources.value.filter { it.sceneId == source.sceneId }
            val nextZ = (currentSources.maxOfOrNull { it.zOrder } ?: -1) + 1
            val newId = repository.addSource(
                source.copy(
                    id = 0,
                    name = "${source.name} Copy",
                    zOrder = nextZ,
                    xFraction = (source.xFraction + 0.04f).coerceIn(0f, 0.85f),
                    yFraction = (source.yFraction + 0.04f).coerceIn(0f, 0.85f)
                )
            )
            _uiState.update { it.copy(selectedSourceId = newId) }
            postBanner("Duplicated ${source.name}")
        }
    }

    fun fitSourceToScreen(source: SourceEntity) {
        if (source.isLocked) return
        updateSource(source.copy(xFraction = 0f, yFraction = 0f, widthFraction = 1f, heightFraction = 1f, scale = 1f))
        postBanner("Fit ${source.name} to screen")
    }

    fun centerSource(source: SourceEntity) {
        if (source.isLocked) return
        val effW = (source.widthFraction * source.scale).coerceIn(0.08f, 1f)
        val effH = (source.heightFraction * source.scale).coerceIn(0.05f, 1f)
        updateSource(
            source.copy(
                xFraction = ((1f - effW) * 0.5f).coerceIn(0f, 1f - effW),
                yFraction = ((1f - effH) * 0.5f).coerceIn(0f, 1f - effH)
            )
        )
    }

    fun resetSourceTransform(source: SourceEntity) {
        if (source.isLocked) return
        val type = runCatching { SourceType.valueOf(source.type) }.getOrDefault(SourceType.COLOR)
        val reset = when (type) {
            SourceType.DISPLAY, SourceType.COLOR -> source.copy(
                xFraction = 0f, yFraction = 0f, widthFraction = 1f, heightFraction = 1f,
                scale = 1f, opacity = 1f, brightness = 0f, contrast = 1f
            )
            SourceType.CAMERA -> source.copy(
                xFraction = 0.68f, yFraction = 0.08f, widthFraction = 0.27f, heightFraction = 0.36f,
                scale = 1f, opacity = 1f, brightness = 0f, contrast = 1f
            )
            SourceType.IMAGE -> source.copy(
                xFraction = 0.06f, yFraction = 0.08f, widthFraction = 0.28f, heightFraction = 0.28f,
                scale = 1f, opacity = 1f, brightness = 0f, contrast = 1f
            )
            SourceType.TEXT -> source.copy(
                xFraction = 0.08f, yFraction = 0.74f, widthFraction = 0.60f, heightFraction = 0.16f,
                scale = 1f, opacity = 1f, brightness = 0f, contrast = 1f
            )
            SourceType.CLOCK -> source.copy(
                xFraction = 0.70f, yFraction = 0.06f, widthFraction = 0.25f, heightFraction = 0.12f,
                scale = 1f, opacity = 1f, brightness = 0f, contrast = 1f
            )
            SourceType.AUDIO_BAR -> source.copy(
                xFraction = 0.62f, yFraction = 0.85f, widthFraction = 0.34f, heightFraction = 0.08f,
                scale = 1f, opacity = 1f, brightness = 0f, contrast = 1f
            )
        }
        updateSource(reset)
        postBanner("Reset transform for ${source.name}")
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
        when (channel.channelType) {
            "MIC" -> {
                val prevMuted = CaptureStateHolder.state.value.isMicMutedQuick
                CaptureStateHolder.update {
                    it.copy(
                        micGain = channel.volume,
                        micNoiseGate = channel.noiseGateEnabled,
                        micCompressor = channel.compressorEnabled,
                        micLimiter = channel.limiterEnabled,
                        micMonoDownmix = channel.monoDownmix,
                        micSyncOffsetMs = channel.syncOffsetMs,
                        isMicMutedQuick = channel.isMuted
                    )
                }
                if (prevMuted != channel.isMuted && captureState.value.status != CaptureStatus.IDLE) {
                    val app = getApplication<Application>()
                    app.startService(Intent(app, DualScreenCaptureService::class.java).apply {
                        action = DualScreenCaptureService.ACTION_TOGGLE_MIC_MUTE
                        putExtra(DualScreenCaptureService.EXTRA_SET_MUTED, channel.isMuted)
                    })
                }
            }
            "SYSTEM" -> {
                CaptureStateHolder.update {
                    it.copy(
                        sysGain = channel.volume,
                        isSysMuted = channel.isMuted,
                        sysNoiseGate = channel.noiseGateEnabled,
                        sysCompressor = channel.compressorEnabled,
                        sysLimiter = channel.limiterEnabled,
                        sysMonoDownmix = channel.monoDownmix,
                        sysSyncOffsetMs = channel.syncOffsetMs
                    )
                }
            }
            "MASTER" -> {
                CaptureStateHolder.update {
                    it.copy(
                        isMasterMuted = channel.isMuted,
                        masterGain = channel.volume,
                        masterCompressor = channel.compressorEnabled,
                        masterLimiter = channel.limiterEnabled,
                        masterMonoDownmix = channel.monoDownmix
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.updateAudioChannel(channel)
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
        val micChannel = audioChannels.value.firstOrNull { it.channelType == "MIC" }
        val sysChannel = audioChannels.value.firstOrNull { it.channelType == "SYSTEM" }
        val effectiveMuted = micMutedQuick || (micChannel?.isMuted == true)
        val programLayers = if (activeScene != null) {
            allSources.value.filter { it.sceneId == activeScene.id }.sortedBy { it.zOrder }
        } else {
            emptyList()
        }
        CaptureStateHolder.update {
            it.copy(
                activeSceneName = activeScene?.name ?: "Mobile Screen",
                programSources = programLayers,
                programTransitionType = cfg.transitionType,
                programTransitionDurationMs = cfg.transitionDurationMs,
                isMicMutedQuick = effectiveMuted,
                micGain = micChannel?.volume ?: it.micGain,
                micNoiseGate = micChannel?.noiseGateEnabled ?: it.micNoiseGate,
                micCompressor = micChannel?.compressorEnabled ?: it.micCompressor,
                micLimiter = micChannel?.limiterEnabled ?: it.micLimiter,
                micMonoDownmix = micChannel?.monoDownmix ?: it.micMonoDownmix,
                micSyncOffsetMs = micChannel?.syncOffsetMs ?: it.micSyncOffsetMs,
                sysGain = sysChannel?.volume ?: it.sysGain,
                isSysMuted = sysChannel?.isMuted ?: it.isSysMuted
            )
        }

        val intent = Intent(app, DualScreenCaptureService::class.java).apply {
            action = DualScreenCaptureService.ACTION_START
            putExtra(DualScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
            putExtra(DualScreenCaptureService.EXTRA_RESULT_DATA, resultData)
            putExtra(DualScreenCaptureService.EXTRA_SCENE_NAME, activeScene?.name ?: "Program")
            putExtra(DualScreenCaptureService.EXTRA_SHORT_EDGE, cfg.resolutionPreset.shortEdge)
            putExtra(DualScreenCaptureService.EXTRA_FPS, cfg.fps)
            putExtra(DualScreenCaptureService.EXTRA_BITRATE_MBPS, cfg.videoBitrateMbps)
            putExtra(DualScreenCaptureService.EXTRA_AUDIO_BITRATE_KBPS, cfg.audioBitrateKbps)
            putExtra(DualScreenCaptureService.EXTRA_SAMPLE_RATE, cfg.sampleRateHz)
            putExtra(DualScreenCaptureService.EXTRA_ENCODER, cfg.encoder)
            putExtra(DualScreenCaptureService.EXTRA_CAPTURE_MIC, cfg.captureMic)
            putExtra(DualScreenCaptureService.EXTRA_CAPTURE_INTERNAL, cfg.captureInternalAudio)
            putExtra(DualScreenCaptureService.EXTRA_AUDIO_CHANNELS, cfg.audioChannels)
            putExtra(DualScreenCaptureService.EXTRA_PREFERRED_MIC_ID, preferredMicDeviceId.value ?: -1)
            putExtra(DualScreenCaptureService.EXTRA_IS_REPLAY_MODE, isReplayMode)
            putExtra(DualScreenCaptureService.EXTRA_REPLAY_SEC, cfg.replayBufferSec)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            app.startForegroundService(intent)
        } else {
            app.startService(intent)
        }
        if (settings.value.pluginConfig.syncRecordWithObs &&
            obsWsState.value.status == ObsWsStatus.CONNECTED
        ) {
            ObsPluginBridge.sendStartRecord()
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
        if (settings.value.pluginConfig.syncRecordWithObs &&
            obsWsState.value.status == ObsWsStatus.CONNECTED
        ) {
            ObsPluginBridge.sendStopRecord()
        }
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
        if (settings.value.pluginConfig.syncMuteWithObs &&
            obsWsState.value.status == ObsWsStatus.CONNECTED
        ) {
            ObsPluginBridge.sendSetMicMuted(nextMuted)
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

    // OBS Studio Plugins, Zip Installer & WebSocket Remote Bridge
    fun updatePluginConfig(transform: (ObsPluginConfig) -> ObsPluginConfig) {
        viewModelScope.launch {
            prefsRepo.update { s -> s.copy(pluginConfig = transform(s.pluginConfig)) }
        }
    }

    fun installPluginZip(uri: Uri) {
        viewModelScope.launch {
            val result = ObsZipPluginManager.installFromZipUri(
                context = getApplication(),
                uri = uri,
                repository = repository,
                currentConfig = settings.value.pluginConfig,
                onApplyConfig = { nextCfg ->
                    prefsRepo.update { s -> s.copy(pluginConfig = nextCfg) }
                }
            )
            result.onSuccess { plugin ->
                postBanner("Installed \"${plugin.name}\" (${plugin.summaryText})")
            }.onFailure { err ->
                postBanner(err.message ?: "Could not install plugin zip")
            }
        }
    }

    fun toggleInstalledPlugin(pluginId: String, enabled: Boolean) {
        viewModelScope.launch {
            ObsZipPluginManager.toggleEnabled(getApplication(), pluginId, enabled)
            val plugin = installedPlugins.value.firstOrNull { it.id == pluginId } ?: return@launch
            val firstLut = plugin.lutProfiles.firstOrNull()
            if (firstLut != null) {
                val preset = VideoLutPreset.fromId(firstLut.presetId)
                if (enabled) {
                    updatePluginConfig { it.copy(videoLutPreset = preset) }
                    postBanner("Enabled ${plugin.name} (${preset.displayName})")
                } else if (settings.value.pluginConfig.videoLutPreset == preset) {
                    updatePluginConfig { it.copy(videoLutPreset = VideoLutPreset.NATURAL) }
                    postBanner("Disabled ${plugin.name}")
                }
            } else {
                postBanner("${plugin.name} ${if (enabled) "enabled" else "disabled"}")
            }
        }
    }

    fun uninstallPlugin(pluginId: String) {
        viewModelScope.launch {
            ObsZipPluginManager.uninstall(getApplication(), pluginId)
            postBanner("Plugin removed")
        }
    }

    fun addOverlayFromPlugin(imageUri: String, label: String) {
        val targetSceneId = _uiState.value.previewSceneId.takeIf { it != 0L }
            ?: scenes.value.firstOrNull()?.id
        if (targetSceneId != null) {
            addSource(
                sceneId = targetSceneId,
                name = label.take(24).ifBlank { "Plugin Overlay" },
                type = SourceType.IMAGE,
                imageUri = imageUri
            )
            postBanner("Added overlay \"$label\" to scene")
        } else {
            createTemplateScene("DISPLAY")
            postBanner("Created Mobile Screen scene — tap overlay again to place")
        }
    }

    fun applyLutProfile(lut: InstalledLutProfile) {
        val preset = VideoLutPreset.fromId(lut.presetId)
        updatePluginConfig { it.copy(videoLutPreset = preset) }
        postBanner("Applied LUT \"${lut.name}\" (${preset.displayName})")
    }

    fun connectObsWebSocket() {
        val cfg = settings.value.pluginConfig
        ObsPluginBridge.connect(cfg.obsWsHost, cfg.obsWsPort, cfg.obsWsPassword)
    }

    fun disconnectObsWebSocket() {
        ObsPluginBridge.disconnect()
    }

    fun syncObsRemoteState() = ObsPluginBridge.requestRefreshState()
    fun triggerObsRemoteRecordToggle() = ObsPluginBridge.sendToggleRecord()
    fun triggerObsRemoteReplaySave() = ObsPluginBridge.sendSaveReplayBuffer()
    fun selectObsRemoteScene(sceneName: String) = ObsPluginBridge.sendSetProgramScene(sceneName)

    fun exportObsCollectionToUri(uri: Uri) {
        viewModelScope.launch {
            val json = ObsSceneCollectionCodec.exportToObsJson(
                collectionName = "DualScreen_${settings.value.activeProfileName}",
                scenes = scenes.value,
                allSources = allSources.value,
                pluginConfig = settings.value.pluginConfig
            )
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot write destination file")
                }
            }
            res.onSuccess { postBanner("Exported OBS Studio Scene Collection (.json)") }
                .onFailure { postBanner("Export failed: ${it.message}") }
        }
    }

    fun importObsCollectionFromUri(uri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader().readText()
                    } ?: error("Cannot read selected file")
                    val imported = ObsSceneCollectionCodec.importFromObsJson(raw)
                    if (imported.scenes.isEmpty()) error("No OBS scenes found in JSON")
                    val firstId = repository.importObsCollection(imported)
                    imported.pluginConfig?.let { pc ->
                        prefsRepo.update { s -> s.copy(pluginConfig = pc) }
                    }
                    imported to firstId
                }
            }
            res.onSuccess { (imported, firstId) ->
                if (firstId != null) selectPreviewScene(firstId)
                postBanner("Imported ${imported.scenes.size} scenes from \"${imported.collectionName}\"")
            }.onFailure { err ->
                postBanner("OBS JSON import failed: ${err.message}")
            }
        }
    }

    fun prepareForAppExit(stopCapture: Boolean, closeFloatingWidget: Boolean) {
        cancelCountdown()
        audioMeter.stopMonitoring()
        _uiState.update { it.copy(isAudioMonitorEnabled = false) }
        if (closeFloatingWidget && captureState.value.isFloatingWidgetVisible) {
            hideFloatingWidget()
        }
        if (stopCapture && captureState.value.status != CaptureStatus.IDLE) {
            stopRecording()
        }
        if (stopCapture) {
            ObsPluginBridge.disconnect(silent = true)
        }
    }

    override fun onCleared() {
        ObsPluginBridge.disconnect(silent = true)
        audioMeter.release()
        inputPeripherals.release()
        super.onCleared()
    }
}
