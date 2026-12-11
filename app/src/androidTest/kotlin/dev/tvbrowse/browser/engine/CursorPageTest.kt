package dev.tvbrowse.browser.engine

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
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

    private companion object {
        const val CENTER_TOLERANCE_PX = 128f
    }
}
