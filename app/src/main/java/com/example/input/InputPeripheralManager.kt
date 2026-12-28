package com.example.input

import android.content.Context
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PeripheralKind(val label: String) {
    KEYBOARD("Keyboard"),
    MOUSE("Mouse")
}

data class ConnectedPeripheral(
    val id: Int,
    val name: String,
    val kind: PeripheralKind,
    val transportHint: String
)

/**
 * Real-time detector for wired (USB-OTG) and wireless (Bluetooth / 2.4GHz dongle)
 * keyboards and mice using Android's InputManager.
 */
class InputPeripheralManager(context: Context) {
    private val inputManager = context.getSystemService(InputManager::class.java)

    private val _peripherals = MutableStateFlow<List<ConnectedPeripheral>>(emptyList())
    val peripherals: StateFlow<List<ConnectedPeripheral>> = _peripherals.asStateFlow()

    private val _deviceNotice = MutableStateFlow<String?>(null)
    val deviceNotice: StateFlow<String?> = _deviceNotice.asStateFlow()

    private var registered = false

    private val listener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            val prevIds = _peripherals.value.map { it.id }.toSet()
            val updated = refreshPeripherals()
            val added = updated.firstOrNull { it.id !in prevIds }
            if (added != null) {
                _deviceNotice.value = "${added.kind.label} connected: ${added.name}"
            }
        }

        override fun onInputDeviceRemoved(deviceId: Int) {
            val prev = _peripherals.value.firstOrNull { it.id == deviceId }
            refreshPeripherals()
            if (prev != null) {
                _deviceNotice.value = "${prev.kind.label} disconnected: ${prev.name}"
            }
        }

        override fun onInputDeviceChanged(deviceId: Int) {
            refreshPeripherals()
        }
    }

    init {
        register()
        refreshPeripherals()
    }

    private fun register() {
        if (registered || inputManager == null) return
        runCatching {
            inputManager.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
            registered = true
        }
    }

    fun consumeNotice() {
        _deviceNotice.value = null
    }

    fun refreshPeripherals(): List<ConnectedPeripheral> {
        val manager = inputManager ?: return emptyList()
        val ids = runCatching { manager.inputDeviceIds }.getOrDefault(IntArray(0))
        val detected = mutableListOf<ConnectedPeripheral>()

        for (id in ids) {
            val dev = runCatching { manager.getInputDevice(id) }.getOrNull() ?: continue
            if (dev.isVirtual) continue

            val isExternalFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                dev.isExternal
            } else {
                true
            }
            if (!isExternalFlag) continue

            val sources = dev.sources
            val hasMouse = (sources and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
            val hasAlphaKeyboard =
                (sources and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                    dev.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC

            val rawName = dev.name?.trim().orEmpty()
            val lower = rawName.lowercase()
            val transport = when {
                lower.contains("bluetooth") || lower.contains("bt") || lower.contains("ble") -> "Wireless"
                lower.contains("2.4g") || lower.contains("wireless") || lower.contains("logitech") -> "Wireless / USB"
                else -> "Wired / Wireless"
            }

            if (hasMouse) {
                detected.add(
                    ConnectedPeripheral(
                        id = dev.id,
                        name = rawName.ifBlank { "External Mouse" },
                        kind = PeripheralKind.MOUSE,
                        transportHint = transport
                    )
                )
            }
            if (hasAlphaKeyboard) {
                detected.add(
                    ConnectedPeripheral(
                        id = dev.id,
                        name = rawName.ifBlank { "External Keyboard" },
                        kind = PeripheralKind.KEYBOARD,
                        transportHint = transport
                    )
                )
            }
        }

        val sorted = detected.distinctBy { "${it.id}_${it.kind}" }.sortedBy { it.kind.ordinal }
        _peripherals.value = sorted
        return sorted
    }

    fun release() {
        if (registered && inputManager != null) {
            runCatching { inputManager.unregisterInputDeviceListener(listener) }
            registered = false
        }
    }
}
