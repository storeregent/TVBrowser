package dev.tvbrowse.browser.feature.browser

import android.view.KeyEvent

/** What reaches the Home address field (W1.2.1, `reports/W1/evidence/W1.2/HAIER_CHECK.md` step 2). */
internal sealed interface AddressInput {
    /** A key event; [fromAlphabeticKeyboard] is true for a phone, Bluetooth or USB keyboard, false for a remote. */
    data class Key(
        val keyCode: Int,
        val down: Boolean,
        val repeatCount: Int,
        val fromAlphabeticKeyboard: Boolean,
    ) : AddressInput

    /** The on-screen keyboard's action key (Go). */
    data object KeyboardAction : AddressInput
}

internal enum class AddressKeyAction {
    /** Open the on-screen keyboard, or show it again after Back hid it. */
    OpenKeyboard,

    /** Open the typed address. */
    Submit,

    /** The up event or a repeat of a handled key: nothing happens, and the field does not see it. */
    Consume,

    /** Not ours: the text field and the focus system handle it (letters, delete, D-pad moves). */
    PassThrough,
}

/**
 * The key rule of the address field (W1.2.1 H-1, H-2), pure so the JVM tests cover every branch:
 * - OK (DPAD_CENTER) opens the on-screen keyboard. It never submits: on a remote it is the only "select" key.
 * - ENTER and NUMPAD_ENTER from a remote also open the keyboard, until it has been opened; then they submit.
 * - ENTER and NUMPAD_ENTER from an alphabetic keyboard (a phone used as a keyboard, Bluetooth, USB) submit.
 * - The on-screen keyboard's Go key submits.
 * One press is one action: up events and repeats of these keys are consumed.
 */
internal object AddressFieldKeys {
    private val enterKeys = setOf(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)

    fun decide(input: AddressInput, keyboardOpened: Boolean): AddressKeyAction = when (input) {
        AddressInput.KeyboardAction -> AddressKeyAction.Submit
        is AddressInput.Key -> decideKey(input, keyboardOpened)
    }

    private fun decideKey(key: AddressInput.Key, keyboardOpened: Boolean): AddressKeyAction {
        val handled = key.keyCode == KeyEvent.KEYCODE_DPAD_CENTER || key.keyCode in enterKeys
        return when {
            !handled -> AddressKeyAction.PassThrough
            !key.down || key.repeatCount > 0 -> AddressKeyAction.Consume
            key.keyCode == KeyEvent.KEYCODE_DPAD_CENTER -> AddressKeyAction.OpenKeyboard
            key.fromAlphabeticKeyboard || keyboardOpened -> AddressKeyAction.Submit
            else -> AddressKeyAction.OpenKeyboard
        }
    }
}
