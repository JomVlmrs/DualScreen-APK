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
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AudioChannelEntity
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyAmber
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyEmerald
import com.example.ui.theme.TallyRed
import kotlin.math.log10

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
