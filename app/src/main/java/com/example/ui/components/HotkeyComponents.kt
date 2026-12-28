package com.example.ui.components

import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isForwardPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.input.ConnectedPeripheral
import com.example.input.HotkeyAction
import com.example.input.HotkeyBinding
import com.example.input.HotkeyCaptureBridge
import com.example.input.InputTriggerType
import com.example.input.PeripheralKind
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.StudioBorderSubtle
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioVoid
import com.example.ui.theme.TallyAmber
import com.example.ui.theme.TallyCyan
import com.example.ui.theme.TallyEmerald
import com.example.ui.theme.TallyRed

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectedPeripheralsSummary(
    peripherals: List<ConnectedPeripheral>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioVoid)
            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = if (peripherals.isEmpty()) {
                "No external mouse or keyboard detected yet"
            } else {
                "${peripherals.size} input device(s) connected"
            },
            style = MonoMetricStyle.copy(fontWeight = FontWeight.Bold),
            color = if (peripherals.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else TallyEmerald
        )
        if (peripherals.isEmpty()) {
            Text(
                text = "Plug in a wired USB-OTG or pair a wireless Bluetooth mouse/keyboard anytime — hotkeys work right away.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                peripherals.forEach { dev ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioSurfaceElevated)
                            .border(1.dp, TallyCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (dev.kind == PeripheralKind.MOUSE) Icons.Rounded.Mouse else Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = TallyCyan,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${dev.name} (${dev.transportHint})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HotkeysPanelContent(
    peripherals: List<ConnectedPeripheral>,
    hotkeysEnabled: Boolean,
    bindings: Map<HotkeyAction, HotkeyBinding?>,
    onToggleEnabled: (Boolean) -> Unit,
    onBindAction: (HotkeyAction, HotkeyBinding?) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    var capturingAction by remember { mutableStateOf<HotkeyAction?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ConnectedPeripheralsSummary(peripherals = peripherals)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text("Enable Keyboard & Mouse Hotkeys", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Use OBS-style shortcuts & mouse side/middle buttons while controlling Studio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = hotkeysEnabled,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.testTag("hotkeys_enabled_switch")
            )
        }

        HotkeyAction.entries.forEach { action ->
            val currentBinding = bindings[action]
            HotkeyActionRow(
                action = action,
                binding = currentBinding,
                enabled = hotkeysEnabled,
                onStartCapture = {
                    capturingAction = action
                    HotkeyCaptureBridge.beginCapture(action) { act, combo ->
                        capturingAction = null
                        onBindAction(act, combo)
                    }
                },
                onClear = { onBindAction(action, null) }
            )
        }

        OutlinedButton(
            onClick = onResetDefaults,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("reset_hotkeys_button")
        ) {
            Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Reset to OBS Defaults", color = TallyCyan)
        }
    }

    capturingAction?.let { action ->
        CaptureHotkeyDialog(
            action = action,
            onAssignPreset = { binding ->
                HotkeyCaptureBridge.cancelCapture()
                capturingAction = null
                onBindAction(action, binding)
            },
            onCancel = {
                HotkeyCaptureBridge.cancelCapture()
                capturingAction = null
            }
        )
    }
}

@Composable
private fun HotkeyActionRow(
    action: HotkeyAction,
    binding: HotkeyBinding?,
    enabled: Boolean,
    onStartCapture: () -> Unit,
    onClear: () -> Unit
) {
    val isBound = binding != null
    val isMouse = binding?.triggerType == InputTriggerType.MOUSE_BUTTON

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = StudioVoid,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioBorderSubtle, RoundedCornerShape(10.dp))
            .pointerHoverIcon(PointerIcon.Hand)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = action.title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${action.category} • ${action.description}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                onClick = { if (enabled) onStartCapture() },
                shape = RoundedCornerShape(8.dp),
                color = if (isBound) MaterialTheme.colorScheme.primaryContainer else StudioSurfaceElevated,
                modifier = Modifier
                    .height(48.dp)
                    .border(
                        1.dp,
                        if (isBound && enabled) TallyCyan.copy(alpha = 0.7f) else StudioBorderSubtle,
                        RoundedCornerShape(8.dp)
                    )
                    .testTag("bind_hotkey_${action.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isBound) {
                        Icon(
                            imageVector = if (isMouse) Icons.Rounded.Mouse else Icons.Rounded.Keyboard,
                            contentDescription = null,
                            tint = TallyCyan,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = binding?.formatLabel() ?: "Bind Key",
                        style = MonoMetricStyle.copy(
                            fontSize = 11.sp,
                            fontWeight = if (isBound) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isBound) TallyCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isBound) {
                IconButton(
                    onClick = onClear,
                    enabled = enabled,
                    modifier = Modifier.testTag("clear_hotkey_${action.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Clear,
                        contentDescription = "Clear binding for ${action.title}",
                        tint = TallyRed.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun CaptureHotkeyDialog(
    action: HotkeyAction,
    onAssignPreset: (HotkeyBinding) -> Unit,
    onCancel: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    var noteText by remember {
        mutableStateOf("Press any key combo (e.g. F9, Ctrl+M) or click a mouse button (Middle, Right, Side 4/5).")
    }

    DisposableEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
        onDispose {
            HotkeyCaptureBridge.cancelCapture()
        }
    }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Bind \"${action.title}\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioVoid)
                        .border(1.5.dp, TallyCyan, RoundedCornerShape(12.dp))
                        .focusRequester(focusRequester)
                        .focusable()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Press) {
                                        val nativeBtn = event.buttons
                                        val hasModifier = event.keyboardModifiers.let {
                                            it.isCtrlPressed || it.isAltPressed || it.isShiftPressed || it.isMetaPressed
                                        }
                                        // Plain primary left-click is reserved for clicking buttons unless modified
                                        if (nativeBtn.isPrimaryPressed && !hasModifier &&
                                            !nativeBtn.isSecondaryPressed && !nativeBtn.isTertiaryPressed &&
                                            !nativeBtn.isBackPressed && !nativeBtn.isForwardPressed
                                        ) {
                                            noteText = "Left click requires Ctrl/Alt/Shift + Left Click, or use Right / Middle / Side mouse buttons."
                                        }
                                    }
                                }
                            }
                        }
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = TallyCyan, modifier = Modifier.size(22.dp))
                            Icon(Icons.Rounded.Mouse, contentDescription = null, tint = TallyEmerald, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Listening for Keyboard or Mouse…",
                            style = MaterialTheme.typography.titleSmall,
                            color = TallyCyan
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = noteText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = "Or tap a quick mouse button:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val quickMouseButtons = listOf(
                    "Middle Click" to MotionEvent.BUTTON_TERTIARY,
                    "Mouse Back (Btn 4)" to MotionEvent.BUTTON_BACK,
                    "Mouse Forward (Btn 5)" to MotionEvent.BUTTON_FORWARD,
                    "Right Click" to MotionEvent.BUTTON_SECONDARY
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickMouseButtons.forEach { (label, btnCode) ->
                        Surface(
                            onClick = {
                                onAssignPreset(
                                    HotkeyBinding(
                                        triggerType = InputTriggerType.MOUSE_BUTTON,
                                        code = btnCode
                                    )
                                )
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = StudioSurfaceElevated,
                            modifier = Modifier
                                .height(48.dp)
                                .border(1.dp, StudioBorderSubtle, RoundedCornerShape(8.dp))
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Text(label, style = MonoMetricStyle, color = TallyEmerald)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HotkeysModalSheet(
    peripherals: List<ConnectedPeripheral>,
    hotkeysEnabled: Boolean,
    bindings: Map<HotkeyAction, HotkeyBinding?>,
    onToggleEnabled: (Boolean) -> Unit,
    onBindAction: (HotkeyAction, HotkeyBinding?) -> Unit,
    onResetDefaults: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column {
                    Text("Mouse & Keyboard Key Bindings", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Control DualScreen like OBS Studio with any wired USB or wireless Bluetooth keyboard & mouse.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            item {
                HotkeysPanelContent(
                    peripherals = peripherals,
                    hotkeysEnabled = hotkeysEnabled,
                    bindings = bindings,
                    onToggleEnabled = onToggleEnabled,
                    onBindAction = onBindAction,
                    onResetDefaults = onResetDefaults
                )
            }
        }
    }
}
