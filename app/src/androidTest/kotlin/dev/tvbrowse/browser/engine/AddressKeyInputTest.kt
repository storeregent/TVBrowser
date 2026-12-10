package dev.tvbrowse.browser.engine

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.core.engine.WebViewStatus
import dev.tvbrowse.browser.core.engine.WebViewVersionPolicy
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import dev.tvbrowse.browser.feature.browser.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Lead review R-1 of #62 (W0 lesson L6: the acceptance uses the path the user uses). An address is entered with
 * key events only, all through the input dispatcher as from a remote or a keyboard; no semantics action, no
 * `performTextReplacement`: Home opens with the address field focused; Down reaches the Settings dock and Up
 * returns to the field. Typed keys (`input text`, the same path as T-8) reach it, and Enter is its Go action.
 *
 * OK (DPAD_CENTER) is not pressed here: it opens the on-screen keyboard, which then receives the D-pad, OK and
 * Enter keys itself, and typing on it depends on the keyboard app of each device (founder check on the TV).
 *
 * Runs on every API level: a supported WebView shows the page; an older one shows "Please update Android System
 * WebView" (NFR-12), so API 26 also proves the key path.
 */
@RunWith(AndroidJUnit4::class)
class AddressKeyInputTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)

    @Test
    fun focusTimeoutReportsExpectedAndActualFocus() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.waitForHome()
            robot.waitUntilFocused(BrowserTestTags.ADDRESS_FIELD)
            val error = runCatching { robot.waitUntilFocused(MISSING_TAG, DIAGNOSTIC_TIMEOUT_MS) }.exceptionOrNull()
            assertTrue("expected a descriptive timeout", error is AssertionError)
            assertTrue("expected target missing: ${error?.message}", error?.message?.contains(MISSING_TAG) == true)
            assertTrue(
                "focused node missing: ${error?.message}",
                error?.message?.contains(BrowserTestTags.ADDRESS_FIELD) == true,
            )
        }
    }

    @Test
    fun keyEventsOnlyEnterAnAddressAndEnterOpensIt() {
        robot.resetEngine()
        val status = WebViewVersionPolicy.decide(robot.webViewVersion)
        val url = robot.pageUrl("a.html")
        ActivityScenario.launch(MainActivity::class.java).use {
            if (status !is WebViewStatus.Supported) {
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.MESSAGE) }
                val context = InstrumentationRegistry.getInstrumentation().targetContext
                val message = if (status is WebViewStatus.TooOld) {
                    R.string.message_webview_too_old
                } else {
                    R.string.message_webview_missing
                }
                compose.onNodeWithTag(BrowserTestTags.MESSAGE).assertTextEquals(context.getString(message))
                assertNull(robot.liveWebViewId())
                return@use
            }
            robot.waitForHome()
            robot.waitUntilFocused(BrowserTestTags.ADDRESS_FIELD)
            robot.pressKey("DPAD_DOWN")
            robot.waitUntilFocused("home_settings")
            robot.pressKey("DPAD_UP")
            robot.waitUntilFocused(BrowserTestTags.ADDRESS_FIELD)

            robot.shell("input text $url")
            robot.waitForAddressText(url)
            assertEquals("typed keys in the address field", url, robot.addressText())
            robot.pressKey("ENTER")

            robot.waitForPageText(BrowserRobot.PAGE_A_TEXT)
            assertNotNull(robot.liveWebViewId())
        }
    }

    private companion object {
        const val MISSING_TAG = "diagnostic_missing_focus"
        const val DIAGNOSTIC_TIMEOUT_MS = 500L
    }
}
