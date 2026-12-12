package dev.tvbrowse.browser.engine

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

/** H-1 and L-2: native remote input is deferred on both page and focused chrome. */
@RunWith(AndroidJUnit4::class)
class HudInputTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun longOkTogglesHomeRowWithoutActivatingItOrReachingPage() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            openRemotePage()
            longOk()
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
            assertEquals("0", robot.evaluate("window.okDowns"))
            longOk()
            waitForPageFocus(scenario)
            assertFalse(robot.exists(BrowserTestTags.HUD_HOME))
            assertFalse(robot.exists(BrowserTestTags.ADDRESS_FIELD))
            assertEquals("0", robot.evaluate("window.okDowns"))
            robot.pressKey("DPAD_CENTER")
            robot.waitForPageText(PAGE_A_TEXT)
        }
    }

    @Test
    fun menuKeyTogglesAndLongOkOnFocusedHudButtonDoesNotClick() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            openRemotePage()
            robot.pressKey("MENU")
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
            robot.pressKey("MENU")
            waitForPageFocus(scenario)
            robot.pressKey("MENU")
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
            compose.onNodeWithTag(BrowserTestTags.HUD_BACK).performSemanticsAction(SemanticsActions.RequestFocus)
            robot.waitUntilFocused(BrowserTestTags.HUD_BACK)
            longOk()
            waitForPageFocus(scenario)
            assertFalse(robot.exists(BrowserTestTags.ADDRESS_FIELD))
            assertEquals("0", robot.evaluate("window.okDowns"))
        }
    }

    @Test
    fun hintEventuallyStopsAndDoesNotReappearInTheSession() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            openRemotePage()
            var seen = false
            var hidden = false
            repeat(4) {
                robot.pressKey("MENU")
                robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
                val visible = robot.exists(BrowserTestTags.HUD_HINT)
                if (visible) {
                    assertFalse("hint reappeared after its reveal budget", hidden)
                    seen = true
                } else {
                    hidden = true
                }
                robot.pressKey("MENU")
                compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.HUD_HOME) }
                waitForPageFocus(scenario)
            }
            assertTrue("the session never showed the hint", seen)
            assertTrue("the hint never exhausted its reveal budget", hidden)
        }
    }

    private fun openRemotePage() {
        robot.typeAddress(robot.pageUrl("w13-remote.html"))
        robot.waitForPageText("Remote key test page")
        compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.LOADING_PANEL) }
        robot.moveCursorToElementWithDpad("to-next")
    }

    private fun longOk() = robot.shell("input keyevent --longpress DPAD_CENTER")

    private fun waitForPageFocus(scenario: ActivityScenario<MainActivity>) {
        val focused = AtomicBoolean(false)
        compose.waitUntil(PAGE_TIMEOUT_MS) {
            scenario.onActivity { focused.set(it.engineSurface.hasPageFocus()) }
            focused.get()
        }
    }
}
