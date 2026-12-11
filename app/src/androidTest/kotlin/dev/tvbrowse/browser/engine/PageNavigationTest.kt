package dev.tvbrowse.browser.engine

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_B_TEXT
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** T-1 and T-2 (brief §4.6): a typed address opens the page; Back follows TECH_SPEC §3.5 cases 1 and 2. */
@RunWith(AndroidJUnit4::class)
class PageNavigationTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun t1TypedAddressDisplaysThePage() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("a.html"))

            robot.waitForPageText(PAGE_A_TEXT)
        }
    }

    @Test
    fun addressWithQueryIsTypedAndLoadedWithoutShellExpansion() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("a.html?a=1&b=2&v=100%25"))
            robot.waitForPageText(PAGE_A_TEXT)
            assertEquals("\"?a=1&b=2&v=100%25\"", robot.evaluate("window.location.search"))
        }
    }

    @Test
    fun inputTextPreservesSpacesAndLiteralPercentS() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val text = "a %s & b"
            robot.typeText(text)
            assertEquals(text, robot.addressText())
        }
    }

    @Test
    fun t2BackWalksThePagesThenHomeThenLeavesTheApp() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(PAGE_A_TEXT)
            // The user's way (Lead review R-5 of #62, L6): D-pad to the link, then OK. A script click() has no user
            // activation, so Chromium's history intervention would make page A skippable (see #62).
            robot.moveCursorToElementWithDpad("to-b")
            robot.pressKey("DPAD_CENTER")
            robot.waitForPageText(PAGE_B_TEXT)
            assertEquals("canGoBack on page B after a remote click", true, robot.canGoBack())

            // Case 1: the WebView goes back.
            robot.pressKey("BACK")
            robot.waitForPageText(PAGE_A_TEXT)

            // Case 2: the first page has no history, so Back shows Home.
            robot.pressKey("BACK")
            robot.waitForHome()

            // Home: the app's callback is disabled and the system handles Back. Android 12+ moves a root launcher
            // Activity to the back (stopped) instead of finishing it; older versions finish it (destroyed).
            robot.pressKey("BACK")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !scenario.state.isAtLeast(Lifecycle.State.STARTED) }
        }
    }
}
