package dev.tvbrowse.browser.engine

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** Exercises the real browser UI with the same native remote events used by the regression suite. */
@RunWith(AndroidJUnit4::class)
class CursorPageTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun t26PageOpensWithCenteredCursorAndHeldRightMovesInsideScreen() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(PAGE_A_TEXT)
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            val cursor = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
            assertTrue("cursor begins near the page centre", abs(cursor.center.x - root.center.x) < CENTER_TOLERANCE_PX)
            assertTrue("cursor begins near the page centre", abs(cursor.center.y - root.center.y) < CENTER_TOLERANCE_PX)
            robot.shell("input keyevent --longpress DPAD_RIGHT")
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                val x = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot.center.x
                x > cursor.center.x
            }
            val moved = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            assertTrue("cursor remains within screen", moved.right <= root.right && moved.left >= root.left)
        }
    }

    @Test
    fun t27ShortPressTargetsCloseAndOkGeneratesOneClick() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("cursor-controls.html"))
            robot.waitForPageText("Cursor controls test")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            robot.pressKey("DPAD_RIGHT")
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                val clicks = robot.evaluate(
                    "window.cursorEvents.filter(e => e.type === 'click' && e.target === 'close').length",
                )
                clicks == "1"
            }
            assertEquals("1", robot.evaluate("window.cursorEvents.filter(e => e.type === 'click').length"))
        }
    }

    @Test
    fun t28ClickTextOpensKeyboardAndEnterSubmits() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.typeAddress(robot.pageUrl("cursor-text.html"))
            robot.waitForPageText("Cursor text test")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                var shown = false
                scenario.onActivity { activity ->
                    shown = ViewCompat.getRootWindowInsets(activity.window.decorView)
                        ?.isVisible(WindowInsetsCompat.Type.ime()) == true
                }
                shown
            }
            robot.shell("input text tvbrowse")
            robot.pressKey("ENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.evaluate("window.cursorSubmitted") == "true" }
            assertEquals("\"tvbrowse\"", robot.evaluate("document.getElementById('text').value"))
        }
    }

    @Test
    fun t29IdleCursorWakesWithoutMovingOrSendingAKeyToThePage() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("cursor-controls.html"))
            robot.waitForPageText("Cursor controls test")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            val before = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.CURSOR) }
            robot.pressKey("DPAD_RIGHT")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            val after = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            assertEquals(before.center.x, after.center.x, 0.5f)
            assertEquals(before.center.y, after.center.y, 0.5f)
            assertEquals("0", robot.evaluate("window.cursorEvents.filter(e => e.type === 'keydown').length"))
        }
    }

    @Test
    fun t30MouseEventHidesTheVirtualCursor() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("cursor-controls.html"))
            robot.waitForPageText("Cursor controls test")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
            robot.shell("input mouse tap ${root.center.x.toInt()} ${root.center.y.toInt()}")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.CURSOR) }
        }
    }

    private companion object {
        const val CENTER_TOLERANCE_PX = 128f
    }
}
