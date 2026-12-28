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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.capture.DeviceCapabilities
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyAmber
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyEmerald
import com.example.ui.theme.TallyRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class BootCheckItem(
    val icon: ImageVector,
    val label: String,
    val status: String,
    val accent: Color
)

/**
 * Dynamic, unique DualScreen cold-launch boot sequence featuring:
 * - Animated interlocking Dual-Lens Broadcast Aperture emblem (Canvas)
 * - Sweeping calibration radar ring + drifting ambient particles seeded uniquely per launch
 * - Animated viewfinder corner brackets + kinetic brand wordmark
 * - Real hardware readiness checks (display, encoder, mic inputs, overlay permission)
 * - Tap anywhere to skip immediately
 */
@Composable
fun DynamicBootScreen(
    detectedMicCount: Int,
    micPermissionGranted: Boolean,
    onBootFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current

    // Unique seed per cold launch so particle constellation & accent greeting vary dynamically
    val launchSeed = remember { System.currentTimeMillis() }
    val particles = remember(launchSeed) {
        val rng = Random(launchSeed)
        List(26) {
            Triple(
                rng.nextFloat(), // x fraction
                rng.nextFloat(), // y fraction
                1.5f + rng.nextFloat() * 2.8f // radius dp
            )
        }
    }
    val initialRotationOffset = remember(launchSeed) { (launchSeed % 360L).toFloat() }

    val hardware = remember(context) { DeviceCapabilities.inspectDevice(context) }
    val overlayReady = remember(context) { Settings.canDrawOverlays(context) }
    val timeStamp = remember { SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()) }
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val taglines = when (hour) {
            in 5..11 -> listOf("Morning Capture Ready", "Calibration Locked")
            in 12..17 -> listOf("Studio Optics Online", "Ready to Record")
            in 18..22 -> listOf("Night Optics Engaged", "Low-Glare Studio Ready")
            else -> listOf("Midnight Mode Calibrated", "Quiet Capture Ready")
        }
        taglines[(launchSeed % taglines.size).toInt()]
    }

    val checks = remember(hardware, detectedMicCount, micPermissionGranted, overlayReady) {
        listOf(
            BootCheckItem(
                icon = Icons.Rounded.Smartphone,
                label = "Display",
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
                label = "Audio",
                status = if (micPermissionGranted) {
                    "$detectedMicCount mic${if (detectedMicCount == 1) "" else "s"} ready"
                } else {
                    "Enable on home"
                },
                accent = if (micPermissionGranted && detectedMicCount > 0) TallyEmerald else TallyAmber
            ),
            BootCheckItem(
                icon = Icons.Rounded.PictureInPictureAlt,
                label = "Widget",
                status = if (overlayReady) "Overlay ready" else "Optional float",
                accent = if (overlayReady) TallyCyan else TallyAmber
            )
        )
    }

    // Coordinated animation timeline
    val lensLock = remember { Animatable(0f) }       // 0 -> 1 interlocking dual lenses
    val ringSweep = remember { Animatable(0f) }      // 0 -> 1 outer arc sweep
    val bracketProgress = remember { Animatable(0f) } // 0 -> 1 viewfinder brackets glide inward
    val titleAlpha = remember { Animatable(0f) }     // wordmark reveal
    val progress = remember { Animatable(0f) }       // overall 0..100% progress
    val recordDotScale = remember { Animatable(0f) } // red center tally snap
    var revealedChecks by remember { mutableIntStateOf(0) }

    val ambientTransition = rememberInfiniteTransition(label = "boot_ambient")
    val radarAngle by ambientTransition.animateFloat(
        initialValue = initialRotationOffset,
        targetValue = initialRotationOffset + 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "radar_angle"
    )
    val dotPulse by ambientTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "dot_pulse"
    )
    val drift by ambientTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Reverse),
        label = "particle_drift"
    )

    LaunchedEffect(Unit) {
        // Phase 1: Lenses lock + brackets frame + radar sweep
        launch {
            bracketProgress.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        }
        launch {
            lensLock.animateTo(1f, tween(760, easing = FastOutSlowInEasing))
            runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            recordDotScale.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        }
        launch {
            ringSweep.animateTo(1f, tween(1350, easing = FastOutSlowInEasing))
        }
        launch {
            progress.animateTo(1f, tween(2100, easing = FastOutSlowInEasing))
        }
        delay(320L)
        titleAlpha.animateTo(1f, tween(450, easing = FastOutSlowInEasing))

        // Phase 2: Real hardware check ticks ripple in sequentially
        for (idx in 1..checks.size) {
            delay(210L)
            revealedChecks = idx
        }

        // Brief settle so user appreciates the locked emblem, then smooth handoff
        delay(620L)
        onBootFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF101A28), Color(0xFF07090F), Color(0xFF05060A)),
                    radius = 1200f
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onBootFinished
            )
            .testTag("boot_splash_overlay")
    ) {
        // Layer 1: Reticle grid, drifting ambient sparks & animated viewfinder corner brackets
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h * 0.36f

            // Faint broadcast crosshair lines
            val gridColor = Color(0xFF1E293B).copy(alpha = 0.28f)
            drawLine(gridColor, Offset(cx, 0f), Offset(cx, h), strokeWidth = 1.dp.toPx())
            drawLine(gridColor, Offset(0f, cy), Offset(w, cy), strokeWidth = 1.dp.toPx())

            // Ambient drifting particles uniquely seeded per launch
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

            // Corner viewfinder brackets gliding inward
            val inset = (54f - 30f * bracketProgress.value).dp.toPx()
            val len = 26.dp.toPx()
            val bStroke = 2.dp.toPx()
            val bColor = TallyCyan.copy(alpha = 0.35f + 0.45f * bracketProgress.value)
            // Top-Left
            drawLine(bColor, Offset(inset, inset), Offset(inset + len, inset), bStroke, StrokeCap.Round)
            drawLine(bColor, Offset(inset, inset), Offset(inset, inset + len), bStroke, StrokeCap.Round)
            // Top-Right
            drawLine(bColor, Offset(w - inset, inset), Offset(w - inset - len, inset), bStroke, StrokeCap.Round)
            drawLine(bColor, Offset(w - inset, inset), Offset(w - inset, inset + len), bStroke, StrokeCap.Round)
            // Bottom-Left
            drawLine(bColor, Offset(inset, h - inset), Offset(inset + len, h - inset), bStroke, StrokeCap.Round)
            drawLine(bColor, Offset(inset, h - inset), Offset(inset, h - inset - len), bStroke, StrokeCap.Round)
            // Bottom-Right
            drawLine(bColor, Offset(w - inset, h - inset), Offset(w - inset - len, h - inset), bStroke, StrokeCap.Round)
            drawLine(bColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - len), bStroke, StrokeCap.Round)
        }

        // Layer 2: Top broadcast stamp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 36.dp, vertical = 48.dp)
                .align(Alignment.TopCenter)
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
                    text = "BOOT • ${hardware.model.uppercase(Locale.US)}",
                    style = MonoMetricStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                    color = TallyCyan.copy(alpha = 0.85f),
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

        // Layer 3: Centerpiece — Dual-Lens Calibration Emblem + Kinetic Wordmark + Real Checks
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .align(Alignment.Center)
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Dual-Lens Animated Aperture Emblem
            Box(
                modifier = Modifier.size(164.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = size.minDimension * 0.46f

                    // Soft radial halo
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                TallyCyan.copy(alpha = 0.22f * lensLock.value),
                                TallyEmerald.copy(alpha = 0.10f * lensLock.value),
                                Color.Transparent
                            ),
                            center = center,
                            radius = outerRadius * 1.25f
                        ),
                        radius = outerRadius * 1.25f,
                        center = center
                    )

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

                    // Left Lens (Screen - Cyan)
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

                    // Right Lens (Cam/Audio - Emerald)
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

                    // Center Tally-Red Record Lock Dot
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

            Spacer(Modifier.height(14.dp))

            // Kinetic Wordmark
            Text(
                text = "DualScreen",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (2.8f - 2.0f * titleAlpha.value).sp
                ),
                color = Color(0xFFF8FAFC),
                modifier = Modifier
                    .graphicsLayer {
                        alpha = titleAlpha.value
                        translationY = (1f - titleAlpha.value) * 16f
                    }
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = greeting,
                style = MonoMetricStyle.copy(fontSize = 11.5.sp, letterSpacing = 0.8.sp),
                color = TallyCyan,
                modifier = Modifier.alpha(titleAlpha.value)
            )

            Spacer(Modifier.height(26.dp))

            // Real Hardware Calibration Checklist
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xBB0C0E14))
                    .border(1.dp, StudioBorderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                checks.forEachIndexed { index, item ->
                    val visible = index < revealedChecks
                    AnimatedVisibility(
                        visible = visible,
                        enter = fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.96f),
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
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = item.status,
                                    style = MonoMetricStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                                    color = item.accent,
                                    maxLines = 1
                                )
                                Spacer(Modifier.width(5.dp))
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
                if (revealedChecks == 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Checking device optics…",
                            style = MonoMetricStyle.copy(fontSize = 10.5.sp),
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Slim glowing boot progress bar + percentage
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
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tap anywhere to skip",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = Color(0xFF64748B)
                    )
                    Text(
                        text = "${(progress.value * 100).toInt()}%",
                        style = MonoMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = TallyCyan
                    )
                }
            }
        }
    }
}
