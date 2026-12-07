package dev.tvbrowse.browser.engine

import androidx.compose.ui.test.hasText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_B_TEXT
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** I-1: the debug strip exposes the WebView's history state, including after a remote Back. */
@RunWith(AndroidJUnit4::class)
class BackDiagnosticsTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun stripTracksHistoryOnNavigationAndBack() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.waitForHome()
            robot.waitUntilFocused(BrowserTestTags.ADDRESS_FIELD)
            robot.shell("input text ${robot.pageUrl("a.html")}")
            robot.pressKey("ENTER")
            robot.waitForPageText(PAGE_A_TEXT)
            waitForStrip("Back: canGoBack=false · history 1/1 · 10.0.2.2")

            robot.focusPageElementWithDpad("to-b")
            robot.pressKey("DPAD_CENTER")
            robot.waitForPageText(PAGE_B_TEXT)
            waitForStrip("Back: canGoBack=true · history 2/2 · 10.0.2.2")

            robot.pressKey("BACK")
            robot.waitForPageText(PAGE_A_TEXT)
            waitForStrip("Back: canGoBack=false · history 1/2 · 10.0.2.2")
        }
    }

    private fun waitForStrip(text: String) {
        compose.waitUntil(PAGE_TIMEOUT_MS) {
            compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
