package dev.tvbrowse.browser.debug

import android.view.InputDevice
import android.view.KeyEvent

/**
 * One line about a key event for the debug strip (W1.2.1 H-3), for example
 * `KEYCODE_DPAD_CENTER down · source DPAD|KEYBOARD · non-alphabetic keyboard · device "Remote" (id 7)`.
 * The keyboard type decides how Enter acts on the address field (`AddressFieldKeys`).
 */
internal object KeyEventDescription {
    private val sources = listOf(
        InputDevice.SOURCE_KEYBOARD to "KEYBOARD",
        InputDevice.SOURCE_DPAD to "DPAD",
        InputDevice.SOURCE_GAMEPAD to "GAMEPAD",
        InputDevice.SOURCE_JOYSTICK to "JOYSTICK",
        InputDevice.SOURCE_HDMI to "HDMI",
        InputDevice.SOURCE_MOUSE to "MOUSE",
        InputDevice.SOURCE_TOUCHSCREEN to "TOUCHSCREEN",
        InputDevice.SOURCE_TOUCHPAD to "TOUCHPAD",
        InputDevice.SOURCE_TRACKBALL to "TRACKBALL",
        InputDevice.SOURCE_STYLUS to "STYLUS",
        InputDevice.SOURCE_ROTARY_ENCODER to "ROTARY_ENCODER",
    )

    fun describe(event: KeyEvent): String {
        val action = when (event.action) {
            KeyEvent.ACTION_DOWN -> if (event.repeatCount > 0) "down (repeat ${event.repeatCount})" else "down"
            KeyEvent.ACTION_UP -> "up"
            else -> "action ${event.action}"
        }
        val sourceNames = sources.filter { (flag, _) -> (event.source and flag) == flag }.map { it.second }
        val source = sourceNames.joinToString("|").ifEmpty { "unknown" } + " (0x${Integer.toHexString(event.source)})"
        val device = event.device
        val keyboard = when (device?.keyboardType) {
            InputDevice.KEYBOARD_TYPE_ALPHABETIC -> "alphabetic keyboard"
            InputDevice.KEYBOARD_TYPE_NON_ALPHABETIC -> "non-alphabetic keyboard"
            null -> "no device"
            else -> "no keyboard"
        }
        val deviceText = device?.let { "device \"${it.name}\" (id ${it.id})" } ?: "device id ${event.deviceId}"
        return "${KeyEvent.keyCodeToString(event.keyCode)} $action · source $source · $keyboard · $deviceText"
    }
}
