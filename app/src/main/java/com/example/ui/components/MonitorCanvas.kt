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
import androidx.compose.ui.graphics.graphicsLayer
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
    onSelectSource: (Long?) -> Unit = {},
    onDragSource: (SourceEntity, Float, Float) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val isLiveBadge = isLiveRecording && (label == "LIVE" || label == "PROGRAM")
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(StudioVoid)
            .border(
                width = if (isLiveBadge) 2.dp else 1.dp,
                color = if (isLiveBadge) TallyRed else accentColor.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        // Slim broadcast monitor header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isLiveBadge) TallyRed else accentColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MonoMetricStyle.copy(fontWeight = FontWeight.Bold),
                    color = if (isLiveBadge) TallyRed else accentColor
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = scene?.name ?: "No Scene",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${sources.count { it.isVisible }} layers",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 16:9 Compositor Stage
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

                val visibleSources = currentSources.filter { it.isVisible }.sortedBy { it.zOrder }
                if (scene == null) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Empty Canvas",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap + New in Scenes to add your first scene",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            textAlign = TextAlign.Center
                        )
                    }
                } else if (visibleSources.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Empty Scene",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap + Add Layer to place your screen, camera, or text",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    visibleSources.forEach { source ->
                        val isSelected = interactive && selectedSourceId == source.id
                        val sourceW = (source.widthFraction * source.scale).coerceIn(0.10f, 1.0f)
                        val sourceH = (source.heightFraction * source.scale).coerceIn(0.06f, 1.0f)
                        val xPx = (source.xFraction * stageW).roundToInt()
                        val yPx = (source.yFraction * stageH).roundToInt()

                        var dragOffsetX by remember(source.id, source.xFraction) { mutableStateOf(0f) }
                        var dragOffsetY by remember(source.id, source.yFraction) { mutableStateOf(0f) }

                        val borderModifier = when {
                            isSelected -> Modifier.border(2.dp, TallyCyan, RoundedCornerShape(source.cornerRadiusDp.dp))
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
                                            .clickable { onSelectSource(source.id) }
                                            .pointerInput(source.id, source.isLocked) {
                                                if (!source.isLocked) {
                                                    detectDragGestures(
                                                        onDragStart = { onSelectSource(source.id) },
                                                        onDragEnd = {
                                                            val nextX = ((xPx + dragOffsetX) / stageW).coerceIn(0f, 1f - sourceW)
                                                            val nextY = ((yPx + dragOffsetY) / stageH).coerceIn(0f, 1f - sourceH)
                                                            dragOffsetX = 0f
                                                            dragOffsetY = 0f
                                                            onDragSource(source, nextX, nextY)
                                                        },
                                                        onDragCancel = {
                                                            dragOffsetX = 0f
                                                            dragOffsetY = 0f
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            change.consume()
                                                            dragOffsetX += dragAmount.x
                                                            dragOffsetY += dragAmount.y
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
                                enableLiveCamera = interactive && label != "PROGRAM" || (!interactive && label == "PROGRAM")
                            )

                            if (isSelected) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .background(TallyCyan)
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = source.name,
                                        style = MonoMetricStyle.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                                        color = StudioVoid,
                                        maxLines = 1
                                    )
                                    if (source.isLocked) {
                                        Spacer(Modifier.width(2.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Locked",
                                            tint = StudioVoid,
                                            modifier = Modifier.size(9.dp)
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
}

@Composable
private fun SourceLayerRenderer(
    source: SourceEntity,
    micLevelNormalized: Float,
    cameraPermissionGranted: Boolean,
    enableLiveCamera: Boolean
) {
    val type = runCatching { SourceType.valueOf(source.type) }.getOrDefault(SourceType.COLOR)
    val previewPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_studio_backdrop) else null

    val contrastFilter = remember(source.contrast, source.brightness, source.chromaKeyEnabled) {
        if (source.contrast == 1f && source.brightness == 0f && !source.chromaKeyEnabled) {
            null
        } else {
            val c = source.contrast.coerceIn(0.4f, 2f)
            val b = (source.brightness * 120f)
            val greenAtten = if (source.chromaKeyEnabled) 0.35f else c
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, b,
                        0f, greenAtten, 0f, 0f, b,
                        0f, 0f, c, 0f, b,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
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
                        text = "Display Capture Feed",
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
