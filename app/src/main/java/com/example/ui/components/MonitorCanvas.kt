package com.example.ui.components

import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SceneEntity
import com.example.data.SourceEntity
import com.example.data.SourceType
import com.example.data.TransitionType
import com.example.plugins.VideoLutPreset
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.ProgramGreen
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyAmber
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyEmerald
import com.example.ui.theme.TallyRed
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

fun parseHexColor(hex: String, fallback: Color = StudioSurface): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

@Composable
fun BroadcastMonitor(
    label: String,
    accentColor: Color,
    scene: SceneEntity?,
    sources: List<SourceEntity>,
    isLiveRecording: Boolean,
    micLevelNormalized: Float,
    cameraPermissionGranted: Boolean,
    selectedSourceId: Long?,
    interactive: Boolean,
    transitionType: TransitionType,
    transitionDurationMs: Int,
    videoLutPreset: VideoLutPreset = VideoLutPreset.NATURAL,
    vignetteStrength: Float = 0f,
    onSelectSource: (Long?) -> Unit = {},
    onDragSource: (SourceEntity, Float, Float) -> Unit = { _, _, _ -> },
    onResizeSource: (SourceEntity, Float, Float) -> Unit = { _, _, _ -> },
    onScaleSource: (SourceEntity, Float) -> Unit = { _, _ -> },
    onSecondaryClickSource: (SourceEntity) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isLiveBadge = isLiveRecording && (label == "LIVE" || label == "PROGRAM")
    var snapCenterX by remember { mutableStateOf(false) }
    var snapCenterY by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(StudioVoid)
            .border(
                width = if (isLiveBadge) 2.dp else 1.dp,
                color = if (isLiveBadge) TallyRed else accentColor.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp)
            )
    ) {
        // OBS Monitor Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isLiveBadge) TallyRed else accentColor)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MonoMetricStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = if (isLiveBadge) TallyRed else accentColor
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = scene?.name ?: "Direct Mobile",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (videoLutPreset != VideoLutPreset.NATURAL) {
                    Text(
                        text = videoLutPreset.displayName,
                        style = MonoMetricStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                        color = TallyCyan
                    )
                }
                Text(
                    text = if (sources.isEmpty()) "DIRECT" else "${sources.count { it.isVisible }} src",
                    style = MonoMetricStyle.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 16:9 OBS Stage
        val contentKey = "${scene?.id}_${scene?.name}"
        AnimatedContent(
            targetState = Pair(contentKey, sources),
            transitionSpec = {
                val dur = transitionDurationMs.coerceIn(80, 1200)
                when (transitionType) {
                    TransitionType.CUT -> fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    TransitionType.FADE -> fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
                    TransitionType.SLIDE -> slideInHorizontally(tween(dur)) { it } togetherWith
                        slideOutHorizontally(tween(dur)) { -it }
                    TransitionType.ZOOM -> (fadeIn(tween(dur)) + scaleIn(tween(dur), 0.85f)) togetherWith
                        (fadeOut(tween(dur)) + scaleOut(tween(dur), 1.1f))
                }
            },
            label = "scene_transition",
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(StudioVoid)
                .clickable(enabled = interactive) { onSelectSource(null) }
        ) { (_, currentSources) ->
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val stageW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val stageH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_studio_backdrop) else null
                val stageLutFilter = remember(videoLutPreset) {
                    buildLutColorFilter(videoLutPreset, contrast = 1f, brightness = 0f, chromaKey = false)
                }

                val visibleSources = currentSources.filter { it.isVisible }.sortedBy { it.zOrder }
                if (scene == null || visibleSources.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            model = R.drawable.img_studio_backdrop,
                            contentDescription = "Direct mobile screen capture preview",
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            colorFilter = stageLutFilter,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0x5506070A), Color(0xAA06070A))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xBB0C0E14))
                                    .border(1.dp, TallyCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ScreenShare,
                                    contentDescription = null,
                                    tint = TallyCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (scene == null) "Direct Mobile Capture" else "${scene.name} • Screen Ready",
                                    style = MonoMetricStyle.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFFF1F5F9)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Ready to record full screen, or layer Facecam, Text & Plugin Overlays in Sources.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    visibleSources.forEach { source ->
                        val isSelected = interactive && selectedSourceId == source.id
                        var dragOffsetX by remember(source.id, source.xFraction) { mutableFloatStateOf(0f) }
                        var dragOffsetY by remember(source.id, source.yFraction) { mutableFloatStateOf(0f) }
                        var resizeDeltaW by remember(source.id, source.widthFraction) { mutableFloatStateOf(0f) }
                        var resizeDeltaH by remember(source.id, source.heightFraction) { mutableFloatStateOf(0f) }
                        var isHovered by remember(source.id) { mutableStateOf(false) }

                        val sourceW = ((source.widthFraction * source.scale) + (resizeDeltaW / stageW)).coerceIn(0.08f, 1.0f)
                        val sourceH = ((source.heightFraction * source.scale) + (resizeDeltaH / stageH)).coerceIn(0.05f, 1.0f)
                        val xPx = (source.xFraction * stageW).roundToInt()
                        val yPx = (source.yFraction * stageH).roundToInt()

                        val obsSelectionColor = TallyRed
                        val borderModifier = when {
                            isSelected -> Modifier.border(2.dp, obsSelectionColor, RoundedCornerShape(source.cornerRadiusDp.dp))
                            isHovered -> Modifier.border(1.5.dp, TallyCyan.copy(alpha = 0.75f), RoundedCornerShape(source.cornerRadiusDp.dp))
                            source.borderWidthDp > 0f -> Modifier.border(
                                source.borderWidthDp.dp,
                                parseHexColor(source.borderHex, TallyCyan),
                                RoundedCornerShape(source.cornerRadiusDp.dp)
                            )
                            else -> Modifier
                        }

                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        x = (xPx + dragOffsetX).roundToInt(),
                                        y = (yPx + dragOffsetY).roundToInt()
                                    )
                                }
                                .fillMaxWidth(sourceW)
                                .height(maxHeight * sourceH)
                                .alpha(source.opacity.coerceIn(0.05f, 1f))
                                .clip(RoundedCornerShape(source.cornerRadiusDp.dp))
                                .then(borderModifier)
                                .then(
                                    if (interactive) {
                                        Modifier
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .clickable { onSelectSource(source.id) }
                                            .pointerInput(source.id, source.isLocked, source.scale) {
                                                awaitPointerEventScope {
                                                    while (true) {
                                                        val event = awaitPointerEvent()
                                                        when (event.type) {
                                                            PointerEventType.Enter -> isHovered = true
                                                            PointerEventType.Exit -> isHovered = false
                                                            PointerEventType.Press -> {
                                                                if (event.buttons.isSecondaryPressed) {
                                                                    onSelectSource(source.id)
                                                                    onSecondaryClickSource(source)
                                                                    event.changes.forEach { it.consume() }
                                                                }
                                                            }
                                                            PointerEventType.Scroll -> {
                                                                if (!source.isLocked) {
                                                                    val scrollY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                                                    if (scrollY != 0f) {
                                                                        val nextScale = (source.scale - scrollY * 0.08f).coerceIn(0.25f, 1.8f)
                                                                        onSelectSource(source.id)
                                                                        onScaleSource(source, nextScale)
                                                                        event.changes.forEach { it.consume() }
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            .pointerInput(source.id, source.isLocked, sourceW, sourceH) {
                                                if (!source.isLocked) {
                                                    detectDragGestures(
                                                        onDragStart = { onSelectSource(source.id) },
                                                        onDragEnd = {
                                                            var nextX = ((xPx + dragOffsetX) / stageW).coerceIn(0f, 1f - sourceW)
                                                            var nextY = ((yPx + dragOffsetY) / stageH).coerceIn(0f, 1f - sourceH)
                                                            // OBS magnetic center & edge snapping (2.5% threshold)
                                                            val centerTargetX = (1f - sourceW) * 0.5f
                                                            val centerTargetY = (1f - sourceH) * 0.5f
                                                            if (abs(nextX - centerTargetX) < 0.025f) nextX = centerTargetX
                                                            else if (nextX < 0.02f) nextX = 0f
                                                            else if (abs(nextX - (1f - sourceW)) < 0.02f) nextX = 1f - sourceW

                                                            if (abs(nextY - centerTargetY) < 0.025f) nextY = centerTargetY
                                                            else if (nextY < 0.02f) nextY = 0f
                                                            else if (abs(nextY - (1f - sourceH)) < 0.02f) nextY = 1f - sourceH

                                                            dragOffsetX = 0f
                                                            dragOffsetY = 0f
                                                            snapCenterX = false
                                                            snapCenterY = false
                                                            onDragSource(source, nextX, nextY)
                                                        },
                                                        onDragCancel = {
                                                            dragOffsetX = 0f
                                                            dragOffsetY = 0f
                                                            snapCenterX = false
                                                            snapCenterY = false
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragOffsetX += dragAmount.x
                                                            dragOffsetY += dragAmount.y
                                                            val curX = ((xPx + dragOffsetX) / stageW)
                                                            val curY = ((yPx + dragOffsetY) / stageH)
                                                            snapCenterX = abs(curX - (1f - sourceW) * 0.5f) < 0.025f
                                                            snapCenterY = abs(curY - (1f - sourceH) * 0.5f) < 0.025f
                                                        }
                                                    )
                                                }
                                            }
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            SourceLayerRenderer(
                                source = source,
                                micLevelNormalized = micLevelNormalized,
                                cameraPermissionGranted = cameraPermissionGranted,
                                enableLiveCamera = (interactive && label != "PROGRAM") || (!interactive && label == "PROGRAM") || label == "PROGRAM",
                                videoLutPreset = videoLutPreset
                            )

                            if (isSelected) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .background(obsSelectionColor)
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = source.name,
                                        style = MonoMetricStyle.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                    if (source.isLocked) {
                                        Spacer(Modifier.width(2.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Locked",
                                            tint = Color.White,
                                            modifier = Modifier.size(9.dp)
                                        )
                                    }
                                }

                                if (!source.isLocked) {
                                    // OBS Red Corner Resize Handle (Bottom-Right)
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(16.dp)
                                            .background(obsSelectionColor, RoundedCornerShape(topStart = 4.dp))
                                            .border(1.dp, Color.White, RoundedCornerShape(topStart = 4.dp))
                                            .pointerInput(source.id, source.scale) {
                                                detectDragGestures(
                                                    onDragEnd = {
                                                        val newEffW = ((source.widthFraction * source.scale) + (resizeDeltaW / stageW)).coerceIn(0.08f, 1f - source.xFraction)
                                                        val newEffH = ((source.heightFraction * source.scale) + (resizeDeltaH / stageH)).coerceIn(0.05f, 1f - source.yFraction)
                                                        resizeDeltaW = 0f
                                                        resizeDeltaH = 0f
                                                        val baseScale = source.scale.coerceAtLeast(0.1f)
                                                        onResizeSource(source, (newEffW / baseScale).coerceIn(0.08f, 1f), (newEffH / baseScale).coerceIn(0.05f, 1f))
                                                    },
                                                    onDragCancel = {
                                                        resizeDeltaW = 0f
                                                        resizeDeltaH = 0f
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        resizeDeltaW += dragAmount.x
                                                        resizeDeltaH += dragAmount.y
                                                    }
                                                )
                                            }
                                    )
                                }
                            }
                        }
                    }

                    // OBS Center Snap Guide Crosshairs while dragging
                    if (snapCenterX || snapCenterY) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            if (snapCenterX) {
                                drawLine(
                                    color = TallyCyan.copy(alpha = 0.85f),
                                    start = Offset(size.width * 0.5f, 0f),
                                    end = Offset(size.width * 0.5f, size.height),
                                    strokeWidth = 1.5.dp.toPx(),
                                    pathEffect = dash
                                )
                            }
                            if (snapCenterY) {
                                drawLine(
                                    color = TallyCyan.copy(alpha = 0.85f),
                                    start = Offset(0f, size.height * 0.5f),
                                    end = Offset(size.width, size.height * 0.5f),
                                    strokeWidth = 1.5.dp.toPx(),
                                    pathEffect = dash
                                )
                            }
                        }
                    }
                }

                // Live Cinema Vignette Plugin preview overlay
                if (vignetteStrength > 0.01f) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val edgeAlpha = (vignetteStrength * 1.1f).coerceIn(0f, 0.85f)
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = edgeAlpha)),
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = maxOf(size.width, size.height) * 0.65f
                            )
                        )
                    }
                }
            }
        }
    }
}

private fun buildLutColorFilter(
    lut: VideoLutPreset,
    contrast: Float,
    brightness: Float,
    chromaKey: Boolean
): ColorFilter? {
    if (lut == VideoLutPreset.NATURAL && contrast == 1f && brightness == 0f && !chromaKey) {
        return null
    }
    val c = (contrast * lut.contrast).coerceIn(0.4f, 2.2f)
    val b = ((brightness + lut.brightness) * 120f)
    val w = lut.warmth * 90f
    val sat = lut.saturation.coerceIn(0f, 2f)
    val invSat = 1f - sat
    val rLum = 0.213f * invSat
    val gLum = 0.715f * invSat
    val bLum = 0.072f * invSat
    val greenScale = if (chromaKey) 0.35f else 1f
    val matrix = floatArrayOf(
        (rLum + sat) * c, gLum * c, bLum * c, 0f, b + w,
        rLum * c * greenScale, (gLum + sat) * c * greenScale, bLum * c * greenScale, 0f, b,
        rLum * c, gLum * c, (bLum + sat) * c, 0f, b - w,
        0f, 0f, 0f, 1f, 0f
    )
    return ColorFilter.colorMatrix(ColorMatrix(matrix))
}

@Composable
private fun SourceLayerRenderer(
    source: SourceEntity,
    micLevelNormalized: Float,
    cameraPermissionGranted: Boolean,
    enableLiveCamera: Boolean,
    videoLutPreset: VideoLutPreset
) {
    val type = runCatching { SourceType.valueOf(source.type) }.getOrDefault(SourceType.COLOR)
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_studio_backdrop) else null

    val contrastFilter = remember(source.contrast, source.brightness, source.chromaKeyEnabled, videoLutPreset) {
        buildLutColorFilter(
            lut = videoLutPreset,
            contrast = source.contrast,
            brightness = source.brightness,
            chromaKey = source.chromaKeyEnabled
        )
    }

    when (type) {
        SourceType.DISPLAY -> {
            Box(Modifier.fillMaxSize()) {
                AsyncImage(
                    model = R.drawable.img_studio_backdrop,
                    contentDescription = "Display capture backdrop",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    colorFilter = contrastFilter,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x44000000), Color(0x88000000))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xAA0C0E14))
                        .border(1.dp, StudioBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ScreenShare,
                        contentDescription = null,
                        tint = TallyCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Display Capture",
                        style = MonoMetricStyle,
                        color = Color(0xFFE2E8F0)
                    )
                }
            }
        }

        SourceType.CAMERA -> {
            if (cameraPermissionGranted && enableLiveCamera && !LocalInspectionMode.current) {
                CameraXPreviewTile(modifier = Modifier.fillMaxSize())
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1A2234), Color(0xFF0E131F))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = "Facecam source",
                            tint = TallyCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (cameraPermissionGranted) "CAM" else "TAP CAM",
                            style = MonoMetricStyle.copy(fontSize = 9.sp),
                            color = Color(0xFFCBD5E1)
                        )
                    }
                }
            }
        }

        SourceType.IMAGE -> {
            if (source.imageUri.isNotBlank()) {
                AsyncImage(
                    model = Uri.parse(source.imageUri),
                    contentDescription = source.name,
                    contentScale = ContentScale.Crop,
                    colorFilter = contrastFilter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(parseHexColor(source.tintHex, StudioSurface)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "IMAGE",
                        style = MonoMetricStyle,
                        color = Color(0xFF94A3B8)
                    )
                }
            }
        }

        SourceType.TEXT -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(parseHexColor(source.tintHex, Color(0xCC0C0E14)))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = source.textContent.ifBlank { source.name },
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = Color(0xFFF8FAFC),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        SourceType.COLOR -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                parseHexColor(source.tintHex, Color(0xFF151822)).copy(alpha = 0.95f),
                                StudioVoid
                            )
                        )
                    )
            )
        }

        SourceType.CLOCK -> {
            var timeStr by remember { mutableStateOf("") }
            LaunchedEffect(Unit) {
                val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)
                while (true) {
                    timeStr = fmt.format(Date())
                    delay(1000L)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(parseHexColor(source.tintHex, Color(0xCC0C0E14)))
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = timeStr.ifEmpty { "00:00:00" },
                    style = MonoMetricStyle.copy(fontWeight = FontWeight.Bold),
                    color = TallyCyan
                )
            }
        }

        SourceType.AUDIO_BAR -> {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA0C0E14))
                    .padding(4.dp)
            ) {
                val barCount = 14
                val gap = 3.dp.toPx()
                val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2f)
                val activeBars = (micLevelNormalized * barCount).roundToInt()
                for (i in 0 until barCount) {
                    val ratio = i.toFloat() / barCount
                    val color = when {
                        i >= activeBars -> Color(0xFF1E2433)
                        ratio > 0.80f -> TallyRed
                        ratio > 0.58f -> TallyAmber
                        else -> TallyEmerald
                    }
                    val hFrac = if (i < activeBars) 0.45f + (0.55f * ((i % 3 + 1) / 3f)) else 0.25f
                    val h = size.height * hFrac
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(i * (barW + gap), size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraXPreviewTile(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            runCatching {
                val provider = future.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                provider.unbindAll()
                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.bindToLifecycle(lifecycleOwner, selector, preview)
            }
        }
        future.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { future.get().unbindAll() }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier.graphicsLayer { scaleX = -1f }
    )
}
