package com.example.ui.components

import android.graphics.SurfaceTexture
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward5
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay5
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.capture.DualScreenCaptureService
import com.example.data.RecordingEntity
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyRed
import com.example.ui.theme.TextOnAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

private val PLAYBACK_SPEEDS = listOf(1.0f, 1.25f, 1.5f, 2.0f, 0.5f)

@Composable
fun VideoPreviewDialog(
    recording: RecordingEntity,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit
) {
    val context = LocalContext.current

    var playerRef by remember { mutableStateOf<MediaPlayer?>(null) }
    var activeSurface by remember { mutableStateOf<Surface?>(null) }
    val latestPlayer by rememberUpdatedState(playerRef)

    var reloadToken by remember { mutableIntStateOf(0) }
    var isPrepared by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var isCompleted by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }

    var videoWidth by remember(recording.id) {
        mutableIntStateOf(recording.width.takeIf { it > 0 } ?: 16)
    }
    var videoHeight by remember(recording.id) {
        mutableIntStateOf(recording.height.takeIf { it > 0 } ?: 9)
    }

    var durationMs by remember(recording.id) {
        mutableLongStateOf(recording.durationMs.coerceAtLeast(1L))
    }
    var currentPositionMs by remember(recording.id) { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var hudVisible by remember { mutableStateOf(true) }

    val seekToPosition: (Long) -> Unit = { targetMs ->
        val mp = playerRef
        if (mp != null && isPrepared) {
            val clamped = targetMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    mp.seekTo(clamped, MediaPlayer.SEEK_CLOSEST)
                } else {
                    mp.seekTo(clamped.toInt())
                }
            }
            currentPositionMs = clamped
            isCompleted = false
        }
    }

    val togglePlayPause: () -> Unit = {
        val mp = playerRef
        if (mp != null && isPrepared) {
            if (isPlaying) {
                runCatching { mp.pause() }
                isPlaying = false
                hudVisible = true
            } else {
                if (isCompleted) {
                    seekToPosition(0L)
                }
                runCatching {
                    mp.start()
                    applyPlaybackSpeed(mp, playbackSpeed, keepPaused = false)
                }
                isPlaying = true
                isCompleted = false
            }
        }
    }

    val seekRelative: (Long) -> Unit = { deltaMs ->
        val basePos = if (isScrubbing) scrubPositionMs else currentPositionMs
        seekToPosition(basePos + deltaMs)
        hudVisible = true
    }

    val toggleMute: () -> Unit = {
        val nextMuted = !isMuted
        isMuted = nextMuted
        val vol = if (nextMuted) 0f else 1f
        runCatching { playerRef?.setVolume(vol, vol) }
        hudVisible = true
    }

    val cycleSpeed: () -> Unit = {
        val nextIdx = (PLAYBACK_SPEEDS.indexOfFirst { it == playbackSpeed } + 1) % PLAYBACK_SPEEDS.size
        val nextSpeed = PLAYBACK_SPEEDS[nextIdx]
        playbackSpeed = nextSpeed
        playerRef?.let { mp ->
            if (isPrepared) {
                applyPlaybackSpeed(mp, nextSpeed, keepPaused = !isPlaying)
            }
        }
        hudVisible = true
    }

    DisposableEffect(Unit) {
        onDispose {
            activeSurface?.release()
            activeSurface = null
        }
    }

    DisposableEffect(recording.mediaUri, reloadToken) {
        isPrepared = false
        isPlaying = false
        isCompleted = false
        hasError = false
        currentPositionMs = 0L

        val mp = MediaPlayer()
        playerRef = mp

        runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build()
            )
            activeSurface?.let { surf ->
                if (surf.isValid) mp.setSurface(surf)
            }
            mp.setOnVideoSizeChangedListener { _, width, height ->
                if (width > 0 && height > 0) {
                    videoWidth = width
                    videoHeight = height
                }
            }
            mp.setOnPreparedListener { preparedPlayer ->
                isPrepared = true
                hasError = false
                val reportedDuration = preparedPlayer.duration.toLong()
                if (reportedDuration > 0L) {
                    durationMs = reportedDuration
                }
                val vol = if (isMuted) 0f else 1f
                runCatching { preparedPlayer.setVolume(vol, vol) }
                runCatching {
                    preparedPlayer.start()
                    applyPlaybackSpeed(preparedPlayer, playbackSpeed, keepPaused = false)
                }
                isPlaying = true
                isCompleted = false
            }
            mp.setOnCompletionListener {
                isPlaying = false
                isCompleted = true
                currentPositionMs = durationMs
                hudVisible = true
            }
            mp.setOnErrorListener { _, _, _ ->
                isPlaying = false
                isPrepared = false
                hasError = true
                hudVisible = true
                true
            }
            mp.setDataSource(context, Uri.parse(recording.mediaUri))
            mp.prepareAsync()
        }.onFailure {
            hasError = true
            isPrepared = false
            isPlaying = false
        }

        onDispose {
            playerRef = null
            runCatching {
                mp.setOnPreparedListener(null)
                mp.setOnCompletionListener(null)
                mp.setOnErrorListener(null)
                mp.setOnVideoSizeChangedListener(null)
                mp.setSurface(null)
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
    }

    LaunchedEffect(activeSurface, playerRef) {
        val mp = playerRef
        val surf = activeSurface
        if (mp != null && surf != null && surf.isValid) {
            runCatching { mp.setSurface(surf) }
        }
    }

    LaunchedEffect(isPlaying, isPrepared, reloadToken) {
        while (isPlaying && isPrepared) {
            if (!isScrubbing) {
                val pos = runCatching { playerRef?.currentPosition?.toLong() }.getOrNull()
                if (pos != null && pos >= 0L) {
                    currentPositionMs = pos.coerceAtMost(durationMs)
                }
            }
            delay(120L)
        }
    }

    LaunchedEffect(hudVisible, isPlaying, isScrubbing, hasError, isCompleted) {
        if (hudVisible && isPlaying && !isScrubbing && !hasError && !isCompleted) {
            delay(3500L)
            hudVisible = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)

        val videoAspect = (videoWidth.toFloat() / videoHeight.toFloat()).coerceIn(0.35f, 2.6f)
        val displayedPositionMs = if (isScrubbing) scrubPositionMs else currentPositionMs
        val controlsShown = hudVisible || !isPlaying || !isPrepared || hasError || isCompleted

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioVoid)
                .testTag("video_preview_dialog")
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    hudVisible = !hudVisible
                }
        ) {
            // Centered Aspect-Locked Video Surface (fits both portrait & landscape recordings)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
                contentAlignment = Alignment.Center
            ) {
                val containerAspect = if (maxHeight > 0.dp) maxWidth / maxHeight else 1f
                val videoModifier = if (videoAspect >= containerAspect) {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(videoAspect)
                } else {
                    Modifier
                        .fillMaxHeight()
                        .aspectRatio(videoAspect, matchHeightConstraintsFirst = true)
                }

                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            isOpaque = false
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(
                                    surfaceTexture: SurfaceTexture,
                                    width: Int,
                                    height: Int
                                ) {
                                    activeSurface?.release()
                                    val surf = Surface(surfaceTexture)
                                    activeSurface = surf
                                    runCatching { latestPlayer?.setSurface(surf) }
                                }

                                override fun onSurfaceTextureSizeChanged(
                                    surfaceTexture: SurfaceTexture,
                                    width: Int,
                                    height: Int
                                ) = Unit

                                override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                                    runCatching { latestPlayer?.setSurface(null) }
                                    activeSurface?.release()
                                    activeSurface = null
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
                            }
                        }
                    },
                    modifier = videoModifier
                )

                // Loading Indicator while preparing MediaPlayer
                if (!isPrepared && !hasError) {
                    CircularProgressIndicator(
                        color = TallyCyan,
                        modifier = Modifier.size(44.dp)
                    )
                }

                // Error fallback state
                if (hasError) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = StudioSurface.copy(alpha = 0.96f),
                        modifier = Modifier
                            .padding(24.dp)
                            .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Playback error",
                                tint = TallyRed,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Unable to preview video",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "The clip may have moved or uses an unsupported codec.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { reloadToken++ },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                                Button(
                                    onClick = onOpenExternal,
                                    colors = ButtonDefaults.buttonColors(containerColor = TallyCyan, contentColor = TextOnAccent),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open External")
                                }
                            }
                        }
                    }
                }

                // Center Quick Play / Replay badge when paused or finished
                if (isPrepared && !hasError && (!isPlaying || isCompleted)) {
                    Surface(
                        onClick = togglePlayPause,
                        shape = CircleShape,
                        color = StudioVoid.copy(alpha = 0.72f),
                        modifier = Modifier
                            .size(68.dp)
                            .border(1.5.dp, TallyCyan, CircleShape)
                            .testTag("player_center_play_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isCompleted) Icons.Rounded.Replay else Icons.Rounded.PlayArrow,
                                contentDescription = if (isCompleted) "Replay video" else "Play video",
                                tint = TallyCyan,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }
            }

            // OBS Transport HUD Overlay
            AnimatedVisibility(
                visible = controlsShown,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    // Top Bar with title, metadata, external open, share, close
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xDD06070A), Color.Transparent)
                                )
                            )
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("player_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close player",
                                tint = TextPrimary
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = recording.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${videoWidth}×${videoHeight} • ${recording.fps}fps • ${DualScreenCaptureService.Helpers.formatFileSize(recording.fileSizeBytes)} • ${recording.sceneName}",
                                style = MonoMetricStyle,
                                color = TallyCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = onShare,
                            modifier = Modifier.testTag("player_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share recording",
                                tint = TextPrimary
                            )
                        }

                        IconButton(
                            onClick = onOpenExternal,
                            modifier = Modifier.testTag("player_open_external_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open in external video player",
                                tint = TextPrimary
                            )
                        }
                    }

                    // Bottom Scrubber & Playback Transport Deck
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color(0xEA06070A))
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        // Timeline Seek Bar
                        val safeDuration = durationMs.coerceAtLeast(1L).toFloat()
                        Slider(
                            value = displayedPositionMs.coerceIn(0L, durationMs).toFloat(),
                            onValueChange = { value ->
                                isScrubbing = true
                                scrubPositionMs = value.toLong()
                                hudVisible = true
                            },
                            onValueChangeFinished = {
                                seekToPosition(scrubPositionMs)
                                isScrubbing = false
                            },
                            valueRange = 0f..safeDuration,
                            enabled = isPrepared && !hasError,
                            colors = SliderDefaults.colors(
                                thumbColor = TallyCyan,
                                activeTrackColor = TallyCyan,
                                inactiveTrackColor = StudioSurfaceElevated
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("player_seek_slider")
                        )

                        // Timecode Readout
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DualScreenCaptureService.formatTimecode(displayedPositionMs),
                                style = MonoMetricStyle,
                                color = TextPrimary
                            )
                            Text(
                                text = DualScreenCaptureService.formatTimecode(durationMs),
                                style = MonoMetricStyle,
                                color = TextSecondary
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        // Transport Buttons Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Mute / Unmute Audio
                            IconButton(
                                onClick = toggleMute,
                                modifier = Modifier.testTag("player_mute_button")
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute video audio" else "Mute video audio",
                                    tint = if (isMuted) TallyRed else TextPrimary
                                )
                            }

                            // Rewind 5s
                            IconButton(
                                onClick = { seekRelative(-5_000L) },
                                enabled = isPrepared && !hasError,
                                modifier = Modifier.testTag("player_rewind_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay5,
                                    contentDescription = "Rewind 5 seconds",
                                    tint = TextPrimary
                                )
                            }

                            // Primary Play / Pause / Replay Pill
                            Button(
                                onClick = togglePlayPause,
                                enabled = isPrepared && !hasError,
                                shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TallyCyan,
                                    contentColor = TextOnAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("player_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = when {
                                        isCompleted -> Icons.Rounded.Replay
                                        isPlaying -> Icons.Rounded.Pause
                                        else -> Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = when {
                                        isCompleted -> "Replay"
                                        isPlaying -> "Pause"
                                        else -> "Play"
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isCompleted -> "Replay"
                                        isPlaying -> "Pause"
                                        else -> "Play"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Forward 5s
                            IconButton(
                                onClick = { seekRelative(5_000L) },
                                enabled = isPrepared && !hasError,
                                modifier = Modifier.testTag("player_forward_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Forward5,
                                    contentDescription = "Forward 5 seconds",
                                    tint = TextPrimary
                                )
                            }

                            // Playback Speed Cycle Chip (min 48dp touch target)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StudioSurfaceElevated,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(1.dp, StudioBorder, RoundedCornerShape(10.dp))
                                    .clickable(onClick = cycleSpeed)
                                    .testTag("player_speed_button")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = formatSpeedLabel(playbackSpeed),
                                        style = MonoMetricStyle,
                                        color = if (playbackSpeed != 1.0f) TallyCyan else TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun applyPlaybackSpeed(
    mp: MediaPlayer,
    speed: Float,
    keepPaused: Boolean
) {
    runCatching {
        val params = mp.playbackParams
        params.speed = speed
        mp.playbackParams = params
        if (keepPaused && mp.isPlaying) {
            mp.pause()
        }
    }
}

private fun formatSpeedLabel(speed: Float): String = when (speed) {
    1.0f -> "1x"
    1.25f -> "1.25x"
    1.5f -> "1.5x"
    2.0f -> "2x"
    0.5f -> "0.5x"
    else -> "${speed}x"
}
