package dev.tvbrowse.browser.feature.browser

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

/** W1.2.1 H-1 / H-2: which key opens the on-screen keyboard and which submits the address. */
class AddressFieldKeysTest {
    private fun down(keyCode: Int, fromKeyboard: Boolean, repeat: Int = 0) =
        AddressInput.Key(keyCode = keyCode, down = true, repeatCount = repeat, fromAlphabeticKeyboard = fromKeyboard)

    private fun up(keyCode: Int, fromKeyboard: Boolean) =
        AddressInput.Key(keyCode = keyCode, down = false, repeatCount = 0, fromAlphabeticKeyboard = fromKeyboard)

    @Test
    fun okOnTheRemoteOpensTheKeyboard() {
        assertEquals(
            AddressKeyAction.OpenKeyboard,
            AddressFieldKeys.decide(down(KeyEvent.KEYCODE_DPAD_CENTER, fromKeyboard = false), keyboardOpened = false),
        )
    }

    @Test
    fun okAgainShowsTheKeyboardAgainAndNeverSubmits() {
        // After Back hid the keyboard, OK brings it back; OK is never "submit".
        assertEquals(
            AddressKeyAction.OpenKeyboard,
            AddressFieldKeys.decide(down(KeyEvent.KEYCODE_DPAD_CENTER, fromKeyboard = false), keyboardOpened = true),
        )
        assertEquals(
            AddressKeyAction.OpenKeyboard,
            AddressFieldKeys.decide(down(KeyEvent.KEYCODE_DPAD_CENTER, fromKeyboard = true), keyboardOpened = true),
        )
    }

    @Test
    fun enterFromARemoteOpensTheKeyboardFirst() {
        for (code in listOf(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)) {
            assertEquals(
                "key $code",
                AddressKeyAction.OpenKeyboard,
                AddressFieldKeys.decide(down(code, fromKeyboard = false), keyboardOpened = false),
            )
        }
    }

    @Test
    fun enterFromARemoteSubmitsOnceTheKeyboardWasOpened() {
        for (code in listOf(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)) {
            assertEquals(
                "key $code",
                AddressKeyAction.Submit,
                AddressFieldKeys.decide(down(code, fromKeyboard = false), keyboardOpened = true),
            )
        }
    }

    @Test
    fun enterFromAnAlphabeticKeyboardAlwaysSubmits() {
        // A phone or Bluetooth keyboard: Enter is "go", with or without the on-screen keyboard.
        for (code in listOf(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)) {
            for (opened in listOf(false, true)) {
                assertEquals(
                    "key $code, keyboard opened $opened",
                    AddressKeyAction.Submit,
                    AddressFieldKeys.decide(down(code, fromKeyboard = true), keyboardOpened = opened),
                )
            }
        }
    }

    @Test
    fun theOnScreenKeyboardGoKeySubmits() {
        for (opened in listOf(false, true)) {
            assertEquals(
                "keyboard opened $opened",
                AddressKeyAction.Submit,
                AddressFieldKeys.decide(AddressInput.KeyboardAction, keyboardOpened = opened),
            )
        }
    }

    @Test
    fun keyUpAndRepeatsOfTheHandledKeysAreConsumedWithoutAction() {
        // One press, one action: a held OK or Enter must not submit twice, and the field must not see the rest.
        for (code in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER)) {
            assertEquals(
                "up $code",
                AddressKeyAction.Consume,
                AddressFieldKeys.decide(up(code, fromKeyboard = true), keyboardOpened = true),
            )
            assertEquals(
                "repeat $code",
                AddressKeyAction.Consume,
                AddressFieldKeys.decide(down(code, fromKeyboard = true, repeat = 1), keyboardOpened = true),
            )
        }
    }

    @Test
    fun otherKeysGoToTheFieldAndTheFocusSystem() {
        val others = listOf(
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_A,
            KeyEvent.KEYCODE_DEL,
            KeyEvent.KEYCODE_SPACE,
        )
        for (code in others) {
            assertEquals(
                "key $code",
                AddressKeyAction.PassThrough,
                AddressFieldKeys.decide(down(code, fromKeyboard = false), keyboardOpened = false),
            )
        }
    }
}
