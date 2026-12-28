package com.example.plugins

import android.util.Base64
import com.example.data.SceneEntity
import com.example.data.SourceEntity
import com.example.data.SourceType
import com.example.data.TransitionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Real OBS Studio Plugin Bridge:
 * 1) Full obs-websocket v5 protocol client (Hello -> SHA-256 auth Identify -> Identified -> Requests)
 *    using OkHttp WebSocket so DualScreen can sync scenes, recording, replay buffer, and mic mute
 *    directly with desktop OBS Studio over LAN/Wi-Fi.
 * 2) OBS Studio Scene Collection (.json) exporter & importer compatible with desktop OBS sources.
 */
object ObsPluginBridge {
    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val _wsState = MutableStateFlow(ObsWsRuntimeState())
    val wsState: StateFlow<ObsWsRuntimeState> = _wsState.asStateFlow()

    private var activeSocket: WebSocket? = null
    private var pendingPassword: String = ""

    fun connect(host: String, port: Int, password: String) {
        disconnect(silent = true)
        val trimmedHost = host.trim().ifEmpty { "127.0.0.1" }
        val safePort = port.coerceIn(1, 65535)
        pendingPassword = password

        val url = if (trimmedHost.startsWith("ws://") || trimmedHost.startsWith("wss://")) {
            trimmedHost
        } else {
            "ws://$trimmedHost:$safePort"
        }

        _wsState.update {
            it.copy(
                status = ObsWsStatus.CONNECTING,
                lastMessage = "Connecting to $url…"
            )
        }

        val request = runCatching { Request.Builder().url(url).build() }.getOrElse { err ->
            _wsState.update {
                it.copy(
                    status = ObsWsStatus.ERROR,
                    lastMessage = "Invalid WebSocket URL: ${err.message}"
                )
            }
            return
        }

        activeSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                handleIncomingMessage(webSocket, text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (activeSocket === webSocket) {
                    activeSocket = null
                    _wsState.update {
                        it.copy(
                            status = ObsWsStatus.DISCONNECTED,
                            lastMessage = reason.ifBlank { "OBS WebSocket disconnected ($code)" }
                        )
                    }
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (activeSocket === webSocket) {
                    activeSocket = null
                    _wsState.update {
                        it.copy(
                            status = ObsWsStatus.ERROR,
                            lastMessage = "Failed to reach OBS Studio: ${t.message ?: "Check IP & port 4455"}"
                        )
                    }
                }
            }
        })
    }

    fun disconnect(silent: Boolean = false) {
        activeSocket?.close(1000, "User disconnected")
        activeSocket = null
        if (!silent) {
            _wsState.update {
                it.copy(
                    status = ObsWsStatus.DISCONNECTED,
                    lastMessage = "Disconnected from OBS Studio"
                )
            }
        }
    }

    fun requestRefreshState() {
        sendRequest("GetSceneList")
        sendRequest("GetRecordStatus")
    }

    fun sendToggleRecord() = sendRequest("ToggleRecord")
    fun sendStartRecord() = sendRequest("StartRecord")
    fun sendStopRecord() = sendRequest("StopRecord")
    fun sendSaveReplayBuffer() = sendRequest("SaveReplayBuffer")

    fun sendSetProgramScene(sceneName: String) {
        sendRequest(
            "SetCurrentProgramScene",
            JSONObject().put("sceneName", sceneName)
        )
    }

    fun sendSetMicMuted(muted: Boolean) {
        // Common OBS default mic input names; OBS ignores unknown input names gracefully
        listOf("Mic/Aux", "Microphone", "Audio Input Capture").forEach { inputName ->
            sendRequest(
                "SetInputMute",
                JSONObject()
                    .put("inputName", inputName)
                    .put("inputMuted", muted)
            )
        }
        _wsState.update { it.copy(isRemoteMicMuted = muted) }
    }

    fun sendToggleMicMute() {
        sendRequest(
            "ToggleInputMute",
            JSONObject().put("inputName", "Mic/Aux")
        )
    }

    fun sendRequest(requestType: String, requestData: JSONObject? = null) {
        val ws = activeSocket ?: return
        if (_wsState.value.status != ObsWsStatus.CONNECTED) return
        val dObj = JSONObject()
            .put("requestType", requestType)
            .put("requestId", UUID.randomUUID().toString())
        if (requestData != null) {
            dObj.put("requestData", requestData)
        }
        val payload = JSONObject()
            .put("op", 6)
            .put("d", dObj)
        ws.send(payload.toString())
    }

    private fun handleIncomingMessage(ws: WebSocket, raw: String) {
        runCatching {
            val root = JSONObject(raw)
            val op = root.optInt("op", -1)
            val d = root.optJSONObject("d") ?: JSONObject()

            when (op) {
                0 -> { // Hello
                    val ver = d.optString("obsWebSocketVersion", "5.x")
                    val authObj = d.optJSONObject("authentication")
                    val identifyD = JSONObject().put("rpcVersion", 1)
                    if (authObj != null && pendingPassword.isNotEmpty()) {
                        val challenge = authObj.optString("challenge", "")
                        val salt = authObj.optString("salt", "")
                        identifyD.put("authentication", computeObsAuth(pendingPassword, salt, challenge))
                    }
                    _wsState.update { it.copy(obsWebSocketVersion = ver) }
                    ws.send(JSONObject().put("op", 1).put("d", identifyD).toString())
                }
                2 -> { // Identified
                    _wsState.update {
                        it.copy(
                            status = ObsWsStatus.CONNECTED,
                            lastMessage = "Connected to OBS Studio (v${it.obsWebSocketVersion.ifBlank { "5" }})"
                        )
                    }
                    requestRefreshState()
                }
                5 -> { // Event
                    val eventType = d.optString("eventType", "")
                    val evData = d.optJSONObject("eventData") ?: JSONObject()
                    when (eventType) {
                        "CurrentProgramSceneChanged" -> {
                            val name = evData.optString("sceneName", "")
                            if (name.isNotBlank()) {
                                _wsState.update {
                                    it.copy(currentProgramScene = name, lastMessage = "OBS Scene -> $name")
                                }
                            }
                        }
                        "RecordStateChanged" -> {
                            val active = evData.optBoolean("outputActive", false)
                            _wsState.update {
                                it.copy(
                                    isRemoteRecording = active,
                                    lastMessage = if (active) "OBS Recording Started" else "OBS Recording Stopped"
                                )
                            }
                        }
                        "InputMuteStateChanged" -> {
                            val muted = evData.optBoolean("inputMuted", false)
                            val inputName = evData.optString("inputName", "Mic")
                            _wsState.update {
                                it.copy(
                                    isRemoteMicMuted = muted,
                                    lastMessage = "OBS $inputName ${if (muted) "Muted" else "Unmuted"}"
                                )
                            }
                        }
                    }
                }
                7 -> { // RequestResponse
                    val reqType = d.optString("requestType", "")
                    val statusObj = d.optJSONObject("requestStatus")
                    val ok = statusObj?.optBoolean("result", false) == true
                    val respData = d.optJSONObject("responseData") ?: JSONObject()
                    if (ok) {
                        when (reqType) {
                            "GetSceneList" -> {
                                val current = respData.optString("currentProgramSceneName", "")
                                val arr = respData.optJSONArray("scenes") ?: JSONArray()
                                val names = buildList {
                                    for (i in 0 until arr.length()) {
                                        val sName = arr.optJSONObject(i)?.optString("sceneName", "").orEmpty()
                                        if (sName.isNotBlank()) add(sName)
                                    }
                                }.reversed()
                                _wsState.update {
                                    it.copy(
                                        currentProgramScene = current,
                                        remoteScenes = names,
                                        lastMessage = "Synced ${names.size} OBS scenes"
                                    )
                                }
                            }
                            "GetRecordStatus" -> {
                                val active = respData.optBoolean("outputActive", false)
                                _wsState.update { it.copy(isRemoteRecording = active) }
                            }
                            "ToggleRecord", "StartRecord", "StopRecord" -> {
                                sendRequest("GetRecordStatus")
                            }
                            "SaveReplayBuffer" -> {
                                _wsState.update { it.copy(lastMessage = "Saved OBS Replay Buffer") }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun computeObsAuth(password: String, salt: String, challenge: String): String {
        val sha = MessageDigest.getInstance("SHA-256")
        val secretHash = sha.digest((password + salt).toByteArray(Charsets.UTF_8))
        val secretB64 = Base64.encodeToString(secretHash, Base64.NO_WRAP)
        val authHash = sha.digest((secretB64 + challenge).toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(authHash, Base64.NO_WRAP)
    }
}

data class ImportedObsScene(
    val scene: SceneEntity,
    val sources: List<SourceEntity>
)

data class ImportedObsCollection(
    val collectionName: String,
    val scenes: List<ImportedObsScene>,
    val pluginConfig: ObsPluginConfig?
)

/**
 * Exports and imports OBS Studio-compatible Scene Collection JSON files.
 */
object ObsSceneCollectionCodec {

    fun exportToObsJson(
        collectionName: String,
        scenes: List<SceneEntity>,
        allSources: List<SourceEntity>,
        pluginConfig: ObsPluginConfig
    ): String {
        val sceneOrder = JSONArray()
        val sourcesArray = JSONArray()

        scenes.sortedBy { it.sortOrder }.forEachIndexed { idx, scene ->
            sceneOrder.put(JSONObject().put("name", scene.name))
            val sceneItems = JSONArray()
            val sceneSources = allSources.filter { it.sceneId == scene.id }.sortedBy { it.zOrder }

            sceneSources.forEachIndexed { itemIdx, src ->
                val obsKind = toObsSourceKind(src.type)
                val sourceUuid = "ds-src-${src.id}-$itemIdx"
                sourcesArray.put(
                    JSONObject()
                        .put("name", src.name)
                        .put("id", obsKind)
                        .put("uuid", sourceUuid)
                        .put(
                            "settings",
                            JSONObject()
                                .put("text", src.textContent)
                                .put("file", src.imageUri)
                                .put("color", src.tintHex)
                        )
                )
                sceneItems.put(
                    JSONObject()
                        .put("name", src.name)
                        .put("id", itemIdx + 1)
                        .put("visible", src.isVisible)
                        .put("locked", src.isLocked)
                        .put("pos", JSONObject().put("x", src.xFraction * 1920f).put("y", src.yFraction * 1080f))
                        .put("scale", JSONObject().put("x", src.scale).put("y", src.scale))
                        .put(
                            "dualscreen_meta",
                            JSONObject()
                                .put("type", src.type)
                                .put("xFraction", src.xFraction.toDouble())
                                .put("yFraction", src.yFraction.toDouble())
                                .put("widthFraction", src.widthFraction.toDouble())
                                .put("heightFraction", src.heightFraction.toDouble())
                                .put("opacity", src.opacity.toDouble())
                                .put("cornerRadiusDp", src.cornerRadiusDp.toDouble())
                                .put("borderHex", src.borderHex)
                                .put("borderWidthDp", src.borderWidthDp.toDouble())
                                .put("tintHex", src.tintHex)
                                .put("textContent", src.textContent)
                                .put("imageUri", src.imageUri)
                                .put("chromaKeyEnabled", src.chromaKeyEnabled)
                                .put("brightness", src.brightness.toDouble())
                                .put("contrast", src.contrast.toDouble())
                        )
                )
            }

            sourcesArray.put(
                JSONObject()
                    .put("name", scene.name)
                    .put("id", "scene")
                    .put("uuid", "ds-scene-${scene.id}-$idx")
                    .put(
                        "settings",
                        JSONObject()
                            .put("items", sceneItems)
                            .put("accentHex", scene.accentHex)
                            .put("transitionType", scene.transitionType)
                    )
            )
        }

        val root = JSONObject()
            .put("name", collectionName)
            .put("current_scene", scenes.firstOrNull()?.name ?: "Mobile Screen")
            .put("scene_order", sceneOrder)
            .put("sources", sourcesArray)
            .put(
                "dualscreen_plugins",
                JSONObject()
                    .put("voiceHighPassEnabled", pluginConfig.voiceHighPassEnabled)
                    .put("voiceClarityEqEnabled", pluginConfig.voiceClarityEqEnabled)
                    .put("storytellingAutoDuckEnabled", pluginConfig.storytellingAutoDuckEnabled)
                    .put("videoLutPreset", pluginConfig.videoLutPreset.id)
                    .put("vignetteStrength", pluginConfig.vignetteStrength.toDouble())
                    .put("obsWsHost", pluginConfig.obsWsHost)
                    .put("obsWsPort", pluginConfig.obsWsPort)
            )

        return root.toString(2)
    }

    fun importFromObsJson(rawJson: String): ImportedObsCollection {
        val root = JSONObject(rawJson)
        val collectionName = root.optString("name", "Imported OBS Collection")
        val rawSources = root.optJSONArray("sources") ?: JSONArray()

        val sourceKindMap = HashMap<String, JSONObject>()
        val sceneObjects = mutableListOf<JSONObject>()

        for (i in 0 until rawSources.length()) {
            val obj = rawSources.optJSONObject(i) ?: continue
            val kind = obj.optString("id", "")
            val name = obj.optString("name", "")
            if (kind == "scene") {
                sceneObjects += obj
            } else if (name.isNotBlank()) {
                sourceKindMap[name] = obj
            }
        }

        val importedScenes = sceneObjects.mapIndexed { sIdx, sceneObj ->
            val sceneName = sceneObj.optString("name", "Scene ${sIdx + 1}")
            val settings = sceneObj.optJSONObject("settings") ?: JSONObject()
            val accent = settings.optString("accentHex", "#22D3EE")
            val transition = settings.optString("transitionType", TransitionType.FADE.name)
            val items = settings.optJSONArray("items") ?: JSONArray()

            val parsedSources = buildList {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val meta = item.optJSONObject("dualscreen_meta")
                    val itemName = item.optString("name", "Source ${i + 1}")
                    val srcDef = sourceKindMap[itemName]
                    val obsKind = srcDef?.optString("id", "") ?: ""
                    val srcSettings = srcDef?.optJSONObject("settings") ?: JSONObject()

                    val mappedType = meta?.optString("type")?.takeIf { it.isNotBlank() }
                        ?: fromObsSourceKind(obsKind)

                    add(
                        SourceEntity(
                            sceneId = 0L,
                            name = itemName,
                            type = mappedType,
                            isVisible = item.optBoolean("visible", true),
                            isLocked = item.optBoolean("locked", false),
                            zOrder = i,
                            xFraction = meta?.optDouble("xFraction", 0.0)?.toFloat() ?: 0f,
                            yFraction = meta?.optDouble("yFraction", 0.0)?.toFloat() ?: 0f,
                            widthFraction = meta?.optDouble("widthFraction", 1.0)?.toFloat() ?: 1f,
                            heightFraction = meta?.optDouble("heightFraction", 1.0)?.toFloat() ?: 1f,
                            scale = meta?.optJSONObject("scale")?.optDouble("x", 1.0)?.toFloat() ?: 1f,
                            opacity = meta?.optDouble("opacity", 1.0)?.toFloat() ?: 1f,
                            cornerRadiusDp = meta?.optDouble("cornerRadiusDp", 0.0)?.toFloat() ?: 0f,
                            borderHex = meta?.optString("borderHex", "#22D3EE") ?: "#22D3EE",
                            borderWidthDp = meta?.optDouble("borderWidthDp", 0.0)?.toFloat() ?: 0f,
                            tintHex = meta?.optString("tintHex", "#151822") ?: "#151822",
                            textContent = meta?.optString("textContent")?.takeIf { it.isNotBlank() }
                                ?: srcSettings.optString("text", ""),
                            imageUri = meta?.optString("imageUri")?.takeIf { it.isNotBlank() }
                                ?: srcSettings.optString("file", ""),
                            chromaKeyEnabled = meta?.optBoolean("chromaKeyEnabled", false) ?: false,
                            brightness = meta?.optDouble("brightness", 0.0)?.toFloat() ?: 0f,
                            contrast = meta?.optDouble("contrast", 1.0)?.toFloat() ?: 1f
                        )
                    )
                }
            }

            ImportedObsScene(
                scene = SceneEntity(
                    name = sceneName,
                    subtitle = "OBS Imported",
                    sortOrder = sIdx,
                    accentHex = accent,
                    transitionType = transition
                ),
                sources = if (parsedSources.isEmpty()) {
                    listOf(
                        SourceEntity(
                            sceneId = 0L,
                            name = "Display Capture",
                            type = SourceType.DISPLAY.name,
                            zOrder = 0
                        )
                    )
                } else {
                    parsedSources
                }
            )
        }

        val pluginJson = root.optJSONObject("dualscreen_plugins")
        val pluginConfig = pluginJson?.let {
            ObsPluginConfig(
                voiceHighPassEnabled = it.optBoolean("voiceHighPassEnabled", true),
                voiceClarityEqEnabled = it.optBoolean("voiceClarityEqEnabled", true),
                storytellingAutoDuckEnabled = it.optBoolean("storytellingAutoDuckEnabled", true),
                videoLutPreset = VideoLutPreset.fromId(it.optString("videoLutPreset", "NATURAL")),
                vignetteStrength = it.optDouble("vignetteStrength", 0.0).toFloat().coerceIn(0f, 0.75f),
                obsWsHost = it.optString("obsWsHost", "192.168.1.100"),
                obsWsPort = it.optInt("obsWsPort", 4455)
            )
        }

        return ImportedObsCollection(
            collectionName = collectionName,
            scenes = importedScenes,
            pluginConfig = pluginConfig
        )
    }

    private fun toObsSourceKind(type: String): String = when (type) {
        SourceType.DISPLAY.name -> "monitor_capture"
        SourceType.CAMERA.name -> "dshow_input"
        SourceType.IMAGE.name -> "image_source"
        SourceType.TEXT.name, SourceType.CLOCK.name -> "text_gdiplus"
        SourceType.COLOR.name -> "color_source"
        else -> "browser_source"
    }

    private fun fromObsSourceKind(kind: String): String = when {
        kind.contains("monitor") || kind.contains("display") || kind.contains("window") || kind.contains("game") ->
            SourceType.DISPLAY.name
        kind.contains("dshow") || kind.contains("v4l2") || kind.contains("av_capture") || kind.contains("camera") ->
            SourceType.CAMERA.name
        kind.contains("image") -> SourceType.IMAGE.name
        kind.contains("text") -> SourceType.TEXT.name
        kind.contains("color") -> SourceType.COLOR.name
        else -> SourceType.DISPLAY.name
    }
}
