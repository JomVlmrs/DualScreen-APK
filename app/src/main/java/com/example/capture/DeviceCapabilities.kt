package com.example.capture

import android.app.ActivityManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Display
import android.view.WindowManager
import com.example.data.ResolutionPreset
import com.example.data.StudioSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CodecInfoSummary(
    val h264Encoders: List<String>,
    val hevcEncoders: List<String>,
    val aacEncoders: List<String>
)

data class DeviceHardwareSnapshot(
    val displayName: String,
    val manufacturer: String,
    val model: String,
    val deviceCode: String,
    val socHint: String,
    val totalRamGb: Float,
    val cpuCores: Int,
    val screenWidth: Int,
    val screenHeight: Int,
    val refreshRateHz: Int,
    val sdkInt: Int,
    val isRedmiNote12_4G: Boolean,
    val hasHardwareH264: Boolean,
    val supports1080p60Avc: Boolean,
    val supportsHevc: Boolean
)

data class OptimizationResult(
    val profileTitle: String,
    val reason: String,
    val appliedSummary: String,
    val snapshot: DeviceHardwareSnapshot,
    val applyTo: (StudioSettings) -> StudioSettings
)

object DeviceCapabilities {
    fun supportsHevcEncoder(): Boolean {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        return list.codecInfos.any { info ->
            info.isEncoder && info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, true) }
        }
    }

    fun inspectCodecs(): CodecInfoSummary {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        val h264 = mutableListOf<String>()
        val hevc = mutableListOf<String>()
        val aac = mutableListOf<String>()
        for (info in list.codecInfos) {
            if (!info.isEncoder) continue
            for (type in info.supportedTypes) {
                when {
                    type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) -> h264.add(info.name)
                    type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, true) -> hevc.add(info.name)
                    type.equals(MediaFormat.MIMETYPE_AUDIO_AAC, true) -> aac.add(info.name)
                }
            }
        }
        return CodecInfoSummary(
            h264Encoders = h264.distinct(),
            hevcEncoders = hevc.distinct(),
            aacEncoders = aac.distinct()
        )
    }

    fun inspectDevice(context: Context): DeviceHardwareSnapshot {
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val model = Build.MODEL.orEmpty()
        val deviceCode = Build.DEVICE.orEmpty()
        val board = Build.BOARD.orEmpty()
        val hardware = Build.HARDWARE.orEmpty()

        val combined = "$manufacturer $model $deviceCode $board $hardware".lowercase(Locale.US)
        val isRedmiNote12_4G =
            deviceCode.lowercase(Locale.US) in listOf("tapas", "topaz", "sapphire", "sapphiren") ||
                combined.contains("23021raa") ||
                combined.contains("23028ra60") ||
                combined.contains("redmi note 12") && !combined.contains("pro") && !combined.contains("5g")

        val isSnapdragon685Tier =
            isRedmiNote12_4G ||
                combined.contains("sm6225") ||
                combined.contains("khaje") ||
                combined.contains("bengal")

        val am = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamGb = (memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)).toFloat().coerceAtLeast(1f)

        val wm = context.getSystemService(WindowManager::class.java)
        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            wm.maximumWindowMetrics.bounds
        } else {
            val dm = context.resources.displayMetrics
            android.graphics.Rect(0, 0, dm.widthPixels, dm.heightPixels)
        }
        val screenW = minOf(bounds.width(), bounds.height()).coerceAtLeast(720)
        val screenH = maxOf(bounds.width(), bounds.height()).coerceAtLeast(1280)

        val displayManager = context.getSystemService(DisplayManager::class.java)
        val refreshRate = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate?.toInt()?.coerceAtLeast(60) ?: 60

        val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        var hasHardwareH264 = false
        var supports1080p60Avc = false
        var supportsHevc = false

        for (info in codecs) {
            if (!info.isEncoder) continue
            val isSw = info.name.lowercase(Locale.US).startsWith("omx.google") ||
                info.name.lowercase(Locale.US).startsWith("c2.android")
            for (type in info.supportedTypes) {
                if (type.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true)) {
                    if (!isSw) hasHardwareH264 = true
                    val videoCaps = runCatching { info.getCapabilitiesForType(type).videoCapabilities }.getOrNull()
                    if (videoCaps != null) {
                        val can1080p60 = runCatching {
                            videoCaps.areSizeAndRateSupported(1080, 1920, 60.0) ||
                                videoCaps.areSizeAndRateSupported(1920, 1080, 60.0)
                        }.getOrDefault(false)
                        if (can1080p60 && !isSw) supports1080p60Avc = true
                    }
                } else if (type.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, true) && !isSw) {
                    supportsHevc = true
                }
            }
        }

        val socHint = when {
            isRedmiNote12_4G -> "Snapdragon 685 (Redmi Note 12 4G)"
            isSnapdragon685Tier -> "Snapdragon 680/685 Class"
            hardware.isNotBlank() -> hardware.uppercase(Locale.US)
            else -> Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        }

        val cleanModel = if (model.startsWith(manufacturer, ignoreCase = true)) {
            model
        } else {
            "$manufacturer $model".trim()
        }.ifBlank { "Android Device" }

        return DeviceHardwareSnapshot(
            displayName = cleanModel,
            manufacturer = manufacturer,
            model = model,
            deviceCode = deviceCode,
            socHint = socHint,
            totalRamGb = totalRamGb,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            screenWidth = screenW,
            screenHeight = screenH,
            refreshRateHz = refreshRate,
            sdkInt = Build.VERSION.SDK_INT,
            isRedmiNote12_4G = isRedmiNote12_4G,
            hasHardwareH264 = hasHardwareH264,
            supports1080p60Avc = supports1080p60Avc,
            supportsHevc = supportsHevc
        )
    }

    /**
     * Automatically selects the smoothest, zero-drop recording configuration for the current phone.
     * Explicitly tuned for Redmi Note 12 4G (Snapdragon 685 / Adreno 610 / MIUI/HyperOS) stability.
     */
    fun optimizeForCurrentDevice(context: Context): OptimizationResult {
        val snap = inspectDevice(context)
        val isLowRam = snap.totalRamGb < 3.6f
        val isMidRange = snap.isRedmiNote12_4G ||
            snap.totalRamGb < 7.2f ||
            snap.cpuCores <= 8 && !snap.supports1080p60Avc ||
            snap.socHint.contains("680") ||
            snap.socHint.contains("685")

        return when {
            snap.isRedmiNote12_4G -> redmiNote12SafeProfile(snap)

            isLowRam || !snap.hasHardwareH264 -> OptimizationResult(
                profileTitle = "Lightweight 720p30",
                reason = "Tuned for ${String.format(Locale.US, "%.1f", snap.totalRamGb)} GB RAM to keep recording smooth without frame drops or overheating.",
                appliedSummary = "720p HD • 30 fps • 4 Mbps • H.264 AVC • 128 kbps • Single View",
                snapshot = snap,
                applyTo = { s ->
                    s.copy(
                        resolutionPreset = ResolutionPreset.HD_720,
                        fps = 30,
                        videoBitrateMbps = 4,
                        encoder = "H.264 AVC",
                        rateControl = "CBR",
                        keyframeIntervalSec = 2,
                        downscaleFilter = "Bilinear",
                        colorFormat = "NV12",
                        sampleRateHz = 44100,
                        audioChannels = "Stereo",
                        audioBitrateKbps = 128,
                        replayBufferSec = 20,
                        studioModeEnabled = false,
                        countdownSeconds = 3,
                        activeProfileName = "Auto 720p30 Lite"
                    )
                }
            )

            isMidRange -> OptimizationResult(
                profileTitle = "Balanced 1080p30",
                reason = "Optimized for ${snap.displayName} (${String.format(Locale.US, "%.1f", snap.totalRamGb)} GB RAM) using stable hardware H.264 AVC to prevent encoder lag.",
                appliedSummary = "1080p FHD • 30 fps • 6 Mbps • H.264 AVC • 128 kbps • Single View",
                snapshot = snap,
                applyTo = { s ->
                    s.copy(
                        resolutionPreset = ResolutionPreset.FHD_1080,
                        fps = 30,
                        videoBitrateMbps = 6,
                        encoder = "H.264 AVC",
                        rateControl = "CBR",
                        keyframeIntervalSec = 2,
                        downscaleFilter = "Bilinear",
                        colorFormat = "NV12",
                        sampleRateHz = 48000,
                        audioChannels = "Stereo",
                        audioBitrateKbps = 128,
                        replayBufferSec = 30,
                        studioModeEnabled = false,
                        countdownSeconds = 3,
                        activeProfileName = "Auto 1080p30 Safe"
                    )
                }
            )

            else -> OptimizationResult(
                profileTitle = "Smooth 1080p60",
                reason = "Your ${snap.displayName} (${String.format(Locale.US, "%.1f", snap.totalRamGb)} GB RAM) supports hardware 1080p60 H.264 encoding smoothly.",
                appliedSummary = "1080p FHD • 60 fps • 10 Mbps • H.264 AVC • 192 kbps • 48 kHz",
                snapshot = snap,
                applyTo = { s ->
                    s.copy(
                        resolutionPreset = ResolutionPreset.FHD_1080,
                        fps = 60,
                        videoBitrateMbps = 10,
                        encoder = "H.264 AVC",
                        rateControl = "CBR",
                        keyframeIntervalSec = 2,
                        downscaleFilter = "Bicubic",
                        colorFormat = "NV12",
                        sampleRateHz = 48000,
                        audioChannels = "Stereo",
                        audioBitrateKbps = 192,
                        replayBufferSec = 30,
                        countdownSeconds = 3,
                        activeProfileName = "Auto 1080p60 Pro"
                    )
                }
            )
        }
    }

    /**
     * Explicit Redmi Note 12 4G (Snapdragon 685 / Adreno 610 / 1080×2400 AMOLED) compatible profile.
     * Avoids encoder crashes, audio drift, and MIUI/HyperOS thermal frame drops.
     */
    fun redmiNote12SafeProfile(snap: DeviceHardwareSnapshot): OptimizationResult {
        return OptimizationResult(
            profileTitle = "Redmi Note 12 4G Optimized",
            reason = "Tuned for Snapdragon 685 / Adreno 610 using hardware H.264 AVC, NV12, CBR 6 Mbps, and Single View to stay cool and drop-free.",
            appliedSummary = "1080p FHD • 30 fps • 6 Mbps • H.264 AVC • CBR • NV12 • 48 kHz 128k",
            snapshot = snap,
            applyTo = { s ->
                s.copy(
                    resolutionPreset = ResolutionPreset.FHD_1080,
                    fps = 30,
                    videoBitrateMbps = 6,
                    encoder = "H.264 AVC",
                    rateControl = "CBR",
                    keyframeIntervalSec = 2,
                    downscaleFilter = "Bilinear",
                    colorFormat = "NV12",
                    sampleRateHz = 48000,
                    audioChannels = "Stereo",
                    audioBitrateKbps = 128,
                    replayBufferSec = 30,
                    studioModeEnabled = false,
                    countdownSeconds = 3,
                    keepScreenOn = true,
                    autoStopOnScreenOff = true,
                    lowLatencyMode = true,
                    activeProfileName = "Redmi Note 12 4G"
                )
            }
        )
    }

    suspend fun testRtmpReachability(serverUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val trimmed = serverUrl.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Enter an RTMP server URL in Stream Settings."))
        }
        runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: ""
            if (scheme !in listOf("rtmp", "rtmps", "srt")) {
                throw IllegalArgumentException("URL must start with rtmp://, rtmps://, or srt://")
            }
            val host = uri.host ?: throw IllegalArgumentException("Missing host in server URL.")
            val port = when {
                uri.port > 0 -> uri.port
                scheme == "rtmps" -> 443
                scheme == "srt" -> 9000
                else -> 1935
            }
            val startMs = System.currentTimeMillis()
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), 3500)
            }
            val rtt = System.currentTimeMillis() - startMs
            "Endpoint reachable ($host:$port • ${rtt} ms RTT)"
        }
    }

    suspend fun saveBitmapSnapshot(context: Context, bitmap: Bitmap): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val name = "DualScreen_Snap_$timestamp.png"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/DualScreen")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                }
                val uri = context.contentResolver.insert(collection, values)
                    ?: throw IllegalStateException("Could not create snapshot in Pictures/DualScreen")

                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
                } ?: throw IllegalStateException("Could not write snapshot image")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    context.contentResolver.update(uri, values, null, null)
                }
                "Saved $name to Pictures/DualScreen"
            }
        }
}
