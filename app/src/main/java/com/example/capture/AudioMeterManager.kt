package com.example.capture

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

data class DetectedMicDevice(
    val id: Int,
    val name: String,
    val typeLabel: String,
    val isExternal: Boolean,
    val isBluetooth: Boolean = false,
    val isUsb: Boolean = false,
    val isWiredHeadset: Boolean = false,
    val sampleRates: List<Int> = emptyList()
)

enum class SignalStatus(val label: String) {
    OFF("Mic Off"),
    SILENCE("Silence"),
    ACTIVE("Signal Detected"),
    CLIPPING("Clipping!")
}

/**
 * Real-time microphone hardware detector + hot-plug BroadcastReceiver + live AudioRecord VU meter.
 * Detects Built-in, 3.5mm Wired Headset (Redmi Note 12 4G), USB mics, and Bluetooth mics immediately.
 */
class AudioMeterManager(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var monitorJob: Job? = null
    @Volatile
    private var activeMonitorRecord: AudioRecord? = null
    private var smoothedPeakL: Float = 0f
    private var smoothedPeakR: Float = 0f

    private val _detectedMics = MutableStateFlow<List<DetectedMicDevice>>(emptyList())
    val detectedMics: StateFlow<List<DetectedMicDevice>> = _detectedMics.asStateFlow()

    private val _preferredDeviceId = MutableStateFlow<Int?>(null)
    val preferredDeviceId: StateFlow<Int?> = _preferredDeviceId.asStateFlow()

    private val _plugEventMessage = MutableStateFlow<String?>(null)
    val plugEventMessage: StateFlow<String?> = _plugEventMessage.asStateFlow()

    private val _isWiredHeadsetPlugged = MutableStateFlow(false)
    val isWiredHeadsetPlugged: StateFlow<Boolean> = _isWiredHeadsetPlugged.asStateFlow()

    private var callbackRegistered = false
    private var receiverRegistered = false

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            val prevIds = _detectedMics.value.map { it.id }.toSet()
            val updated = refreshDetectedMicrophones()
            val newlyAdded = updated.filter { it.id !in prevIds && it.isExternal }
            if (newlyAdded.isNotEmpty()) {
                val mic = newlyAdded.first()
                _plugEventMessage.value = "Plugged in: ${mic.name} (${mic.typeLabel})"
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            val prevList = _detectedMics.value
            val updated = refreshDetectedMicrophones()
            val newIds = updated.map { it.id }.toSet()
            val removed = prevList.filter { it.id !in newIds && it.isExternal }
            if (removed.isNotEmpty()) {
                val mic = removed.first()
                _plugEventMessage.value = "Unplugged: ${mic.name}"
            }
        }
    }

    private val hotPlugReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_HEADSET_PLUG -> {
                    val state = intent.getIntExtra("state", -1)
                    val hasMic = intent.getIntExtra("microphone", 0) == 1
                    val name = intent.getStringExtra("name")?.takeIf { it.isNotBlank() } ?: "Wired Headset"
                    _isWiredHeadsetPlugged.value = (state == 1)
                    refreshDetectedMicrophones()
                    when (state) {
                        1 -> _plugEventMessage.value = if (hasMic) {
                            "Plugged in: $name Mic (3.5mm)"
                        } else {
                            "Headphones plugged in (using Built-in Mic)"
                        }
                        0 -> _plugEventMessage.value = "Wired headset unplugged"
                    }
                }
                AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED -> {
                    val scoState = intent.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, -1)
                    refreshDetectedMicrophones()
                    if (scoState == AudioManager.SCO_AUDIO_STATE_CONNECTED) {
                        _plugEventMessage.value = "Bluetooth mic connected"
                    } else if (scoState == AudioManager.SCO_AUDIO_STATE_DISCONNECTED) {
                        _plugEventMessage.value = "Bluetooth mic disconnected"
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    Handler(Looper.getMainLooper()).postDelayed({
                        val updated = refreshDetectedMicrophones()
                        val usbMic = updated.firstOrNull { it.isUsb }
                        if (usbMic != null) {
                            _plugEventMessage.value = "USB Mic plugged in: ${usbMic.name}"
                        } else {
                            _plugEventMessage.value = "USB device connected — checking mic…"
                        }
                    }, 350L)
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    refreshDetectedMicrophones()
                    _plugEventMessage.value = "USB device unplugged"
                }
            }
        }
    }

    init {
        registerDeviceCallback()
        registerHotPlugReceiver()
        refreshDetectedMicrophones()
    }

    private fun registerDeviceCallback() {
        if (callbackRegistered || audioManager == null) return
        runCatching {
            audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
            callbackRegistered = true
        }
    }

    private fun registerHotPlugReceiver() {
        if (receiverRegistered) return
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_HEADSET_PLUG)
                addAction(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED)
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(hotPlugReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                context.registerReceiver(hotPlugReceiver, filter)
            }
            receiverRegistered = true
        }
    }

    fun consumePlugEvent() {
        _plugEventMessage.value = null
    }

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshDetectedMicrophones(): List<DetectedMicDevice> {
        val manager = audioManager ?: return emptyList()
        val inputs = runCatching {
            manager.getDevices(AudioManager.GET_DEVICES_INPUTS)
        }.getOrDefault(emptyArray())

        var bestBuiltIn: DetectedMicDevice? = null
        var bestBuiltInPriority = Int.MAX_VALUE
        val externalByKey = linkedMapOf<String, DetectedMicDevice>()

        for (info in inputs) {
            val typeLabel = mapInputDeviceType(info.type) ?: continue
            val isWired = info.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                info.type == AudioDeviceInfo.TYPE_LINE_ANALOG
            val isUsb = info.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                info.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                info.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
            val isBt = info.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                info.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            val isExternal = info.type != AudioDeviceInfo.TYPE_BUILTIN_MIC
            val sampleRates = info.sampleRates?.toList().orEmpty()

            if (!isExternal) {
                // Collapse all internal phone mic capsules (bottom/back/top/primary) into ONE Built-in Mic entry
                val addr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    info.address.lowercase()
                } else ""
                val priority = when (addr) {
                    "bottom", "" -> 0
                    "top" -> 1
                    else -> 2
                }
                if (bestBuiltIn == null || priority < bestBuiltInPriority) {
                    bestBuiltInPriority = priority
                    bestBuiltIn = DetectedMicDevice(
                        id = info.id,
                        name = "Built-in Mic",
                        typeLabel = "Built-in Mic",
                        isExternal = false,
                        isBluetooth = false,
                        isUsb = false,
                        isWiredHeadset = false,
                        sampleRates = sampleRates
                    )
                }
            } else {
                val rawName = info.productName?.toString()?.trim().orEmpty()
                val hasCustomProductName = rawName.isNotBlank() &&
                    !rawName.equals(Build.MODEL, ignoreCase = true) &&
                    !rawName.equals("USB-Audio", ignoreCase = true)
                val friendlyName = if (hasCustomProductName) rawName else typeLabel

                val cleanedNameKey = rawName
                    .lowercase()
                    .replace("usb-audio", "")
                    .replace(Regex("[^a-z0-9]"), "")
                val normalizedNameKey = if (hasCustomProductName && cleanedNameKey.isNotBlank()) {
                    cleanedNameKey
                } else {
                    "default"
                }

                // Android HALs often register multiple logical entries per physical mic:
                // - Bluetooth: TYPE_BLUETOOTH_SCO + TYPE_BLE_HEADSET
                // - Wired 3.5mm: TYPE_WIRED_HEADSET + TYPE_LINE_ANALOG
                // - USB: TYPE_USB_HEADSET + TYPE_USB_DEVICE
                val dedupKey = when {
                    isWired -> "wired"
                    isBt -> "bt"
                    isUsb -> "usb"
                    else -> "ext_$normalizedNameKey"
                }

                val priority = when (info.type) {
                    AudioDeviceInfo.TYPE_WIRED_HEADSET -> 0
                    AudioDeviceInfo.TYPE_USB_HEADSET -> 0
                    AudioDeviceInfo.TYPE_USB_DEVICE -> 1
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> 0
                    AudioDeviceInfo.TYPE_BLE_HEADSET -> 1
                    else -> 2
                }

                val candidate = DetectedMicDevice(
                    id = info.id,
                    name = friendlyName,
                    typeLabel = typeLabel,
                    isExternal = true,
                    isBluetooth = isBt,
                    isUsb = isUsb,
                    isWiredHeadset = isWired,
                    sampleRates = sampleRates
                )
                val existing = externalByKey[dedupKey]
                val existingPriority = existing?.let {
                    if (it.typeLabel == "Bluetooth Mic" || it.typeLabel == "Wired Headset Mic" || it.typeLabel == "USB Headset Mic") 0 else 1
                } ?: Int.MAX_VALUE

                if (existing == null || priority < existingPriority) {
                    externalByKey[dedupKey] = candidate
                }
            }
        }

        val distinctResult = buildList {
            addAll(externalByKey.values.sortedBy { it.id })
            bestBuiltIn?.let { add(it) }
        }
        _detectedMics.value = distinctResult

        val pref = _preferredDeviceId.value
        if (pref != null && distinctResult.none { it.id == pref }) {
            _preferredDeviceId.value = null
        }

        val activeDevice = distinctResult.firstOrNull { it.id == _preferredDeviceId.value }
            ?: distinctResult.firstOrNull { it.isExternal }
            ?: distinctResult.firstOrNull()

        CaptureStateHolder.update {
            it.copy(
                activeMicName = activeDevice?.name ?: "No Mic Detected",
                activeMicIsExternal = activeDevice?.isExternal == true
            )
        }
        return distinctResult
    }

    fun selectPreferredDevice(deviceId: Int?) {
        _preferredDeviceId.value = deviceId
        val mics = _detectedMics.value
        val activeDevice = mics.firstOrNull { it.id == deviceId }
            ?: mics.firstOrNull { it.isExternal }
            ?: mics.firstOrNull()
        CaptureStateHolder.update {
            it.copy(
                activeMicName = activeDevice?.name ?: "No Mic Detected",
                activeMicIsExternal = activeDevice?.isExternal == true
            )
        }
        if (monitorJob?.isActive == true) {
            stopMonitoring()
            startMonitoring()
        }
    }

    fun resolveAudioDeviceInfo(deviceId: Int?): AudioDeviceInfo? {
        if (deviceId == null || audioManager == null) return null
        return runCatching {
            audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.id == deviceId }
        }.getOrNull()
    }

    fun startMonitoring() {
        if (!hasMicPermission() || monitorJob?.isActive == true) return
        if (CaptureStateHolder.state.value.status != CaptureStatus.IDLE) return

        refreshDetectedMicrophones()

        monitorJob = scope.launch {
            val sampleRate = 48000
            val tryStereo = AudioFormat.CHANNEL_IN_STEREO
            val minStereoBuf = AudioRecord.getMinBufferSize(sampleRate, tryStereo, AudioFormat.ENCODING_PCM_16BIT)
            val useStereo = minStereoBuf > 0

            val channelConfig = if (useStereo) tryStereo else AudioFormat.CHANNEL_IN_MONO
            val fallbackRate = if (useStereo) sampleRate else 44100
            val minBuffer = AudioRecord.getMinBufferSize(fallbackRate, channelConfig, AudioFormat.ENCODING_PCM_16BIT)
            if (minBuffer <= 0) return@launch

            val bufferSize = (minBuffer * 2).coerceAtLeast(2048)
            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    fallbackRate,
                    channelConfig,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
            }.getOrNull() ?: return@launch

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                return@launch
            }

            val preferredInfo = resolveAudioDeviceInfo(_preferredDeviceId.value)
            if (preferredInfo != null) {
                runCatching { recorder.setPreferredDevice(preferredInfo) }
            }

            activeMonitorRecord = recorder
            try {
                recorder.startRecording()
                val samples = ShortArray(bufferSize / 2)
                CaptureStateHolder.update {
                    it.copy(isMicActive = true, signalStatus = SignalStatus.SILENCE)
                }

                while (isActive && CaptureStateHolder.state.value.status == CaptureStatus.IDLE) {
                    val read = recorder.read(samples, 0, samples.size)
                    if (read > 0) {
                        val st = CaptureStateHolder.state.value
                        if (st.isMicMutedQuick || st.isMasterMuted) {
                            smoothedPeakL = 0f
                            smoothedPeakR = 0f
                            CaptureStateHolder.update {
                                it.copy(
                                    micDbNormalized = 0f,
                                    micLeftNormalized = 0f,
                                    micRightNormalized = 0f,
                                    micPeakNormalized = 0f,
                                    micPeakLeftNormalized = 0f,
                                    micPeakRightNormalized = 0f,
                                    micDbValue = -60f,
                                    signalStatus = SignalStatus.OFF
                                )
                            }
                            continue
                        }

                        var sumSqL = 0.0
                        var sumSqR = 0.0
                        var maxL = 0
                        var maxR = 0
                        var countL = 0
                        var countR = 0

                        if (useStereo) {
                            var i = 0
                            while (i + 1 < read) {
                                val l = samples[i].toInt()
                                val r = samples[i + 1].toInt()
                                val al = abs(l)
                                val ar = abs(r)
                                if (al > maxL) maxL = al
                                if (ar > maxR) maxR = ar
                                sumSqL += l.toDouble() * l.toDouble()
                                sumSqR += r.toDouble() * r.toDouble()
                                countL++
                                countR++
                                i += 2
                            }
                        } else {
                            for (i in 0 until read) {
                                val s = samples[i].toInt()
                                val a = abs(s)
                                if (a > maxL) maxL = a
                                sumSqL += s.toDouble() * s.toDouble()
                                countL++
                            }
                            maxR = maxL
                            sumSqR = sumSqL
                            countR = countL
                        }

                        val normL = rmsToNormalized(sumSqL, countL)
                        val normR = rmsToNormalized(sumSqR, countR)
                        val peakL = sampleToNormalized(maxL)
                        val peakR = sampleToNormalized(maxR)

                        smoothedPeakL = if (peakL > smoothedPeakL) peakL else (smoothedPeakL * 0.91f)
                        smoothedPeakR = if (peakR > smoothedPeakR) peakR else (smoothedPeakR * 0.91f)

                        val combined = maxOf(normL, normR)
                        val combinedPeak = maxOf(peakL, peakR)
                        val dbVal = (combined * 60f) - 60f

                        val signalStatus = when {
                            combinedPeak >= 0.93f -> SignalStatus.CLIPPING
                            combined >= 0.14f -> SignalStatus.ACTIVE
                            else -> SignalStatus.SILENCE
                        }

                        CaptureStateHolder.update {
                            it.copy(
                                micDbNormalized = combined,
                                micLeftNormalized = normL,
                                micRightNormalized = normR,
                                micPeakNormalized = maxOf(smoothedPeakL, smoothedPeakR),
                                micPeakLeftNormalized = smoothedPeakL,
                                micPeakRightNormalized = smoothedPeakR,
                                micDbValue = dbVal,
                                signalStatus = signalStatus
                            )
                        }
                    }
                }
            } catch (_: Exception) {
                // Gracefully release
            } finally {
                activeMonitorRecord = null
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                if (CaptureStateHolder.state.value.status == CaptureStatus.IDLE) {
                    CaptureStateHolder.update {
                        it.copy(
                            micDbNormalized = 0f,
                            micLeftNormalized = 0f,
                            micRightNormalized = 0f,
                            micPeakNormalized = 0f,
                            micPeakLeftNormalized = 0f,
                            micPeakRightNormalized = 0f,
                            micDbValue = -60f,
                            isMicActive = false,
                            signalStatus = SignalStatus.OFF
                        )
                    }
                }
            }
        }
    }

    fun stopMonitoring() {
        val job = monitorJob
        monitorJob = null
        job?.cancel()
        activeMonitorRecord?.let { rec ->
            runCatching { rec.stop() }
        }
        smoothedPeakL = 0f
        smoothedPeakR = 0f
        if (CaptureStateHolder.state.value.status == CaptureStatus.IDLE) {
            CaptureStateHolder.update {
                it.copy(
                    micDbNormalized = 0f,
                    micLeftNormalized = 0f,
                    micRightNormalized = 0f,
                    micPeakNormalized = 0f,
                    micPeakLeftNormalized = 0f,
                    micPeakRightNormalized = 0f,
                    micDbValue = -60f,
                    isMicActive = false,
                    signalStatus = SignalStatus.OFF
                )
            }
        }
    }

    fun stopMonitoringAndWait() {
        val job = monitorJob
        monitorJob = null
        activeMonitorRecord?.let { rec ->
            runCatching { rec.stop() }
        }
        if (job != null && job.isActive) {
            runBlocking(Dispatchers.IO) {
                runCatching { job.cancelAndJoin() }
            }
        }
        smoothedPeakL = 0f
        smoothedPeakR = 0f
    }

    fun release() {
        stopMonitoring()
        if (callbackRegistered && audioManager != null) {
            runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
            callbackRegistered = false
        }
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(hotPlugReceiver) }
            receiverRegistered = false
        }
    }

    private fun rmsToNormalized(sumSquares: Double, count: Int): Float {
        if (count <= 0) return 0f
        val rms = sqrt(sumSquares / count)
        if (rms <= 1.0) return 0f
        val db = (20.0 * log10(rms / 32767.0)).toFloat()
        return ((db + 60f) / 60f).coerceIn(0f, 1f)
    }

    private fun sampleToNormalized(maxSample: Int): Float {
        if (maxSample <= 1) return 0f
        val db = (20.0 * log10(maxSample / 32767.0)).toFloat()
        return ((db + 60f) / 60f).coerceIn(0f, 1f)
    }

    private fun mapInputDeviceType(type: Int): String? {
        return when (type) {
            AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in Mic"
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset Mic"
            AudioDeviceInfo.TYPE_USB_HEADSET -> "USB Headset Mic"
            AudioDeviceInfo.TYPE_USB_DEVICE -> "USB Audio Mic"
            AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB Accessory Mic"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth Mic"
            AudioDeviceInfo.TYPE_BLE_HEADSET -> "Bluetooth LE Mic"
            AudioDeviceInfo.TYPE_LINE_ANALOG -> "Line-In Analog"
            AudioDeviceInfo.TYPE_LINE_DIGITAL -> "Line-In Digital"
            AudioDeviceInfo.TYPE_REMOTE_SUBMIX -> null
            AudioDeviceInfo.TYPE_TELEPHONY -> null
            else -> null
        }
    }
}
