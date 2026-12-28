package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicExternalOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.capture.DetectedMicDevice
import com.example.capture.SignalStatus
import com.example.data.AudioChannelEntity
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyAmber
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyEmerald
import com.example.ui.theme.TallyRed
import kotlin.math.log10

@Composable
fun DetectedMicPanel(
    detectedMics: List<DetectedMicDevice>,
    selectedMicId: Int?,
    activeMicName: String,
    signalStatus: SignalStatus,
    micDbValue: Float,
    micPermissionGranted: Boolean,
    isMonitoring: Boolean,
    onSelectMic: (Int?) -> Unit,
    onRefreshMics: () -> Unit,
    onToggleMonitor: () -> Unit,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }

    val signalColor = when (signalStatus) {
        SignalStatus.ACTIVE -> TallyEmerald
        SignalStatus.CLIPPING -> TallyRed
        SignalStatus.SILENCE -> TallyCyan
        SignalStatus.OFF -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val hasExternal = detectedMics.any { it.isExternal }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioVoid)
            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(if (micPermissionGranted) signalColor else TallyAmber)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = if (!micPermissionGranted) "Mic Permission Needed" else signalStatus.label,
                    style = MonoMetricStyle.copy(fontWeight = FontWeight.Bold),
                    color = if (!micPermissionGranted) TallyAmber else signalColor
                )
                if (micPermissionGranted && isMonitoring) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = String.format(java.util.Locale.US, "%.0f dBFS", micDbValue),
                        style = MonoMetricStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (micPermissionGranted) {
                    Surface(
                        onClick = onToggleMonitor,
                        shape = RoundedCornerShape(6.dp),
                        color = if (isMonitoring) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceElevated,
                        modifier = Modifier.height(34.dp).testTag("toggle_live_meter_chip")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Text(
                                text = if (isMonitoring) "Meter ON" else "Meter OFF",
                                style = MonoMetricStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = if (isMonitoring) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onRefreshMics,
                    modifier = Modifier.testTag("refresh_mics_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Scan for microphones",
                        tint = TallyCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (!micPermissionGranted) {
            Surface(
                onClick = onRequestPermission,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Allow Microphone to Detect & Test Audio",
                        style = MaterialTheme.typography.labelLarge,
                        color = TallyCyan
                    )
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    onClick = { menuOpen = true },
                    shape = RoundedCornerShape(8.dp),
                    color = StudioSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .border(1.dp, StudioBorderSubtle, RoundedCornerShape(8.dp))
                        .testTag("mic_device_selector")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = if (hasExternal) Icons.Rounded.MicExternalOn else Icons.Rounded.Mic,
                                contentDescription = null,
                                tint = TallyCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (selectedMicId == null) "Auto • $activeMicName" else activeMicName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${detectedMics.size} input device(s) detected",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Select microphone")
                    }
                }

                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text("Auto (System Default)", fontWeight = FontWeight.SemiBold)
                                Text("Uses headset/USB/Bluetooth mic automatically", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        },
                        trailingIcon = {
                            if (selectedMicId == null) Icon(Icons.Rounded.Check, contentDescription = null, tint = TallyCyan)
                        },
                        onClick = {
                            onSelectMic(null)
                            menuOpen = false
                        }
                    )
                    detectedMics.forEach { device ->
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(device.name, fontWeight = FontWeight.Medium)
                                    val rateText = device.sampleRates.maxOrNull()?.let { " • ${it / 1000} kHz" }.orEmpty()
                                    Text("${device.typeLabel}$rateText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (device.isExternal) Icons.Rounded.MicExternalOn else Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = if (device.isExternal) TallyEmerald else TallyCyan
                                )
                            },
                            trailingIcon = {
                                if (selectedMicId == device.id) Icon(Icons.Rounded.Check, contentDescription = null, tint = TallyCyan)
                            },
                            onClick = {
                                onSelectMic(device.id)
                                menuOpen = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AudioChannelStrip(
    channel: AudioChannelEntity,
    liveLeftLevel: Float,
    liveRightLevel: Float,
    livePeakLeft: Float,
    livePeakRight: Float,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onOpenFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gain = if (channel.isMuted) 0f else channel.volume
    val effL = (liveLeftLevel * gain).coerceIn(0f, 1f)
    val effR = (liveRightLevel * gain).coerceIn(0f, 1f)
    val peakL = (livePeakLeft * gain).coerceIn(0f, 1f)
    val peakR = (livePeakRight * gain).coerceIn(0f, 1f)

    val animL by animateFloatAsState(targetValue = effL, animationSpec = tween(70), label = "vu_l")
    val animR by animateFloatAsState(targetValue = effR, animationSpec = tween(70), label = "vu_r")

    val levelReadout = if (channel.isMuted || channel.volume <= 0.01f) {
        "Muted"
    } else {
        val db = 20.0 * log10(channel.volume.toDouble())
        String.format(java.util.Locale.US, "%+.1f dB • %d%%", db, (channel.volume * 100).toInt())
    }

    val activeFilterTags = buildList {
        if (channel.noiseGateEnabled) add("Noise Filter")
        if (channel.compressorEnabled) add("Voice Boost")
        if (channel.monoDownmix) add("Mono")
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurfaceElevated)
            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (channel.isMuted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                if (activeFilterTags.isNotEmpty()) {
                    Text(
                        text = activeFilterTags.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = TallyCyan
                    )
                }
            }

            Text(
                text = levelReadout,
                style = MonoMetricStyle.copy(fontWeight = FontWeight.Bold),
                color = if (channel.isMuted) TallyRed else TallyEmerald
            )
        }

        Spacer(Modifier.height(6.dp))

        // OBS-Style Dual Stereo L/R Segmented VU Meters
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("L", style = MonoMetricStyle.copy(fontSize = 9.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(12.dp))
                BroadcastVuMeterBar(level = animL, peak = peakL, modifier = Modifier.weight(1f).height(7.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("R", style = MonoMetricStyle.copy(fontSize = 9.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(12.dp))
                BroadcastVuMeterBar(level = animR, peak = peakR, modifier = Modifier.weight(1f).height(7.dp))
            }
            // dB Scale Legend
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("-60", "-40", "-20", "-9", "-3", "0 dB").forEach { tick ->
                    Text(
                        text = tick,
                        style = MonoMetricStyle.copy(fontSize = 8.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        }

        Spacer(Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier.testTag("mixer_mute_${channel.channelType.lowercase()}")
            ) {
                Icon(
                    imageVector = if (channel.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (channel.isMuted) "Unmute ${channel.name}" else "Mute ${channel.name}",
                    tint = if (channel.isMuted) TallyRed else TallyCyan,
                    modifier = Modifier.size(20.dp)
                )
            }

            Slider(
                value = channel.volume,
                onValueChange = onVolumeChange,
                valueRange = 0f..1.5f,
                colors = SliderDefaults.colors(
                    thumbColor = if (channel.isMuted) TallyRed else TallyCyan,
                    activeTrackColor = if (channel.isMuted) TallyRed.copy(alpha = 0.5f) else TallyEmerald,
                    inactiveTrackColor = StudioVoid
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("mixer_slider_${channel.channelType.lowercase()}")
            )

            IconButton(
                onClick = onOpenFilters,
                modifier = Modifier.testTag("mixer_filters_${channel.channelType.lowercase()}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Audio filters for ${channel.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun BroadcastVuMeterBar(
    level: Float,
    peak: Float,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(3.dp))
            .background(StudioVoid)
            .padding(1.dp)
    ) {
        val segments = 36
        val gap = 1.5.dp.toPx()
        val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(1f)
        val litCount = (level.coerceIn(0f, 1f) * segments).toInt()
        val peakIndex = (peak.coerceIn(0f, 1f) * (segments - 1)).toInt()

        for (i in 0 until segments) {
            val frac = i.toFloat() / segments
            val baseColor = when {
                frac >= 0.90f -> TallyRed
                frac >= 0.72f -> TallyAmber
                else -> TallyEmerald
            }
            val color: Color = when {
                i < litCount -> baseColor
                peak > 0.04f && i == peakIndex -> baseColor.copy(alpha = 0.95f)
                else -> Color(0xFF1A202E)
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (segW + gap), 0f),
                size = Size(segW, size.height),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )
        }
    }
}
