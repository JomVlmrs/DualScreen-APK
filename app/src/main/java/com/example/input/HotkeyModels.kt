package com.example.input

import android.view.KeyEvent
import android.view.MotionEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class HotkeyAction(
    val title: String,
    val description: String,
    val category: String
) {
    START_STOP_RECORDING("Start / Stop Recording", "Start or finish screen capture", "Recording"),
    PAUSE_RESUME_RECORDING("Pause / Resume Recording", "Pause or resume current recording", "Recording"),
    SAVE_REPLAY("Replay Buffer / Save Clip", "Start replay buffer or save instant clip", "Recording"),
    TOGGLE_MIC_MUTE("Mute / Unmute Mic", "Silence or restore microphone live", "Audio"),
    TOGGLE_FLOATING_WIDGET("Toggle Floating Widget", "Show or hide floating quick pill", "Workspace"),
    TOGGLE_STUDIO_MODE("Toggle Dual View", "Switch Single & Dual Preview/Live", "Workspace"),
    TRANSITION_SCENE("Transition Preview -> Live", "Run active scene transition effect", "Scenes"),
    NEXT_SCENE("Next Scene", "Switch to next scene in list", "Scenes"),
    PREV_SCENE("Previous Scene", "Switch to previous scene in list", "Scenes"),
    SWITCH_SCENE_1("Quick Scene 1", "Jump to your 1st scene", "Scenes"),
    SWITCH_SCENE_2("Quick Scene 2", "Jump to your 2nd scene", "Scenes"),
    SWITCH_SCENE_3("Quick Scene 3", "Jump to your 3rd scene", "Scenes"),
    TAKE_SNAPSHOT("Take Snapshot", "Save PNG screenshot to Pictures", "Capture")
}

enum class InputTriggerType {
    KEYBOARD,
    MOUSE_BUTTON
}

data class HotkeyBinding(
    val triggerType: InputTriggerType,
    val code: Int,
    val ctrl: Boolean = false,
    val alt: Boolean = false,
    val shift: Boolean = false,
    val meta: Boolean = false
) {
    fun formatLabel(): String {
        val parts = mutableListOf<String>()
        if (ctrl) parts.add("Ctrl")
        if (alt) parts.add("Alt")
        if (shift) parts.add("Shift")
        if (meta) parts.add("Super")

        val keyName = when (triggerType) {
            InputTriggerType.KEYBOARD -> formatKeyCodeName(code)
            InputTriggerType.MOUSE_BUTTON -> formatMouseButtonName(code)
        }
        parts.add(keyName)
        return parts.joinToString(" + ")
    }

    fun matchesKeyEvent(event: KeyEvent): Boolean {
        if (triggerType != InputTriggerType.KEYBOARD) return false
        if (event.keyCode != code) return false
        return ctrl == event.isCtrlPressed &&
            alt == event.isAltPressed &&
            shift == event.isShiftPressed &&
            meta == event.isMetaPressed
    }

    fun matchesMouseButton(button: Int, metaState: Int): Boolean {
        if (triggerType != InputTriggerType.MOUSE_BUTTON) return false
        if (button != code) return false
        val isCtrl = (metaState and KeyEvent.META_CTRL_ON) != 0
        val isAlt = (metaState and KeyEvent.META_ALT_ON) != 0
        val isShift = (metaState and KeyEvent.META_SHIFT_ON) != 0
        val isMeta = (metaState and KeyEvent.META_META_ON) != 0
        return ctrl == isCtrl && alt == isAlt && shift == isShift && meta == isMeta
    }

    fun encode(): String {
        val typeCode = if (triggerType == InputTriggerType.KEYBOARD) "K" else "M"
        return "$typeCode:${if (ctrl) 1 else 0}:${if (alt) 1 else 0}:${if (shift) 1 else 0}:${if (meta) 1 else 0}:$code"
    }

    companion object {
        fun decode(raw: String): HotkeyBinding? {
            if (raw.isBlank() || raw == "NONE") return null
            val tokens = raw.split(":")
            if (tokens.size != 6) return null
            val type = when (tokens[0]) {
                "K" -> InputTriggerType.KEYBOARD
                "M" -> InputTriggerType.MOUSE_BUTTON
                else -> return null
            }
            val code = tokens[5].toIntOrNull() ?: return null
            return HotkeyBinding(
                triggerType = type,
                ctrl = tokens[1] == "1",
                alt = tokens[2] == "1",
                shift = tokens[3] == "1",
                meta = tokens[4] == "1",
                code = code
            )
        }

        fun isModifierKeyCode(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_CTRL_LEFT ||
                keyCode == KeyEvent.KEYCODE_CTRL_RIGHT ||
                keyCode == KeyEvent.KEYCODE_ALT_LEFT ||
                keyCode == KeyEvent.KEYCODE_ALT_RIGHT ||
                keyCode == KeyEvent.KEYCODE_SHIFT_LEFT ||
                keyCode == KeyEvent.KEYCODE_SHIFT_RIGHT ||
                keyCode == KeyEvent.KEYCODE_META_LEFT ||
                keyCode == KeyEvent.KEYCODE_META_RIGHT ||
                keyCode == KeyEvent.KEYCODE_CAPS_LOCK ||
                keyCode == KeyEvent.KEYCODE_NUM_LOCK ||
                keyCode == KeyEvent.KEYCODE_SCROLL_LOCK
        }

        fun formatKeyCodeName(keyCode: Int): String {
            return when (keyCode) {
                KeyEvent.KEYCODE_SPACE -> "Space"
                KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "Enter"
                KeyEvent.KEYCODE_ESCAPE -> "Esc"
                KeyEvent.KEYCODE_TAB -> "Tab"
                KeyEvent.KEYCODE_DEL -> "Backspace"
                KeyEvent.KEYCODE_FORWARD_DEL -> "Delete"
                KeyEvent.KEYCODE_DPAD_LEFT -> "Left"
                KeyEvent.KEYCODE_DPAD_RIGHT -> "Right"
                KeyEvent.KEYCODE_DPAD_UP -> "Up"
                KeyEvent.KEYCODE_DPAD_DOWN -> "Down"
                KeyEvent.KEYCODE_FORWARD -> "Mouse Forward"
                KeyEvent.KEYCODE_BACK -> "Mouse Back"
                else -> {
                    val raw = KeyEvent.keyCodeToString(keyCode)
                        .removePrefix("KEYCODE_")
                        .replace('_', ' ')
                    if (raw.length == 1) raw.uppercase()
                    else raw.lowercase().replaceFirstChar { it.uppercase() }
                }
            }
        }

        fun formatMouseButtonName(button: Int): String {
            return when (button) {
                MotionEvent.BUTTON_PRIMARY -> "Mouse Left"
                MotionEvent.BUTTON_SECONDARY -> "Mouse Right"
                MotionEvent.BUTTON_TERTIARY -> "Middle Click"
                MotionEvent.BUTTON_BACK -> "Mouse Back (Btn 4)"
                MotionEvent.BUTTON_FORWARD -> "Mouse Forward (Btn 5)"
                else -> "Mouse Btn $button"
            }
        }
    }
}

object HotkeyCodec {
    fun defaultBindings(): Map<HotkeyAction, HotkeyBinding?> = mapOf(
        HotkeyAction.START_STOP_RECORDING to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_F9),
        HotkeyAction.PAUSE_RESUME_RECORDING to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_F10),
        HotkeyAction.SAVE_REPLAY to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_F11),
        HotkeyAction.TAKE_SNAPSHOT to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_F12),
        HotkeyAction.TOGGLE_MIC_MUTE to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_M, ctrl = true),
        HotkeyAction.TOGGLE_FLOATING_WIDGET to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_W, ctrl = true),
        HotkeyAction.TOGGLE_STUDIO_MODE to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_D, ctrl = true),
        HotkeyAction.TRANSITION_SCENE to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_SPACE, ctrl = true),
        HotkeyAction.NEXT_SCENE to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_DPAD_RIGHT, ctrl = true),
        HotkeyAction.PREV_SCENE to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_DPAD_LEFT, ctrl = true),
        HotkeyAction.SWITCH_SCENE_1 to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_F1),
        HotkeyAction.SWITCH_SCENE_2 to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_F2),
        HotkeyAction.SWITCH_SCENE_3 to HotkeyBinding(InputTriggerType.KEYBOARD, KeyEvent.KEYCODE_F3)
    )

    fun serialize(bindings: Map<HotkeyAction, HotkeyBinding?>): String {
        return HotkeyAction.entries.joinToString(";") { action ->
            val encoded = bindings[action]?.encode() ?: "NONE"
            "${action.name}=$encoded"
        }
    }

    fun deserialize(raw: String): Map<HotkeyAction, HotkeyBinding?> {
        if (raw.isBlank()) return defaultBindings()
        val result = defaultBindings().toMutableMap()
        raw.split(";").forEach { entry ->
            val idx = entry.indexOf('=')
            if (idx > 0) {
                val actionName = entry.substring(0, idx)
                val valueRaw = entry.substring(idx + 1)
                val action = runCatching { HotkeyAction.valueOf(actionName) }.getOrNull() ?: return@forEach
                result[action] = HotkeyBinding.decode(valueRaw)
            }
        }
        return result
    }
}

/**
 * Coordinates live Activity-level KeyEvent / Mouse MotionEvent capture while
 * an OBS-style Hotkey bind dialog is active, plus text-input focus awareness.
 */
object HotkeyCaptureBridge {
    private val _capturingAction = MutableStateFlow<HotkeyAction?>(null)
    val capturingAction: StateFlow<HotkeyAction?> = _capturingAction.asStateFlow()

    @Volatile
    var isTextInputFocused: Boolean = false

    private var onCapturedCallback: ((HotkeyAction, HotkeyBinding) -> Unit)? = null

    fun beginCapture(action: HotkeyAction, onCaptured: (HotkeyAction, HotkeyBinding) -> Unit) {
        onCapturedCallback = onCaptured
        _capturingAction.value = action
    }

    fun cancelCapture() {
        _capturingAction.value = null
        onCapturedCallback = null
    }

    fun deliverCapturedBinding(binding: HotkeyBinding): Boolean {
        val action = _capturingAction.value ?: return false
        val cb = onCapturedCallback
        _capturingAction.value = null
        onCapturedCallback = null
        cb?.invoke(action, binding)
        return true
    }
}
