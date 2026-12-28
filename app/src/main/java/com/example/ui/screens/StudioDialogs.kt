package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AudioChannelEntity
import com.example.data.SourceEntity
import com.example.data.SourceType
import com.example.input.HotkeyCaptureBridge
import com.example.ui.components.parseHexColor
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TallyCyan

private val SceneAccentOptions = listOf("#22D3EE", "#10B981", "#F59E0B", "#FF3B5C", "#8B5CF6", "#3B82F6")

@Composable
fun CreateSceneDialog(
    defaultSceneName: String = "Scene",
    onDismiss: () -> Unit,
    onCreate: (name: String, subtitle: String, accentHex: String) -> Unit
) {
    var name by remember(defaultSceneName) { mutableStateOf(defaultSceneName) }
    var subtitle by remember { mutableStateOf("Empty Scene") }
    var accentHex by remember { mutableStateOf("#22D3EE") }

    DisposableEffect(Unit) {
        onDispose { HotkeyCaptureBridge.isTextInputFocused = false }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Scene") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Please enter the name of the scene. New scenes start empty — add sources in Layers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Scene Name") },
                    placeholder = { Text(defaultSceneName) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { HotkeyCaptureBridge.isTextInputFocused = it.isFocused }
                        .testTag("scene_name_input")
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { HotkeyCaptureBridge.isTextInputFocused = it.isFocused }
                )
                Text("Accent Color", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SceneAccentOptions.forEach { hex ->
                        val selected = hex == accentHex
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex, TallyCyan))
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { accentHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.trim().ifBlank { defaultSceneName }, subtitle, accentHex) },
                modifier = Modifier.testTag("confirm_create_scene_button")
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RenameSceneDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }

    DisposableEffect(Unit) {
        onDispose { HotkeyCaptureBridge.isTextInputFocused = false }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Scene") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Scene Name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { HotkeyCaptureBridge.isTextInputFocused = it.isFocused }
                    .testTag("rename_scene_input")
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) onRename(trimmed)
                    onDismiss()
                }
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSourceSheet(
    onDismiss: () -> Unit,
    onPickImageSource: () -> Unit,
    onSelectSourceType: (SourceType, String) -> Unit
) {
    val entries: List<Triple<SourceType, String, ImageVector>> = listOf(
        Triple(SourceType.DISPLAY, "Mirror device screen feed", Icons.Rounded.ScreenShare),
        Triple(SourceType.CAMERA, "Live CameraX facecam PIP overlay", Icons.Rounded.Videocam),
        Triple(SourceType.IMAGE, "Pick logo, frame, or watermark photo", Icons.Rounded.Image),
        Triple(SourceType.TEXT, "Lower-third banner or title card", Icons.Rounded.Title),
        Triple(SourceType.COLOR, "Solid tinted studio backdrop layer", Icons.Rounded.ColorLens),
        Triple(SourceType.CLOCK, "Real-time broadcast clock overlay", Icons.Rounded.Schedule),
        Triple(SourceType.AUDIO_BAR, "Reactive audio level visualizer bar", Icons.Rounded.GraphicEq)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Add Studio Source",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            entries.forEach { (type, desc, icon) ->
                Surface(
                    onClick = {
                        if (type == SourceType.IMAGE) {
                            onDismiss()
                            onPickImageSource()
                        } else {
                            onSelectSourceType(type, type.displayName)
                            onDismiss()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = StudioSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_source_${type.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = type.displayName,
                                tint = TallyCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = type.displayName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourcePropertiesDialog(
    source: SourceEntity,
    onDismiss: () -> Unit,
    onSave: (SourceEntity) -> Unit,
    onMoveUp: () -> Unit = {},
    onMoveDown: () -> Unit = {},
    onDelete: () -> Unit
) {
    var name by remember(source.id) { mutableStateOf(source.name) }
    var textContent by remember(source.id) { mutableStateOf(source.textContent) }
    var opacity by remember(source.id) { mutableFloatStateOf(source.opacity) }
    var scale by remember(source.id) { mutableFloatStateOf(source.scale) }
    var cornerRadius by remember(source.id) { mutableFloatStateOf(source.cornerRadiusDp) }
    var borderWidth by remember(source.id) { mutableFloatStateOf(source.borderWidthDp) }
    var chromaKey by remember(source.id) { mutableStateOf(source.chromaKeyEnabled) }
    var isLocked by remember(source.id) { mutableStateOf(source.isLocked) }
    var brightness by remember(source.id) { mutableFloatStateOf(source.brightness) }
    var contrast by remember(source.id) { mutableFloatStateOf(source.contrast) }
    var xFrac by remember(source.id) { mutableFloatStateOf(source.xFraction) }
    var yFrac by remember(source.id) { mutableFloatStateOf(source.yFraction) }
    var wFrac by remember(source.id) { mutableFloatStateOf(source.widthFraction) }
    var hFrac by remember(source.id) { mutableFloatStateOf(source.heightFraction) }
    var tintHex by remember(source.id) { mutableStateOf(source.tintHex) }

    val sourceType = runCatching { SourceType.valueOf(source.type) }.getOrDefault(SourceType.COLOR)

    DisposableEffect(Unit) {
        onDispose { HotkeyCaptureBridge.isTextInputFocused = false }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Source Properties & Filters") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Layer Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { HotkeyCaptureBridge.isTextInputFocused = it.isFocused }
                )

                if (sourceType == SourceType.TEXT) {
                    OutlinedTextField(
                        value = textContent,
                        onValueChange = { textContent = it },
                        label = { Text("Banner Text") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { HotkeyCaptureBridge.isTextInputFocused = it.isFocused }
                    )
                }

                if (sourceType == SourceType.COLOR || sourceType == SourceType.TEXT) {
                    Text("Backdrop Color", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("#0C0E14", "#0B3542", "#0A3628", "#45121F", "#1E1B4B").forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(parseHexColor(hex))
                                    .border(
                                        width = if (tintHex == hex) 2.dp else 1.dp,
                                        color = if (tintHex == hex) TallyCyan else StudioBorder,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { tintHex = hex }
                            )
                        }
                    }
                }

                Text("Quick Position", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "Full" to { xFrac = 0f; yFrac = 0f; wFrac = 1f; hFrac = 1f; scale = 1f },
                        "TL PIP" to { xFrac = 0.04f; yFrac = 0.06f; wFrac = 0.28f; hFrac = 0.36f; scale = 1f },
                        "TR PIP" to { xFrac = 0.68f; yFrac = 0.06f; wFrac = 0.28f; hFrac = 0.36f; scale = 1f },
                        "BL" to { xFrac = 0.04f; yFrac = 0.74f; wFrac = 0.45f; hFrac = 0.18f; scale = 1f },
                        "Center" to { xFrac = 0.15f; yFrac = 0.30f; wFrac = 0.70f; hFrac = 0.35f; scale = 1f }
                    ).forEach { (label, apply) ->
                        FilterChip(
                            selected = false,
                            onClick = apply,
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                LabeledSlider("Opacity", "${(opacity * 100).toInt()}%", opacity, 0.1f..1f) { opacity = it }
                LabeledSlider("Scale", String.format(java.util.Locale.US, "%.2fx", scale), scale, 0.3f..1.4f) { scale = it }
                LabeledSlider("Corner Radius", "${cornerRadius.toInt()} dp", cornerRadius, 0f..28f) { cornerRadius = it }
                LabeledSlider("Border Width", String.format(java.util.Locale.US, "%.1f dp", borderWidth), borderWidth, 0f..4f) { borderWidth = it }

                Text("Color Filters", style = MaterialTheme.typography.titleSmall, color = TallyCyan)
                LabeledSlider("Brightness", String.format(java.util.Locale.US, "%+.2f", brightness), brightness, -0.5f..0.5f) { brightness = it }
                LabeledSlider("Contrast", String.format(java.util.Locale.US, "%.2fx", contrast), contrast, 0.5f..1.8f) { contrast = it }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onMoveUp,
                        modifier = Modifier.weight(1f)
                    ) { Text("Bring Forward") }
                    OutlinedButton(
                        onClick = onMoveDown,
                        modifier = Modifier.weight(1f)
                    ) { Text("Send Back") }
                }

                ToggleRow(
                    title = "Lock Position",
                    subtitle = "Prevent accidentally dragging this layer",
                    checked = isLocked,
                    onCheckedChange = { isLocked = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Green Screen Filter", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Softens green background tones on layer",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = chromaKey, onCheckedChange = { chromaKey = it })
                }

                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = {
                        onDelete()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Remove Layer", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        source.copy(
                            name = name.trim().ifEmpty { source.name },
                            textContent = textContent,
                            opacity = opacity,
                            scale = scale,
                            cornerRadiusDp = cornerRadius,
                            borderWidthDp = borderWidth,
                            chromaKeyEnabled = chromaKey,
                            isLocked = isLocked,
                            brightness = brightness,
                            contrast = contrast,
                            xFraction = xFrac,
                            yFraction = yFrac,
                            widthFraction = wFrac,
                            heightFraction = hFrac,
                            tintHex = tintHex
                        )
                    )
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AudioFiltersDialog(
    channel: AudioChannelEntity,
    onDismiss: () -> Unit,
    onSave: (AudioChannelEntity) -> Unit
) {
    var noiseGate by remember(channel.id) { mutableStateOf(channel.noiseGateEnabled) }
    var compressor by remember(channel.id) { mutableStateOf(channel.compressorEnabled) }
    var limiter by remember(channel.id) { mutableStateOf(channel.limiterEnabled) }
    var mono by remember(channel.id) { mutableStateOf(channel.monoDownmix) }
    var syncOffsetMs by remember(channel.id) { mutableIntStateOf(channel.syncOffsetMs) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${channel.name} Filters") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToggleRow("Noise Filter", "Reduces background hum and hiss", noiseGate) { noiseGate = it }
                ToggleRow("Voice Boost", "Levels out quiet and loud speaking", compressor) { compressor = it }
                ToggleRow("Peak Protection", "Stops audio from distorting or clipping", limiter) { limiter = it }
                ToggleRow("Mono Sound", "Centers audio equally on both sides", mono) { mono = it }

                Spacer(Modifier.height(4.dp))
                LabeledSlider(
                    label = "Sync Offset",
                    valueText = "$syncOffsetMs ms",
                    value = syncOffsetMs.toFloat(),
                    range = -200f..500f
                ) { syncOffsetMs = it.toInt() }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        channel.copy(
                            noiseGateEnabled = noiseGate,
                            compressorEnabled = compressor,
                            limiterEnabled = limiter,
                            monoDownmix = mono,
                            syncOffsetMs = syncOffsetMs
                        )
                    )
                    onDismiss()
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(valueText, style = MonoMetricStyle.copy(fontWeight = FontWeight.SemiBold), color = TallyCyan)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
