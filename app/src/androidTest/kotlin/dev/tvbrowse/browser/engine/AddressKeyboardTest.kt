package dev.tvbrowse.browser.engine

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

private const val KEYBOARD_TIMEOUT_MS = 10_000L

/**
 * W1.2.1 H-4 (founder Haier check, `reports/W1/evidence/W1.2/HAIER_CHECK.md` step 2): OK on the focused address
 * field opens the on-screen keyboard, and Home opens without it. `AddressKeyInputTest` types without the
 * on-screen keyboard; this test is the path a TV user without a keyboard takes.
 *
 * Preconditions, each with its own message so a failure names its cause:
 * - API 30+: the keyboard's visibility is read from the window insets (`WindowInsets.Type.ime()`); below API 30
 *   there is no reliable API, so the test is skipped there (API 26: NOT TESTED).
 * - An enabled input method; the emulator summary lists them (`ime list -s`). Without one, it is skipped.
 * - No hardware keyboard: Android keeps the on-screen keyboard hidden while one is attached, as on a TV with a
 *   plugged-in keyboard. The CI emulator must run without one, so this is an assertion, not a skip.
 */
@RunWith(AndroidJUnit4::class)
class AddressKeyboardTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun okOnTheFocusedAddressFieldShowsTheOnScreenKeyboard() {
        assumeTrue(
            "keyboard visibility needs API 30+ (WindowInsets.Type.ime())",
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R,
        )
        val methods = context.getSystemService(InputMethodManager::class.java).enabledInputMethodList
        assumeTrue("this emulator image has no enabled input method", methods.isNotEmpty())
        val config = context.resources.configuration
        assertFalse(
            "precondition: the emulator has a hardware keyboard (keyboard=${config.keyboard}, " +
                "hardKeyboardHidden=${config.hardKeyboardHidden}), so Android keeps the on-screen keyboard hidden",
            config.keyboard == Configuration.KEYBOARD_QWERTY &&
                config.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO,
        )
        robot.resetEngine()

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.waitForHome()
            robot.waitUntilFocused(BrowserTestTags.ADDRESS_FIELD)
            compose.waitForIdle()
            assertFalse("Home opened with the on-screen keyboard covering it", keyboardShown(scenario))

            robot.pressKey("DPAD_CENTER")

            runCatching { compose.waitUntil(KEYBOARD_TIMEOUT_MS) { keyboardShown(scenario) } }
            assertTrue(
                "OK (DPAD_CENTER) on the focused address field did not show the on-screen keyboard " +
                    "within $KEYBOARD_TIMEOUT_MS ms",
                keyboardShown(scenario),
            )
        }
    }

    private fun keyboardShown(scenario: ActivityScenario<MainActivity>): Boolean {
        val shown = AtomicBoolean(false)
        scenario.onActivity { activity ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val insets = activity.window.decorView.rootWindowInsets
                shown.set(insets?.isVisible(WindowInsets.Type.ime()) == true)
            }
        }
        return shown.get()
    }
}
