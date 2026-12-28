package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.capture.CaptureRuntimeState
import com.example.capture.CaptureStatus
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoTimecodeStyle
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyAmber
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyEmerald
import com.example.ui.theme.TallyRed
import com.example.ui.theme.TextOnRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExitApproval(
    val stopActiveCapture: Boolean,
    val closeFloatingWidget: Boolean
)

/**
 * Exit Permissions dialog shown before starting the Exit Boot sequence and leaving the app.
 * Guards active recordings/replay buffers and lets the user decide how overlay & mic services
 * should behave when shutting down.
 */
@Composable
fun ExitPermissionsDialog(
    captureState: CaptureRuntimeState,
    onDismiss: () -> Unit,
    onMinimizeOnly: () -> Unit,
    onApproveExit: (ExitApproval) -> Unit
) {
    val isCaptureActive = captureState.status != CaptureStatus.IDLE
    var stopActiveCapture by remember(isCaptureActive) { mutableStateOf(true) }
    var closeFloatingWidget by remember(captureState.isFloatingWidgetVisible) { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = StudioSurface,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .padding(horizontal = 18.dp)
                .border(1.dp, StudioBorder, RoundedCornerShape(18.dp))
                .testTag("exit_permissions_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(TallyRed.copy(alpha = 0.16f))
                            .border(1.dp, TallyRed.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            tint = TallyRed,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "EXIT PERMISSIONS",
                            style = MonoMetricStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                            color = TallyAmber
                        )
                        Text(
                            text = "Leave DualScreen Studio?",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                    }
                }

                // Active capture session guard
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isCaptureActive) TallyRed.copy(alpha = 0.12f) else StudioSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isCaptureActive) TallyRed.copy(alpha = 0.55f) else StudioBorderSubtle,
                            RoundedCornerShape(12.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isCaptureActive) Icons.Rounded.WarningAmber else Icons.Rounded.Videocam,
                                contentDescription = null,
                                tint = if (isCaptureActive) TallyRed else TallyEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isCaptureActive) {
                                        "Active ${captureState.status.name.replace('_', ' ')} running"
                                    } else {
                                        "Recorder idle — safe to exit"
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isCaptureActive) TallyRed else TextPrimary
                                )
                                Text(
                                    text = if (isCaptureActive) {
                                        if (stopActiveCapture) "Will stop & finalize MP4 before exit"
                                        else "Capture continues in background service"
                                    } else {
                                        "No active recording will be interrupted"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        if (isCaptureActive) {
                            Switch(
                                checked = stopActiveCapture,
                                onCheckedChange = { stopActiveCapture = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = TextOnRed,
                                    checkedTrackColor = TallyRed
                                )
                            )
                        }
                    }
                }

                // Floating Cutscene Pill permission toggle
                if (captureState.isFloatingWidgetVisible) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StudioSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = null,
                                    tint = TallyCyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Close floating pill on exit",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = if (closeFloatingWidget) "Overlay widget shuts down" else "Keep cutscene pill floating",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Switch(
                                checked = closeFloatingWidget,
                                onCheckedChange = { closeFloatingWidget = it }
                            )
                        }
                    }
                }

                // Automatic Exit Boot Release summary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioVoid.copy(alpha = 0.7f))
                        .border(1.dp, StudioBorderSubtle, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ExitReleaseLine("Release microphone & audio monitor bus")
                    ExitReleaseLine("Flush OpenGL scene compositor & save studio")
                    ExitReleaseLine("Run exit boot & close DualScreen")
                }

                // Action buttons (all >= 48.dp touch target)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("exit_stay_button")
                    ) {
                        Text("Stay")
                    }

                    if (isCaptureActive || captureState.isFloatingWidgetVisible) {
                        OutlinedButton(
                            onClick = onMinimizeOnly,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("exit_minimize_button")
                        ) {
                            Text("Minimize", maxLines = 1)
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Button(
                        onClick = {
                            onApproveExit(
                                ExitApproval(
                                    stopActiveCapture = stopActiveCapture,
                                    closeFloatingWidget = closeFloatingWidget
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TallyRed,
                            contentColor = TextOnRed
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("exit_approve_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Exit App", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExitReleaseLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = TallyEmerald,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

private data class ShutdownCheckItem(
    val icon: ImageVector,
    val label: String,
    val status: String,
    val accent: Color
)

/**
 * Animated Exit Boot (shutdown sequence) shown after Exit Permissions are approved.
 * Executes real teardown steps, animates the dual-lens aperture unlocking/powering down,
 * and then leaves the app completely via [onExitBootFinished].
 */
@Composable
fun DynamicExitBootScreen(
    approval: ExitApproval,
    wasCaptureActive: Boolean,
    wasWidgetVisible: Boolean,
    onExecuteTeardown: (ExitApproval) -> Unit,
    onExitBootFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onExitBootFinished)

    val haptics = LocalHapticFeedback.current
    val timeStamp = remember { SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()) }

    val checks = remember(approval, wasCaptureActive, wasWidgetVisible) {
        listOf(
            ShutdownCheckItem(
                icon = Icons.Rounded.Videocam,
                label = "Capture Engine",
                status = when {
                    !wasCaptureActive -> "Idle confirmed"
                    approval.stopActiveCapture -> "MP4 finalized"
                    else -> "Kept in background"
                },
                accent = if (approval.stopActiveCapture || !wasCaptureActive) TallyEmerald else TallyAmber
            ),
            ShutdownCheckItem(
                icon = Icons.Rounded.PictureInPictureAlt,
                label = "Floating Pill",
                status = when {
                    !wasWidgetVisible -> "Inactive"
                    approval.closeFloatingWidget -> "Overlay closed"
                    else -> "Kept floating"
                },
                accent = if (approval.closeFloatingWidget || !wasWidgetVisible) TallyCyan else TallyAmber
            ),
            ShutdownCheckItem(
                icon = Icons.Rounded.GraphicEq,
                label = "Audio Mixer",
                status = "Mic bus released",
                accent = TallyEmerald
            ),
            ShutdownCheckItem(
                icon = Icons.Rounded.LayersClear,
                label = "GL Compositor",
                status = "Surfaces flushed",
                accent = TallyCyan
            ),
            ShutdownCheckItem(
                icon = Icons.Rounded.Save,
                label = "Studio Session",
                status = "Saved • Safe to leave",
                accent = TallyRed
            )
        )
    }

    val lensLock = remember { Animatable(1f) }        // 1 -> 0 reverse aperture unlock
    val ringPower = remember { Animatable(1f) }       // 1 -> 0 outer ring unwind
    val shutdownProgress = remember { Animatable(0f) } // 0 -> 100% shutdown complete
    var revealedChecks by remember { mutableIntStateOf(0) }
    var teardownInvoked by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "exit_ambient")
    val reverseAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "exit_ring_spin"
    )

    val finishNow: () -> Unit = {
        if (!teardownInvoked) {
            teardownInvoked = true
            onExecuteTeardown(approval)
        }
        onExitBootFinished()
    }

    LaunchedEffect(Unit) {
        if (!teardownInvoked) {
            teardownInvoked = true
            onExecuteTeardown(approval)
        }
        runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }

        launch { lensLock.animateTo(0f, tween(900, easing = FastOutSlowInEasing)) }
        launch { ringPower.animateTo(0f, tween(1150, easing = FastOutSlowInEasing)) }
        launch { shutdownProgress.animateTo(1f, tween(1250, easing = FastOutSlowInEasing)) }

        for (idx in 1..checks.size) {
            delay(185L)
            revealedChecks = idx
        }
        delay(320L)
        onExitBootFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF241018), Color(0xFF0A090F), StudioVoid),
                    radius = 1200f
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = finishNow
            )
            .testTag("exit_boot_overlay")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top stamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(TallyRed)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "EXIT BOOT • SHUTDOWN",
                        style = MonoMetricStyle.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                        color = TallyRed
                    )
                }
                Text(
                    text = timeStamp,
                    style = MonoTimecodeStyle.copy(fontSize = 10.sp),
                    color = TextSecondary
                )
            }

            Spacer(Modifier.weight(1f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Reverse-animating Dual-Lens Shutdown Emblem
                Box(
                    modifier = Modifier.size(148.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerRadius = size.minDimension * 0.45f

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    TallyRed.copy(alpha = 0.22f * ringPower.value),
                                    TallyAmber.copy(alpha = 0.10f * ringPower.value),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = outerRadius * 1.25f
                            ),
                            radius = outerRadius * 1.25f,
                            center = center
                        )

                        rotate(degrees = reverseAngle, pivot = center) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(TallyRed, TallyAmber, Color.Transparent),
                                    center = center
                                ),
                                startAngle = -90f,
                                sweepAngle = 360f * ringPower.value,
                                useCenter = false,
                                topLeft = Offset(center.x - outerRadius, center.y - outerRadius),
                                size = Size(outerRadius * 2f, outerRadius * 2f),
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        // Lenses gently unlock and drift apart
                        val slideOffset = (1f - lensLock.value) * 28.dp.toPx()
                        val frameW = 50.dp.toPx()
                        val frameH = 38.dp.toPx()
                        val overlap = 10.dp.toPx()
                        val lensAlpha = 0.35f + 0.65f * lensLock.value

                        drawRoundRect(
                            color = TallyCyan.copy(alpha = lensAlpha),
                            topLeft = Offset(center.x - frameW + overlap - slideOffset, center.y - frameH / 2f - 4.dp.toPx()),
                            size = Size(frameW, frameH),
                            cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
                            style = Stroke(width = 2.4.dp.toPx())
                        )
                        drawRoundRect(
                            color = TallyAmber.copy(alpha = lensAlpha),
                            topLeft = Offset(center.x - overlap + slideOffset, center.y - frameH / 2f + 4.dp.toPx()),
                            size = Size(frameW, frameH),
                            cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
                            style = Stroke(width = 2.4.dp.toPx())
                        )

                        drawCircle(
                            color = TallyRed.copy(alpha = 0.35f + 0.65f * ringPower.value),
                            radius = (6.5f * (0.6f + 0.4f * ringPower.value)).dp.toPx(),
                            center = center
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Powering Down Studio",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Closing active surfaces & leaving DualScreen…",
                    style = MonoMetricStyle.copy(fontSize = 11.sp),
                    color = TallyAmber
                )

                Spacer(Modifier.height(20.dp))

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
                        AnimatedVisibility(
                            visible = index < revealedChecks,
                            enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.96f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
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
                                        color = item.accent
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
                }

                Spacer(Modifier.height(16.dp))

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
                                .fillMaxWidth(shutdownProgress.value.coerceIn(0f, 1f))
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(TallyAmber, TallyRed)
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
                            text = "Tap anywhere to leave immediately",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = Color(0xFF64748B)
                        )
                        Text(
                            text = "${(shutdownProgress.value * 100).toInt()}%",
                            style = MonoMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = TallyRed
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))
        }
    }
}
