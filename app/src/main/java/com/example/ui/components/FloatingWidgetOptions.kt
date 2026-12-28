package com.example.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.capture.WidgetRecordingVisibility
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyAmber
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyEmerald

data class WidgetModeInfo(
    val mode: WidgetRecordingVisibility,
    val title: String,
    val shortSummary: String,
    val description: String,
    val icon: ImageVector,
    val accent: Color
)

val FloatingWidgetModes: List<WidgetModeInfo> = listOf(
    WidgetModeInfo(
        mode = WidgetRecordingVisibility.AUTO_HIDE,
        title = "Auto-Hide (Clean Full-Screen)",
        shortSummary = "Zero overlay in video • Hides on REC",
        description = "Hides the floating bubble before frame 1 so your gameplay video is 100% clean. Mute or unmute your mic for cutscenes anytime from your pull-down notification or connected hotkey.",
        icon = Icons.Rounded.VisibilityOff,
        accent = TallyEmerald
    ),
    WidgetModeInfo(
        mode = WidgetRecordingVisibility.GHOST,
        title = "Cutscene Mic Pill (Ghost)",
        shortSummary = "1-tap cutscene mic mute over game",
        description = "Keeps a subtle see-through mic button floating over your game so you can mute during cutscenes and unmute to commentate—while internal game audio keeps recording. Pick \"A single app\" on Android 14+ to keep it out of the final video.",
        icon = Icons.Rounded.BlurOn,
        accent = TallyAmber
    ),
    WidgetModeInfo(
        mode = WidgetRecordingVisibility.VISIBLE,
        title = "Full Floating Controls",
        shortSummary = "Visible controls + 1-tap Mic Mute",
        description = "Keeps crisp REC/STOP, Pause, and Mic Mute controls on screen. On Android 14+, choose \"A single app\" (your game) in the capture prompt so the floating controls stay visible to you and invisible in the recording.",
        icon = Icons.Rounded.Visibility,
        accent = TallyCyan
    )
)

fun widgetModeInfoFor(mode: WidgetRecordingVisibility): WidgetModeInfo {
    return FloatingWidgetModes.firstOrNull { it.mode == mode } ?: FloatingWidgetModes.first()
}

@Composable
fun FloatingWidgetModeOptionList(
    selectedMode: WidgetRecordingVisibility,
    onSelectMode: (WidgetRecordingVisibility) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FloatingWidgetModes.forEach { info ->
            val selected = selectedMode == info.mode
            Surface(
                onClick = { onSelectMode(info.mode) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) info.accent.copy(alpha = 0.12f) else StudioVoid,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) info.accent else StudioBorderSubtle,
                        shape = RoundedCornerShape(12.dp)
                    )
                    .testTag("widget_mode_${info.mode.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) info.accent.copy(alpha = 0.2f) else StudioSurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = info.icon,
                            contentDescription = null,
                            tint = if (selected) info.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = info.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (selected) info.accent else MaterialTheme.colorScheme.onSurface
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = info.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = info.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingWidgetAndroidNote(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioVoid)
            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = TallyCyan,
            modifier = Modifier.size(16.dp).padding(top = 1.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = "Only built-in phone recorders (like Xiaomi/Samsung system apps) have a private Android permission to stay visible to your eyes while hidden from full-screen video. Regular apps cannot access that flag — so Auto-Hide (default) guarantees a clean recorded video every time, or on Android 14+ choose \"A single app\" in the recording prompt to keep the widget visible and out of the video.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FloatingWidgetOptionsSheet(
    isWidgetVisible: Boolean,
    selectedMode: WidgetRecordingVisibility,
    onToggleWidget: () -> Unit,
    onSelectMode: (WidgetRecordingVisibility) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.PictureInPictureAlt,
                    contentDescription = null,
                    tint = TallyCyan,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Floating Widget Options",
                    style = MaterialTheme.typography.titleLarge
                )
            }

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
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Show Floating Bubble",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "Keep quick Record, Pause, and one-tap Mic Mute controls floating over any app.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isWidgetVisible,
                        onCheckedChange = { onToggleWidget() },
                        modifier = Modifier.testTag("sheet_floating_widget_switch")
                    )
                }
            }

            Text(
                text = "Behavior While Recording",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FloatingWidgetModeOptionList(
                selectedMode = selectedMode,
                onSelectMode = onSelectMode
            )

            FloatingWidgetAndroidNote()
        }
    }
}
