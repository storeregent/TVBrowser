package dev.tvbrowse.browser.engine

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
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

/** Platform setting: show the on-screen keyboard while a hardware keyboard is attached (set by emulator_smoke.sh). */
private const val SHOW_IME_WITH_HARD_KEYBOARD = "show_ime_with_hard_keyboard"

/**
 * W1.2.1 H-4 (founder Haier check, `reports/W1/evidence/W1.2/HAIER_CHECK.md` step 2): OK on the focused address
 * field opens the on-screen keyboard, and Home opens without it. `AddressKeyInputTest` types without the
 * on-screen keyboard; this test is the path a TV user without a keyboard takes.
 *
 * Preconditions, each with its own message so a failure names its cause:
 * - API 30+: the keyboard's visibility is read from the window insets (`WindowInsets.Type.ime()`); below API 30
 *   there is no reliable API, so the test is skipped there (API 26: NOT TESTED).
 * - An enabled input method; the emulator summary lists them (`ime list -s`). Without one, it is skipped.
 * - No hardware keyboard, or the platform setting `show_ime_with_hard_keyboard` = 1: Android keeps the
 *   on-screen keyboard hidden while a hardware keyboard is attached. The `tv_1080p` CI image reports one
 *   (Lead run 1 of #67), so `emulator_smoke.sh` sets the setting before the tests, and the keyboard behaves as on
 *   a TV without one. This is an assertion, not a skip, so a wrong setup can never pass as NOT TESTED.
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
        val hardwareKeyboard = config.keyboard == Configuration.KEYBOARD_QWERTY &&
            config.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
        // Read through the shell: apps targeting API 31+ may not read hidden Settings.Secure keys.
        val showWithHardKeyboard = robot.shell("settings get secure $SHOW_IME_WITH_HARD_KEYBOARD").trim()
        assertTrue(
            "precondition: the emulator has a hardware keyboard (keyboard=${config.keyboard}, " +
                "hardKeyboardHidden=${config.hardKeyboardHidden}) and $SHOW_IME_WITH_HARD_KEYBOARD is " +
                "'$showWithHardKeyboard', so Android keeps the on-screen keyboard hidden",
            !hardwareKeyboard || showWithHardKeyboard == "1",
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

    @Test
    fun okOnTheFocusedHudAddressFieldShowsTheKeyboard() {
        assumeTrue("keyboard visibility needs API 30+", Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        val methods = context.getSystemService(InputMethodManager::class.java).enabledInputMethodList
        assumeTrue("no enabled input method", methods.isNotEmpty())
        robot.assumeSupportedWebView()
        robot.resetEngine()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(BrowserRobot.PAGE_A_TEXT)
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.LOADING_PANEL) }
            robot.shell("input keyevent --longpress DPAD_CENTER")
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
            compose.onNodeWithTag(BrowserTestTags.HUD_URL).performSemanticsAction(SemanticsActions.RequestFocus)
            robot.waitUntilFocused(BrowserTestTags.HUD_URL)
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(KEYBOARD_TIMEOUT_MS) { keyboardShown(scenario) }
            assertTrue("OK on the HUD address field did not show the keyboard", keyboardShown(scenario))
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
