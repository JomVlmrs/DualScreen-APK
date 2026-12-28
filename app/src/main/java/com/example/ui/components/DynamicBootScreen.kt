package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.capture.DeviceCapabilities
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyAmber
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyEmerald
import com.example.ui.theme.TallyRed
import com.example.ui.theme.TextOnAccent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class BootCheckItem(
    val icon: ImageVector,
    val label: String,
    val status: String,
    val accent: Color,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

/**
 * Enhanced DualScreen cold-launch open boot sequence featuring:
 * - Animated interlocking Dual-Lens Broadcast Aperture emblem + shockwave pulse
 * - Counter-rotating outer calibration ticks + drifting particle field
 * - Live pre-flight audio spectrum meter + stage-by-stage engine initialization ticker
 * - Interactive permission readiness checks (Mic, Overlay, Camera, Alerts) that pause
 *   auto-entry if the user taps to grant permissions directly on boot
 * - Tap anywhere or press Enter Studio to enter immediately
 */
@Composable
fun DynamicBootScreen(
    detectedMicCount: Int,
    micPermissionGranted: Boolean,
    cameraPermissionGranted: Boolean,
    notificationPermissionGranted: Boolean,
    connectedPeripheralsCount: Int,
    onRequestMicPermission: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onBootFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current

    val launchSeed = remember { System.currentTimeMillis() }
    val particles = remember(launchSeed) {
        val rng = Random(launchSeed)
        List(30) {
            Triple(
                rng.nextFloat(),
                rng.nextFloat(),
                1.5f + rng.nextFloat() * 2.8f
            )
        }
    }
    val initialRotationOffset = remember(launchSeed) { (launchSeed % 360L).toFloat() }

    val hardware = remember(context) { DeviceCapabilities.inspectDevice(context) }
    var overlayReady by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayReady = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val timeStamp = remember { SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()) }
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val taglines = when (hour) {
            in 5..11 -> listOf("Morning Broadcast Calibrated", "Studio Optics Online")
            in 12..17 -> listOf("Studio Optics Online", "YouTube Deck Armed")
            in 18..22 -> listOf("Night Optics Engaged", "Low-Glare Studio Ready")
            else -> listOf("Midnight Mode Calibrated", "Quiet Capture Ready")
        }
        taglines[(launchSeed % taglines.size).toInt()]
    }

    var autoBootPaused by remember { mutableStateOf(false) }

    val checks = remember(
        hardware,
        detectedMicCount,
        micPermissionGranted,
        cameraPermissionGranted,
        notificationPermissionGranted,
        overlayReady,
        connectedPeripheralsCount
    ) {
        listOf(
            BootCheckItem(
                icon = Icons.Rounded.Smartphone,
                label = "Display & GL",
                status = "${hardware.screenWidth}×${hardware.screenHeight} • ${hardware.refreshRateHz}Hz",
                accent = TallyCyan
            ),
            BootCheckItem(
                icon = Icons.Rounded.Memory,
                label = "Encoder",
                status = if (hardware.hasHardwareH264) {
                    if (hardware.isRedmiNote12_4G) "SD 685 HW H.264" else "HW H.264 Ready"
                } else {
                    "Software Codec"
                },
                accent = TallyEmerald
            ),
            BootCheckItem(
                icon = Icons.Rounded.GraphicEq,
                label = "Microphone",
                status = if (micPermissionGranted) {
                    "$detectedMicCount mic${if (detectedMicCount == 1) "" else "s"} ready"
                } else {
                    "Permission needed"
                },
                accent = if (micPermissionGranted && detectedMicCount > 0) TallyEmerald else TallyAmber,
                actionLabel = if (!micPermissionGranted) "Grant" else null,
                onAction = {
                    autoBootPaused = true
                    onRequestMicPermission()
                }
            ),
            BootCheckItem(
                icon = Icons.Rounded.PictureInPictureAlt,
                label = "Floating Pill",
                status = if (overlayReady) "Overlay ready" else "Overlay off",
                accent = if (overlayReady) TallyCyan else TallyAmber,
                actionLabel = if (!overlayReady) "Allow" else null,
                onAction = {
                    autoBootPaused = true
                    onRequestOverlayPermission()
                }
            ),
            BootCheckItem(
                icon = Icons.Rounded.CameraAlt,
                label = "Facecam",
                status = if (cameraPermissionGranted) "Camera ready" else "Optional",
                accent = if (cameraPermissionGranted) TallyEmerald else Color(0xFF94A3B8),
                actionLabel = if (!cameraPermissionGranted) "Grant" else null,
                onAction = {
                    autoBootPaused = true
                    onRequestCameraPermission()
                }
            ),
            BootCheckItem(
                icon = if (connectedPeripheralsCount > 0) Icons.Rounded.Keyboard else Icons.Rounded.NotificationsActive,
                label = if (connectedPeripheralsCount > 0) "Peripherals" else "Alerts",
                status = when {
                    connectedPeripheralsCount > 0 -> "$connectedPeripheralsCount HID bound"
                    notificationPermissionGranted -> "Status alerts on"
                    else -> "Enable alerts"
                },
                accent = if (connectedPeripheralsCount > 0 || notificationPermissionGranted) TallyCyan else TallyAmber,
                actionLabel = if (connectedPeripheralsCount == 0 && !notificationPermissionGranted) "Allow" else null,
                onAction = {
                    autoBootPaused = true
                    onRequestNotificationPermission()
                }
            )
        )
    }

    val stageLabels = remember {
        listOf(
            "1/4 Mounting OpenGL ES 2.0 Surface…",
            "2/4 Initializing Dual-Bus Audio Mixer…",
            "3/4 Verifying Permissions & Peripherals…",
            "4/4 Locking Studio Scene Graph…",
            "Studio Armed • Ready to Record"
        )
    }

    // Coordinated animation timeline
    val lensLock = remember { Animatable(0f) }
    val ringSweep = remember { Animatable(0f) }
    val bracketProgress = remember { Animatable(0f) }
    val shockwave = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val progress = remember { Animatable(0f) }
    val recordDotScale = remember { Animatable(0f) }
    var revealedChecks by remember { mutableIntStateOf(0) }
    var stageIndex by remember { mutableIntStateOf(0) }

    val ambientTransition = rememberInfiniteTransition(label = "boot_ambient")
    val radarAngle by ambientTransition.animateFloat(
        initialValue = initialRotationOffset,
        targetValue = initialRotationOffset + 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "radar_angle"
    )
    val counterRadarAngle by ambientTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(6400, easing = LinearEasing), RepeatMode.Restart),
        label = "counter_radar_angle"
    )
    val dotPulse by ambientTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(tween(620), RepeatMode.Reverse),
        label = "dot_pulse"
    )
    val drift by ambientTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart),
        label = "particle_drift"
    )
    val meterPhase by ambientTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "boot_meter_phase"
    )

    LaunchedEffect(Unit) {
        launch { bracketProgress.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
        launch {
            lensLock.animateTo(1f, tween(740, easing = FastOutSlowInEasing))
            runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            launch { shockwave.animateTo(1f, tween(650, easing = FastOutSlowInEasing)) }
            recordDotScale.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        }
        launch { ringSweep.animateTo(1f, tween(1350, easing = FastOutSlowInEasing)) }
        launch { progress.animateTo(1f, tween(2450, easing = FastOutSlowInEasing)) }

        delay(280L)
        titleAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))

        for (idx in 1..checks.size) {
            delay(185L)
            revealedChecks = idx
            stageIndex = ((idx * (stageLabels.size - 1)) / checks.size).coerceIn(0, stageLabels.lastIndex)
        }
        stageIndex = stageLabels.lastIndex

        delay(680L)
        if (!autoBootPaused) {
            onBootFinished()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF101C2C), Color(0xFF07090F), StudioVoid),
                    radius = 1280f
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                if (!autoBootPaused) {
                    onBootFinished()
                }
            }
            .testTag("boot_splash_overlay")
    ) {
        // Layer 1: Reticle grid, drifting ambient sparks & animated viewfinder corner brackets
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h * 0.34f

            val gridColor = Color(0xFF1E293B).copy(alpha = 0.26f)
            drawLine(gridColor, Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.dp.toPx())
            drawLine(gridColor, Offset(0f, cy), Offset(w, cy), strokeWidth = 1.dp.toPx())

            particles.forEachIndexed { idx, (fx, fy, radDp) ->
                val phase = (idx * 0.7f) + drift * 2f * PI.toFloat()
                val px = fx * w + cos(phase) * 14.dp.toPx()
                val py = fy * h + sin(phase * 0.8f) * 12.dp.toPx()
                val pColor = if (idx % 3 == 0) TallyCyan else if (idx % 3 == 1) TallyEmerald else Color.White
                drawCircle(
                    color = pColor.copy(alpha = 0.08f + (idx % 4) * 0.04f),
                    radius = radDp.dp.toPx(),
                    center = Offset(px, py)
                )
            }

            val inset = (54f - 30f * bracketProgress.value).dp.toPx()
            val len = 26.dp.toPx()
            val bStroke = 2.dp.toPx()
            val bColor = TallyCyan.copy(alpha = 0.35f + 0.45f * bracketProgress.value)
            drawLine(bColor, Offset(inset, inset), Offset(inset + len, inset), bStroke, StrokeCap.Round)
            drawLine(bColor, Offset(inset, inset), Offset(inset, inset + len), bStroke, StrokeCap.Round)
            drawLine(bColor, Offset(w - inset, inset), Offset(w - inset - len, inset), bStroke, StrokeCap.Round)
            drawLine(bColor, Offset(w - inset, inset), Offset(w - inset, inset + len), bStroke, StrokeCap.Round)
            drawLine(bColor, Offset(inset, h - inset), Offset(inset + len, h - inset), bStroke, StrokeCap.Round)
            drawLine(bColor, Offset(inset, h - inset), Offset(inset, h - inset - len), bStroke, StrokeCap.Round)
            drawLine(bColor, Offset(w - inset, h - inset), Offset(w - inset - len, h - inset), bStroke, StrokeCap.Round)
            drawLine(bColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - len), bStroke, StrokeCap.Round)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Layer 2: Top broadcast stamp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(titleAlpha.value),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(TallyCyan)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "OPEN BOOT • ${hardware.model.uppercase(Locale.US)}",
                        style = MonoMetricStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                        color = TallyCyan.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = timeStamp,
                    style = MonoTimecodeStyle.copy(fontSize = 10.sp),
                    color = Color(0xFF94A3B8)
                )
            }

            // Layer 3: Centerpiece — Dual-Lens Calibration Emblem + Spectrum + Wordmark + Checks
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                Box(
                    modifier = Modifier.size(168.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerRadius = size.minDimension * 0.45f

                        // Soft radial halo
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    TallyCyan.copy(alpha = 0.24f * lensLock.value),
                                    TallyEmerald.copy(alpha = 0.12f * lensLock.value),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = outerRadius * 1.28f
                            ),
                            radius = outerRadius * 1.28f,
                            center = center
                        )

                        // Lock shockwave ripple
                        if (shockwave.value in 0.01f..0.99f) {
                            drawCircle(
                                color = TallyCyan.copy(alpha = (1f - shockwave.value) * 0.45f),
                                radius = outerRadius * (0.75f + 0.55f * shockwave.value),
                                center = center,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }

                        // Counter-rotating inner dashed ring
                        rotate(degrees = counterRadarAngle, pivot = center) {
                            val innerR = outerRadius * 0.78f
                            drawCircle(
                                color = TallyEmerald.copy(alpha = 0.22f * lensLock.value),
                                radius = innerR,
                                center = center,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                        }

                        // Rotating outer calibration tick ring
                        rotate(degrees = radarAngle, pivot = center) {
                            val ticks = 24
                            for (i in 0 until ticks) {
                                val angleRad = (i * (360f / ticks)) * (PI / 180.0)
                                val isMajor = i % 6 == 0
                                val inner = outerRadius - if (isMajor) 8.dp.toPx() else 4.dp.toPx()
                                val start = Offset(
                                    center.x + (cos(angleRad) * inner).toFloat(),
                                    center.y + (sin(angleRad) * inner).toFloat()
                                )
                                val end = Offset(
                                    center.x + (cos(angleRad) * outerRadius).toFloat(),
                                    center.y + (sin(angleRad) * outerRadius).toFloat()
                                )
                                drawLine(
                                    color = (if (isMajor) TallyCyan else Color(0xFF475569))
                                        .copy(alpha = if (isMajor) 0.85f else 0.35f),
                                    start = start,
                                    end = end,
                                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        // Sweeping glowing progress arc
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(TallyCyan, TallyEmerald, TallyCyan),
                                center = center
                            ),
                            startAngle = -90f,
                            sweepAngle = 360f * ringSweep.value,
                            useCenter = false,
                            topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
                            size = Size(outerRadius * 2f, outerRadius * 2f),
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )

                        // Interlocking Dual-Lens Frames sliding inward and locking
                        val slideOffset = (1f - lensLock.value) * 34.dp.toPx()
                        val frameW = 54.dp.toPx()
                        val frameH = 42.dp.toPx()
                        val overlap = 12.dp.toPx()

                        drawRoundRect(
                            color = TallyCyan.copy(alpha = 0.14f * lensLock.value),
                            topLeft = Offset(center.x - frameW + overlap - slideOffset, center.y - frameH / 2f - 4.dp.toPx()),
                            size = Size(frameW, frameH),
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                        )
                        drawRoundRect(
                            color = TallyCyan,
                            topLeft = Offset(center.x - frameW + overlap - slideOffset, center.y - frameH / 2f - 4.dp.toPx()),
                            size = Size(frameW, frameH),
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                            style = Stroke(width = 2.8.dp.toPx())
                        )

                        drawRoundRect(
                            color = TallyEmerald.copy(alpha = 0.14f * lensLock.value),
                            topLeft = Offset(center.x - overlap + slideOffset, center.y - frameH / 2f + 4.dp.toPx()),
                            size = Size(frameW, frameH),
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                        )
                        drawRoundRect(
                            color = TallyEmerald,
                            topLeft = Offset(center.x - overlap + slideOffset, center.y - frameH / 2f + 4.dp.toPx()),
                            size = Size(frameW, frameH),
                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                            style = Stroke(width = 2.8.dp.toPx())
                        )

                        if (recordDotScale.value > 0.01f) {
                            val r = 7.dp.toPx() * recordDotScale.value
                            drawCircle(
                                color = TallyRed.copy(alpha = 0.30f * recordDotScale.value),
                                radius = r * 1.9f * dotPulse,
                                center = center
                            )
                            drawCircle(
                                color = TallyRed,
                                radius = r,
                                center = center
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Kinetic Wordmark
                Text(
                    text = "DualScreen",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (2.8f - 2.0f * titleAlpha.value).sp
                    ),
                    color = Color(0xFFF8FAFC),
                    modifier = Modifier.graphicsLayer {
                        alpha = titleAlpha.value
                        translationY = (1f - titleAlpha.value) * 16f
                    }
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.alpha(titleAlpha.value)
                ) {
                    Text(
                        text = greeting,
                        style = MonoMetricStyle.copy(fontSize = 11.sp, letterSpacing = 0.7.sp),
                        color = TallyCyan
                    )
                    // Animated 5-bar pre-flight spectrum meter
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.Bottom,
                        modifier = Modifier.height(12.dp)
                    ) {
                        for (bar in 0 until 5) {
                            val level = (0.3f + 0.7f * abs(sin(meterPhase + bar * 0.85f))) * lensLock.value
                            Box(
                                modifier = Modifier
                                    .width(2.5.dp)
                                    .height((12f * level).dp.coerceAtLeast(2.dp))
                                    .clip(RoundedCornerShape(1.dp))
                                    .background(if (bar == 4) TallyEmerald else TallyCyan)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = stageLabels[stageIndex],
                    style = MonoMetricStyle.copy(fontSize = 10.sp),
                    color = Color(0xFF94A3B8)
                )

                Spacer(Modifier.height(18.dp))

                // Real Pre-Flight Hardware & Permission Readiness Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xC40C0E14))
                        .border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    checks.forEachIndexed { index, item ->
                        val visible = index < revealedChecks
                        AnimatedVisibility(
                            visible = visible,
                            enter = fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.96f),
                            exit = fadeOut(tween(150))
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = item.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFCBD5E1),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.status,
                                        style = MonoMetricStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                        color = item.accent,
                                        maxLines = 1
                                    )
                                    if (item.actionLabel != null && item.onAction != null) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = StudioSurfaceElevated,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .clip(RoundedCornerShape(6.dp))
                                                .border(1.dp, item.accent, RoundedCornerShape(6.dp))
                                                .clickable(onClick = item.onAction)
                                                .testTag("boot_grant_${item.label.lowercase(Locale.US).replace(" ", "_")}")
                                        ) {
                                            Text(
                                                text = item.actionLabel,
                                                style = MonoMetricStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                                color = item.accent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = item.accent,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (revealedChecks == 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Calibrating studio hardware…",
                                style = MonoMetricStyle.copy(fontSize = 10.5.sp),
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Slim glowing boot progress bar + Enter Studio CTA
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(StudioVoid)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(TallyCyan, TallyEmerald)
                                    )
                                )
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (autoBootPaused) "Auto-boot paused for permissions" else "Tap anywhere to skip",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = if (autoBootPaused) TallyAmber else Color(0xFF64748B)
                        )
                        Text(
                            text = "${(progress.value * 100).toInt()}%",
                            style = MonoMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = TallyCyan
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Button(
                    onClick = onBootFinished,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (autoBootPaused) TallyCyan else StudioSurfaceElevated,
                        contentColor = if (autoBootPaused) TextOnAccent else Color(0xFFE2E8F0)
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .border(
                            1.dp,
                            if (autoBootPaused) TallyCyan else StudioBorder,
                            RoundedCornerShape(12.dp)
                        )
                        .testTag("enter_studio_button")
                ) {
                    Text(
                        text = if (autoBootPaused) "Enter Studio Now" else "Skip Boot & Enter Studio",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
                }
            }
        }
    }
}
