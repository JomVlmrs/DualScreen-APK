package com.example.capture

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioManager
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.DualScreenApp
import com.example.MainActivity
import com.example.R
import com.example.data.RecordingEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10

class DualScreenCaptureService : Service() {

    companion object {
        const val ACTION_START = "com.example.dualscreen.ACTION_START"
        const val ACTION_STOP = "com.example.dualscreen.ACTION_STOP"
        const val ACTION_PAUSE_RESUME = "com.example.dualscreen.ACTION_PAUSE_RESUME"
        const val ACTION_SAVE_REPLAY = "com.example.dualscreen.ACTION_SAVE_REPLAY"
        const val ACTION_TOGGLE_MIC_MUTE = "com.example.dualscreen.ACTION_TOGGLE_MIC_MUTE"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_SCENE_NAME = "extra_scene_name"
        const val EXTRA_SHORT_EDGE = "extra_short_edge"
        const val EXTRA_FPS = "extra_fps"
        const val EXTRA_BITRATE_MBPS = "extra_bitrate_mbps"
        const val EXTRA_AUDIO_BITRATE_KBPS = "extra_audio_bitrate_kbps"
        const val EXTRA_SAMPLE_RATE = "extra_sample_rate"
        const val EXTRA_ENCODER = "extra_encoder"
        const val EXTRA_CAPTURE_MIC = "extra_capture_mic"
        const val EXTRA_PREFERRED_MIC_ID = "extra_preferred_mic_id"
        const val EXTRA_IS_REPLAY_MODE = "extra_is_replay_mode"
        const val EXTRA_REPLAY_SEC = "extra_replay_sec"
        const val EXTRA_SET_MUTED = "extra_set_muted"

        private const val NOTIFICATION_ID = 4201
        private const val CHANNEL_ID = "dualscreen_capture_channel"

        fun formatTimecode(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var outputUri: Uri? = null
    private var outputPfd: ParcelFileDescriptor? = null

    private var activeSceneName: String = "Gameplay + Cam"
    private var targetWidth: Int = 1080
    private var targetHeight: Int = 1920
    private var targetFps: Int = 60
    private var targetBitrateMbps: Int = 8
    private var targetEncoder: String = "H.264 AVC"
    private var isReplayMode: Boolean = false
    private var isMicEnabled: Boolean = false
    private var isPaused: Boolean = false
    private var startedAtRealtimeMs: Long = 0L
    private var accumulatedElapsedMs: Long = 0L
    private var smoothedPeak: Float = 0f
    private var didApplyMicMute: Boolean = false
    private lateinit var audioManager: AudioManager

    private var currentTitle: String = "DualScreen"

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopAndFinalize(isReplayClip = isReplayMode)
        }

        override fun onCapturedContentResize(width: Int, height: Int) {
            if (width > 0 && height > 0) {
                virtualDisplay?.resize(
                    evenDimension(targetWidth),
                    evenDimension(targetHeight),
                    resources.configuration.densityDpi.coerceAtLeast(DisplayMetrics.DENSITY_MEDIUM)
                )
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(AudioManager::class.java)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> handleStart(intent)
            ACTION_PAUSE_RESUME -> togglePauseResume()
            ACTION_TOGGLE_MIC_MUTE -> {
                val explicitMute = if (intent.hasExtra(EXTRA_SET_MUTED)) {
                    intent.getBooleanExtra(EXTRA_SET_MUTED, false)
                } else {
                    null
                }
                toggleMicMute(explicitMute)
            }
            ACTION_SAVE_REPLAY -> {
                if (isReplayMode) {
                    stopAndFinalize(isReplayClip = true, message = "Replay clip saved to Movies/DualScreen")
                }
            }
            ACTION_STOP -> stopAndFinalize(isReplayClip = isReplayMode)
        }
        return START_NOT_STICKY
    }

    private fun handleStart(intent: Intent) {
        if (mediaProjection != null) return

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val resultData: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            CaptureStateHolder.resetToIdle(errorMessage = "Screen capture permission was not granted.")
            stopSelf()
            return
        }

        // Stop idle audio monitoring so MediaRecorder has exclusive access to mic
        (application as DualScreenApp).container.audioMeterManager.stopMonitoring()

        activeSceneName = intent.getStringExtra(EXTRA_SCENE_NAME) ?: "Gameplay + Cam"
        val requestedShortEdge = intent.getIntExtra(EXTRA_SHORT_EDGE, 1080)
        targetFps = intent.getIntExtra(EXTRA_FPS, 60).coerceIn(24, 60)
        targetBitrateMbps = intent.getIntExtra(EXTRA_BITRATE_MBPS, 8).coerceIn(2, 24)
        val audioBitrateKbps = intent.getIntExtra(EXTRA_AUDIO_BITRATE_KBPS, 192).coerceIn(64, 320)
        val sampleRate = intent.getIntExtra(EXTRA_SAMPLE_RATE, 48000)
        targetEncoder = intent.getStringExtra(EXTRA_ENCODER) ?: "H.264 AVC"
        val wantsMic = intent.getBooleanExtra(EXTRA_CAPTURE_MIC, true)
        val preferredMicId = intent.getIntExtra(EXTRA_PREFERRED_MIC_ID, -1).takeIf { it > 0 }
        isReplayMode = intent.getBooleanExtra(EXTRA_IS_REPLAY_MODE, false)
        val replaySec = intent.getIntExtra(EXTRA_REPLAY_SEC, 30)

        val micGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        isMicEnabled = wantsMic && micGranted

        // Hide Auto-Hide floating widget BEFORE VirtualDisplay captures frame 1
        CaptureStateHolder.update { it.copy(isRecordingPreparing = true) }

        // Start foreground service with proper API 34+ types ONLY after MediaProjection consent
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            if (isMicEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            types
        } else {
            0
        }

        val initialNotification = buildNotification(
            title = if (isReplayMode) getString(R.string.notification_replay_title) else getString(R.string.notification_recording_title),
            text = "$activeSceneName • 00:00:00"
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, initialNotification, fgsType)
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        try {
            val mpManager = getSystemService(MediaProjectionManager::class.java)
            val projection = mpManager.getMediaProjection(resultCode, resultData)
                ?: throw IllegalStateException("MediaProjection returned null")
            mediaProjection = projection
            projection.registerCallback(projectionCallback, Handler(Looper.getMainLooper()))

            val (computedW, computedH) = computeCaptureDimensions(requestedShortEdge)
            targetWidth = evenDimension(computedW)
            targetHeight = evenDimension(computedH)

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            currentTitle = if (isReplayMode) "DualScreen_Replay_$timestamp" else "DualScreen_$timestamp"

            val uri = createVideoMediaStoreEntry(currentTitle)
                ?: throw IllegalStateException("Unable to create video output in MediaStore")
            outputUri = uri

            val pfd = contentResolver.openFileDescriptor(uri, "w")
                ?: throw IllegalStateException("Unable to open output file descriptor")
            outputPfd = pfd

            val recorder = createMediaRecorder(
                pfd = pfd,
                width = targetWidth,
                height = targetHeight,
                fps = targetFps,
                videoBitrateMbps = targetBitrateMbps,
                audioBitrateKbps = audioBitrateKbps,
                sampleRate = sampleRate,
                encoder = targetEncoder,
                includeMic = isMicEnabled,
                preferredMicId = preferredMicId
            )
            mediaRecorder = recorder
            recorder.prepare()

            val dpi = resources.configuration.densityDpi.coerceAtLeast(DisplayMetrics.DENSITY_MEDIUM)
            virtualDisplay = projection.createVirtualDisplay(
                "DualScreenVirtualDisplay",
                targetWidth,
                targetHeight,
                dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                null
            )

            recorder.start()
            isPaused = false
            accumulatedElapsedMs = 0L
            startedAtRealtimeMs = SystemClock.elapsedRealtime()

            val initialMuted = CaptureStateHolder.state.value.isMicMutedQuick
            if (isMicEnabled && initialMuted) {
                runCatching {
                    audioManager.isMicrophoneMute = true
                    didApplyMicMute = true
                }
            } else {
                runCatching { audioManager.isMicrophoneMute = false }
                didApplyMicMute = false
            }

            CaptureStateHolder.update {
                it.copy(
                    status = if (isReplayMode) CaptureStatus.REPLAY_BUFFER else CaptureStatus.RECORDING,
                    isRecordingPreparing = false,
                    elapsedMs = 0L,
                    activeSceneName = activeSceneName,
                    actualWidth = targetWidth,
                    actualHeight = targetHeight,
                    actualFps = targetFps,
                    bitrateMbps = targetBitrateMbps,
                    encoderLabel = targetEncoder,
                    isMicActive = isMicEnabled,
                    bufferDurationSec = replaySec,
                    lastSavedMessage = null,
                    lastErrorMessage = null
                )
            }

            startTelemetryLoop()
        } catch (e: Exception) {
            releaseResources(deletePending = true)
            CaptureStateHolder.resetToIdle(
                errorMessage = "Recording failed to start: ${e.message ?: "Unknown error"}"
            )
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun computeCaptureDimensions(requestedShortEdge: Int): Pair<Int, Int> {
        val windowManager = getSystemService(WindowManager::class.java)
        val bounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.maximumWindowMetrics.bounds
        } else {
            val dm = resources.displayMetrics
            android.graphics.Rect(0, 0, dm.widthPixels, dm.heightPixels)
        }
        val rawW = bounds.width().coerceAtLeast(720)
        val rawH = bounds.height().coerceAtLeast(720)

        if (requestedShortEdge <= 0) {
            return rawW to rawH
        }

        val currentShort = minOf(rawW, rawH)
        if (currentShort <= requestedShortEdge) {
            return rawW to rawH
        }
        val scale = requestedShortEdge.toFloat() / currentShort.toFloat()
        return (rawW * scale).toInt() to (rawH * scale).toInt()
    }

    private fun evenDimension(value: Int): Int {
        val clamped = value.coerceAtLeast(240)
        return if (clamped % 2 == 0) clamped else clamped - 1
    }

    private fun createMediaRecorder(
        pfd: ParcelFileDescriptor,
        width: Int,
        height: Int,
        fps: Int,
        videoBitrateMbps: Int,
        audioBitrateKbps: Int,
        sampleRate: Int,
        encoder: String,
        includeMic: Boolean,
        preferredMicId: Int?
    ): MediaRecorder {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(this)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        recorder.apply {
            if (includeMic) {
                setAudioSource(MediaRecorder.AudioSource.MIC)
            }
            setVideoSource(MediaRecorder.VideoSource.SURFACE)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setOutputFile(pfd.fileDescriptor)
            setVideoSize(width, height)
            setVideoFrameRate(fps)
            setVideoEncodingBitRate(videoBitrateMbps * 1_000_000)

            val useHevc = encoder.contains("265") || encoder.contains("HEVC")
            val videoEncoder = if (useHevc && DeviceCapabilities.supportsHevcEncoder()) {
                MediaRecorder.VideoEncoder.HEVC
            } else {
                targetEncoder = "H.264 AVC"
                MediaRecorder.VideoEncoder.H264
            }
            setVideoEncoder(videoEncoder)

            if (includeMic) {
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(audioBitrateKbps * 1000)
                setAudioSamplingRate(sampleRate)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && preferredMicId != null) {
                    val deviceInfo = (application as DualScreenApp).container.audioMeterManager.resolveAudioDeviceInfo(preferredMicId)
                    if (deviceInfo != null) {
                        runCatching { setPreferredDevice(deviceInfo) }
                    }
                }
            }
        }
        return recorder
    }

    private fun createVideoMediaStoreEntry(displayTitle: String): Uri? {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "$displayTitle.mp4")
            put(MediaStore.Video.Media.TITLE, displayTitle)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/DualScreen")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        return contentResolver.insert(collection, values)
    }

    private fun togglePauseResume() {
        val recorder = mediaRecorder ?: return
        if (isReplayMode) return
        try {
            if (!isPaused) {
                recorder.pause()
                accumulatedElapsedMs += SystemClock.elapsedRealtime() - startedAtRealtimeMs
                isPaused = true
                CaptureStateHolder.update {
                    it.copy(
                        status = CaptureStatus.PAUSED,
                        elapsedMs = accumulatedElapsedMs,
                        micDbNormalized = 0f
                    )
                }
                updateNotification(
                    getString(R.string.notification_paused_title),
                    "$activeSceneName • ${formatTimecode(accumulatedElapsedMs)}"
                )
            } else {
                recorder.resume()
                startedAtRealtimeMs = SystemClock.elapsedRealtime()
                isPaused = false
                CaptureStateHolder.update { it.copy(status = CaptureStatus.RECORDING) }
                updateNotification(
                    getString(R.string.notification_recording_title),
                    "$activeSceneName • ${formatTimecode(accumulatedElapsedMs)}"
                )
            }
        } catch (_: Exception) {
            // Device may not support pause/resume safely
        }
    }

    private fun toggleMicMute(explicitMuted: Boolean? = null) {
        val nextMuted = explicitMuted ?: !CaptureStateHolder.state.value.isMicMutedQuick
        runCatching {
            audioManager.isMicrophoneMute = nextMuted
            didApplyMicMute = nextMuted
        }
        if (nextMuted) {
            smoothedPeak = 0f
        }
        CaptureStateHolder.update {
            it.copy(
                isMicMutedQuick = nextMuted,
                micDbNormalized = if (nextMuted) 0f else it.micDbNormalized,
                micLeftNormalized = if (nextMuted) 0f else it.micLeftNormalized,
                micRightNormalized = if (nextMuted) 0f else it.micRightNormalized,
                micPeakNormalized = if (nextMuted) 0f else it.micPeakNormalized,
                micPeakLeftNormalized = if (nextMuted) 0f else it.micPeakLeftNormalized,
                micPeakRightNormalized = if (nextMuted) 0f else it.micPeakRightNormalized,
                micDbValue = if (nextMuted) -60f else it.micDbValue,
                signalStatus = if (nextMuted) SignalStatus.OFF else it.signalStatus
            )
        }
        val title = when {
            isPaused -> getString(R.string.notification_paused_title)
            isReplayMode -> getString(R.string.notification_replay_title)
            else -> getString(R.string.notification_recording_title)
        }
        val elapsed = if (isPaused) {
            accumulatedElapsedMs
        } else {
            (accumulatedElapsedMs + (SystemClock.elapsedRealtime() - startedAtRealtimeMs)).coerceAtLeast(0L)
        }
        updateNotification(title, "$activeSceneName • ${formatTimecode(elapsed)}")
    }

    private fun startTelemetryLoop() {
        timerJob?.cancel()
        var tickCount = 0
        timerJob = serviceScope.launch {
            while (isActive) {
                if (!isPaused) {
                    val elapsed = accumulatedElapsedMs + (SystemClock.elapsedRealtime() - startedAtRealtimeMs)
                    val mutedNow = CaptureStateHolder.state.value.isMicMutedQuick
                    var normLevel = 0f
                    var dbVal = -60f
                    var sigStatus = SignalStatus.OFF
                    if (isMicEnabled && !mutedNow) {
                        val amp = runCatching { mediaRecorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                        if (amp > 1) {
                            dbVal = (20.0 * log10(amp / 32767.0)).toFloat()
                            normLevel = ((dbVal + 60f) / 60f).coerceIn(0f, 1f)
                        }
                        smoothedPeak = if (normLevel > smoothedPeak) normLevel else smoothedPeak * 0.90f
                        sigStatus = when {
                            normLevel >= 0.93f -> SignalStatus.CLIPPING
                            normLevel >= 0.14f -> SignalStatus.ACTIVE
                            else -> SignalStatus.SILENCE
                        }
                    } else {
                        smoothedPeak = 0f
                    }
                    CaptureStateHolder.update {
                        it.copy(
                            elapsedMs = elapsed,
                            micDbNormalized = normLevel,
                            micLeftNormalized = normLevel,
                            micRightNormalized = normLevel,
                            micPeakNormalized = smoothedPeak,
                            micPeakLeftNormalized = smoothedPeak,
                            micPeakRightNormalized = smoothedPeak,
                            micDbValue = dbVal,
                            signalStatus = sigStatus
                        )
                    }
                    if (tickCount % 8 == 0) {
                        val title = if (isReplayMode) {
                            getString(R.string.notification_replay_title)
                        } else {
                            getString(R.string.notification_recording_title)
                        }
                        updateNotification(title, "$activeSceneName • ${formatTimecode(elapsed)}")
                    }
                }
                tickCount++
                delay(125L)
            }
        }
    }

    private fun stopAndFinalize(isReplayClip: Boolean = false, message: String? = null) {
        if (mediaProjection == null && mediaRecorder == null) {
            stopSelf()
            return
        }
        timerJob?.cancel()
        timerJob = null

        val finalElapsedMs = if (isPaused) {
            accumulatedElapsedMs
        } else {
            (accumulatedElapsedMs + (SystemClock.elapsedRealtime() - startedAtRealtimeMs)).coerceAtLeast(0L)
        }
        val savedUri = outputUri
        val savedTitle = currentTitle
        val savedWidth = targetWidth
        val savedHeight = targetHeight
        val savedFps = targetFps
        val savedBitrate = targetBitrateMbps * 1000
        val savedEncoder = targetEncoder
        val savedScene = activeSceneName

        releaseResources(deletePending = false)

        if (savedUri != null) {
            serviceScope.launch(Dispatchers.IO) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Video.Media.IS_PENDING, 0)
                    }
                    runCatching { contentResolver.update(savedUri, values, null, null) }
                }

                val sizeBytes = runCatching {
                    contentResolver.openAssetFileDescriptor(savedUri, "r")?.use { it.length } ?: 0L
                }.getOrDefault(0L).coerceAtLeast(0L)

                if (sizeBytes > 0L) {
                    val repo = (application as DualScreenApp).container.studioRepository
                    repo.saveRecording(
                        RecordingEntity(
                            title = savedTitle,
                            mediaUri = savedUri.toString(),
                            durationMs = finalElapsedMs,
                            fileSizeBytes = sizeBytes,
                            width = savedWidth,
                            height = savedHeight,
                            fps = savedFps,
                            bitrateKbps = savedBitrate,
                            encoder = savedEncoder,
                            sceneName = savedScene,
                            isReplayClip = isReplayClip
                        )
                    )
                }

                val infoMsg = message ?: "Saved $savedTitle.mp4 to Movies/DualScreen"
                CaptureStateHolder.resetToIdle(savedMessage = infoMsg)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        } else {
            CaptureStateHolder.resetToIdle(savedMessage = message)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun releaseResources(deletePending: Boolean) {
        val recorder = mediaRecorder
        mediaRecorder = null
        if (recorder != null) {
            runCatching { recorder.stop() }
            runCatching { recorder.reset() }
            runCatching { recorder.release() }
        }

        virtualDisplay?.release()
        virtualDisplay = null

        mediaProjection?.unregisterCallback(projectionCallback)
        mediaProjection?.stop()
        mediaProjection = null

        runCatching { outputPfd?.close() }
        outputPfd = null

        if (didApplyMicMute || isMicEnabled) {
            runCatching { audioManager.isMicrophoneMute = false }
            didApplyMicMute = false
        }

        if (deletePending) {
            outputUri?.let { uri -> runCatching { contentResolver.delete(uri, null, null) } }
        }
        outputUri = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            101,
            Intent(this, DualScreenCaptureService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_dualscreen)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(
                0,
                getString(R.string.action_stop_recording),
                stopIntent
            )

        if (!isReplayMode) {
            val pauseIntent = PendingIntent.getService(
                this,
                102,
                Intent(this, DualScreenCaptureService::class.java).apply { action = ACTION_PAUSE_RESUME },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                if (isPaused) getString(R.string.action_resume) else getString(R.string.action_pause),
                pauseIntent
            )
        } else {
            val saveIntent = PendingIntent.getService(
                this,
                103,
                Intent(this, DualScreenCaptureService::class.java).apply { action = ACTION_SAVE_REPLAY },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                getString(R.string.action_save_replay),
                saveIntent
            )
        }

        if (isMicEnabled) {
            val isMuted = CaptureStateHolder.state.value.isMicMutedQuick
            val muteIntent = PendingIntent.getService(
                this,
                104,
                Intent(this, DualScreenCaptureService::class.java).apply { action = ACTION_TOGGLE_MIC_MUTE },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                if (isMuted) R.drawable.ic_widget_mic_off else R.drawable.ic_widget_mic_on,
                if (isMuted) getString(R.string.action_unmute_mic) else getString(R.string.action_mute_mic),
                muteIntent
            )
        }

        return builder.build()
    }

    private fun updateNotification(title: String, text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(title, text))
    }

    override fun onDestroy() {
        timerJob?.cancel()
        releaseResources(deletePending = false)
        serviceScope.cancel()
        super.onDestroy()
    }

    // Utility helper for quick one-shot formatting
    object Helpers {
        fun formatFileSize(bytes: Long): String {
            return when {
                bytes >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", bytes / 1_073_741_824.0)
                bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
                bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
                else -> "$bytes B"
            }
        }
    }
}
