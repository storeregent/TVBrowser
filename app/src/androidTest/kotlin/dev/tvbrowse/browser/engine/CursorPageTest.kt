package dev.tvbrowse.browser.engine

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.debug.DebugHooks
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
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
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(PAGE_A_TEXT)
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            val cursor = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
            assertTrue("cursor begins near the page centre", abs(cursor.center.x - root.center.x) < CENTER_TOLERANCE_PX)
            assertTrue("cursor begins near the page centre", abs(cursor.center.y - root.center.y) < CENTER_TOLERANCE_PX)
            var density = 0f
            scenario.onActivity { density = it.resources.displayMetrics.density }
            val safeX = 8f * density
            val safeY = 8f * density
            withHeldKey(KeyEvent.KEYCODE_DPAD_RIGHT) {
                compose.waitUntil(CURSOR_EDGE_TIMEOUT_MS) {
                    val bounds = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
                    bounds.left + bounds.width * 5.5f / 24f >= root.right - safeX - 1f
                }
            }
            val moved = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            assertTrue("holding right moves the cursor", moved.center.x > cursor.center.x)
            val hotX = moved.left + moved.width * 5.5f / 24f
            val hotY = moved.top + moved.height * 3.8f / 24f
            assertTrue("hot spot remains inside horizontal cursor wall", hotX in root.left + safeX..root.right - safeX)
            assertTrue("hot spot remains inside vertical cursor wall", hotY in root.top + safeY..root.bottom - safeY)
        }
    }

    @Test
    fun t27ShortPressTargetsCloseAndOkGeneratesOneClick() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("cursor-controls.html"))
            robot.waitForPageText("Cursor controls test")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            robot.moveCursorToElementWithDpad("close")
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
    fun t27OriginalI2CornerCloseReceivesExactlyOneClick() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("i2-pointer.html"))
            robot.waitForPageText("I-2 pointer investigation")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            robot.moveCursorToElementWithDpad("close")
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                robot.evaluate("window.i2Events.filter(e => e.type === 'click' && e.target === 'close').length") == "1"
            }
            assertEquals("1", robot.evaluate("window.i2Events.filter(e => e.type === 'click').length"))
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
            robot.pressKey("DPAD_UP") // Reset the idle deadline before measuring it.
            val before = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            val start = SystemClock.uptimeMillis()
            compose.waitUntil(IDLE_TEST_TIMEOUT_MS) { !robot.exists(BrowserTestTags.CURSOR) }
            val elapsed = SystemClock.uptimeMillis() - start
            assertTrue("cursor hid prematurely after $elapsed ms", elapsed >= IDLE_EARLIEST_MS)
            robot.pressKey("DPAD_RIGHT")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            val after = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            assertEquals(before.center.x, after.center.x, 0.5f)
            assertEquals(before.center.y, after.center.y, 0.5f)
            assertEquals("0", robot.evaluate("window.cursorEvents.filter(e => e.type === 'keydown').length"))
        }
    }

    @Test
    fun fullscreenCustomViewUsesShortIdleTimeoutAndBackExits() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.typeAddress(robot.pageUrl("cursor-controls.html"))
            robot.waitForPageText("Cursor controls test")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            robot.pressKey("DPAD_UP")
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val hooks = DebugHooks.from(instrumentation.targetContext).webViewTestHooks()
            var priorCallbacks = 0
            instrumentation.runOnMainSync {
                priorCallbacks = hooks.testFullscreenHiddenCallbacks()
                hooks.showTestFullscreenView()
            }
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            compose.waitUntil(FULLSCREEN_TIMEOUT_MS) { !robot.exists(BrowserTestTags.CURSOR) }
            robot.pressKey("DPAD_RIGHT")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            robot.pressKey("BACK")
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                var active = true
                scenario.onActivity { active = hooks.testFullscreenActive() }
                !active
            }
            instrumentation.runOnMainSync { assertEquals(priorCallbacks + 1, hooks.testFullscreenHiddenCallbacks()) }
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

    @Test
    fun t31HeldDownScrollsThePageAndAHitTestedInnerBox() {
        for (inner in listOf(false, true)) {
            ActivityScenario.launch(MainActivity::class.java).use {
                val suffix = if (inner) "?inner=1" else ""
                robot.typeAddress(robot.pageUrl("cursor-scroll.html$suffix"))
                robot.waitForPageText("Cursor scroll test")
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
                withHeldKey(KeyEvent.KEYCODE_DPAD_DOWN) {
                    compose.waitUntil(SCROLL_TIMEOUT_MS) {
                        val condition = if (inner) {
                            "document.getElementById('inner').scrollTop > 0"
                        } else {
                            "window.scrollY + innerHeight >= document.documentElement.scrollHeight - 2"
                        }
                        robot.evaluate(condition) == "true"
                    }
                }
            }
        }
    }

    @Test
    fun t32FreshUpAtTopShowsHudAndDownOrBackRestoresCursorWithoutDomFocus() {
        for (exitKey in listOf("DPAD_DOWN", "BACK")) {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                robot.typeAddress(robot.pageUrl("a.html"))
                robot.waitForPageText(PAGE_A_TEXT)
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
                pushToTopWall(scenario)
                val before = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
                robot.pressKey("DPAD_UP")
                robot.waitUntilFocused(BrowserTestTags.HUD_BACK)
                compose.onNodeWithTag(BrowserTestTags.HUD_BACK).assertIsFocused()
                robot.pressKey(exitKey)
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
                assertTrue("HUD is hidden", !robot.exists(BrowserTestTags.HUD))
                val after = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
                assertEquals(before.center.x, after.center.x, 0.5f)
                assertEquals(before.center.y, after.center.y, 0.5f)
                assertEquals("true", robot.evaluate("document.activeElement === document.body"))
            }
        }
    }

    @Test
    fun dpadDuringLoadingDoesNotFocusPageLinks() {
        ActivityScenario.launch(MainActivity::class.java).use {
            serverGet("i1-reset")
            try {
                robot.typeAddress(robot.pageUrl("i1-pending"))
                compose.waitUntil(PAGE_TIMEOUT_MS) { serverGet("i1-pending-state") == "pending" }
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.LOADING_PANEL) }
                robot.pressKey("DPAD_DOWN")
                robot.pressKey("DPAD_RIGHT")
                assertEquals("true", robot.evaluate("document.activeElement === document.body"))
            } finally {
                serverGet("i1-release")
            }
        }
    }

    private fun pushToTopWall(scenario: ActivityScenario<MainActivity>) {
        var density = 0f
        scenario.onActivity { density = it.resources.displayMetrics.density }
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        withHeldKey(KeyEvent.KEYCODE_DPAD_UP) {
            compose.waitUntil(CURSOR_EDGE_TIMEOUT_MS) {
                val bounds = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
                bounds.top + bounds.height * 3.8f / 24f <= root.top + 8f * density + 1f
            }
        }
    }

    private fun serverGet(path: String): String {
        val connection = URL(robot.pageUrl(path)).openConnection() as HttpURLConnection
        connection.connectTimeout = 2_000
        connection.readTimeout = 2_000
        return try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    @Test
    fun topWallScrollsFullViewportInnerBoxBeforeHudTakesFocus() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("cursor-inner-full.html"))
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                robot.evaluate("document.getElementById('inner')?.scrollTop > 0") == "true"
            }
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            withHeldKey(KeyEvent.KEYCODE_DPAD_UP) {
                compose.waitUntil(SCROLL_TIMEOUT_MS) {
                    val inner = robot.evaluate("document.getElementById('inner').scrollTop")
                    if (inner != "0") {
                        assertTrue("HUD must not steal an inner scroll", robot.exists(BrowserTestTags.CURSOR))
                    }
                    inner == "0"
                }
            }
            withHeldKey(KeyEvent.KEYCODE_DPAD_UP) { robot.waitUntilFocused(BrowserTestTags.HUD_BACK) }
        }
    }

    @Test
    fun scrollModeShowsLabelAndOkRestoresCursorAtLastPosition() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("cursor-controls.html"))
            robot.waitForPageText("Cursor controls test")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            val before = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            robot.pressKey("MENU")
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
            compose.onNodeWithTag("hud_input_mode").performSemanticsAction(SemanticsActions.RequestFocus)
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.SCROLL_MODE_LABEL) }
            assertTrue("Scroll mode hides cursor", !robot.exists(BrowserTestTags.CURSOR))
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            val after = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            assertEquals(before.center.x, after.center.x, 0.5f)
            assertEquals(before.center.y, after.center.y, 0.5f)
            assertEquals("0", robot.evaluate("window.cursorEvents.filter(e => e.type === 'click').length"))
        }
    }

    @Test
    fun t33MetaAndNoMetaUseDeviceWidthAndRequestsCarryTheDesktopAgent() {
        for (kind in listOf("meta", "no-meta")) {
            ActivityScenario.launch(MainActivity::class.java).use {
                robot.typeAddress(robot.pageUrl("i2-viewport-$kind.html"))
                robot.waitForPageText("I-2 viewport investigation")
                compose.waitUntil(PAGE_TIMEOUT_MS) {
                    robot.evaluate("document.getElementById('measurements').textContent.length > 0") == "true"
                }
                val measurement = robot.evaluate("document.getElementById('measurements').textContent")
                assertEquals("true", robot.evaluate("innerWidth === screen.width"))
                report("T-33 $kind $measurement")
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("cursor-echo-ua").replace("10.0.2.2", "127.0.0.1"))
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.evaluate("!!document.getElementById('ua')") == "true" }
            assertEquals("true", robot.evaluate("document.getElementById('ua').textContent === navigator.userAgent"))
            assertEquals("true", robot.evaluate("navigator.userAgent.includes('X11; Linux x86_64')"))
            assertEquals("true", robot.evaluate("isSecureContext"))
            val mobile = robot.evaluate("document.getElementById('ch-mobile').textContent")
            val platform = robot.evaluate("document.getElementById('ch-platform').textContent")
            val jsHints = robot.evaluate("document.getElementById('js-ch').textContent")
            report("T-33 UA-CH mobile=$mobile platform=$platform js=$jsHints")
        }
    }

    @Test
    fun t34GoogleRedirectStillShowsTheSignInBlockedMessage() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("w13-google-redirect"))
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.SIGN_IN_DIALOG) }
            robot.waitUntilFocused(BrowserTestTags.SIGN_IN_OK)
        }
    }

    @Test
    fun t35ReportFramePacingDuringThreeSecondsOfHeldMovement() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("cursor-scroll.html"))
            robot.waitForPageText("Cursor scroll test")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            val packageName = InstrumentationRegistry.getInstrumentation().targetContext.packageName
            robot.shell("dumpsys gfxinfo $packageName reset")
            withHeldKey(KeyEvent.KEYCODE_DPAD_RIGHT) {
                val interval = CountDownLatch(1)
                Handler(Looper.getMainLooper()).postDelayed({ interval.countDown() }, FRAME_MEASUREMENT_MS)
                check(interval.await(FRAME_WAIT_SECONDS, TimeUnit.SECONDS)) { "Frame measurement timer did not run" }
            }
            val output = robot.shell("dumpsys gfxinfo $packageName")
            val janky = JANKY_FRAMES.find(output)?.value
            checkNotNull(janky) { "gfxinfo did not report janky frames" }
            report("T-35 $janky")
        }
    }

    private fun withHeldKey(code: Int, action: () -> Unit) {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val downTime = SystemClock.uptimeMillis()
        fun event(kind: Int) = KeyEvent(
            downTime,
            SystemClock.uptimeMillis(),
            kind,
            code,
            0,
            0,
            KeyCharacterMap.VIRTUAL_KEYBOARD,
            0,
            0,
            InputDevice.SOURCE_DPAD,
        )
        check(automation.injectInputEvent(event(KeyEvent.ACTION_DOWN), true)) { "D-pad down injection failed" }
        try {
            action()
        } finally {
            check(automation.injectInputEvent(event(KeyEvent.ACTION_UP), true)) { "D-pad up injection failed" }
        }
    }

    private fun report(value: String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(
            0,
            Bundle().apply { putString("cursor_result", value) },
        )
    }

    private companion object {
        const val CENTER_TOLERANCE_PX = 128f
        const val SCROLL_TIMEOUT_MS = 20_000L
        const val CURSOR_EDGE_TIMEOUT_MS = 10_000L
        const val IDLE_TEST_TIMEOUT_MS = 7_000L
        const val IDLE_EARLIEST_MS = 2_500L
        const val FULLSCREEN_TIMEOUT_MS = 3_000L
        const val FRAME_MEASUREMENT_MS = 3_000L
        const val FRAME_WAIT_SECONDS = 10L
        val JANKY_FRAMES = Regex("""Janky frames: [0-9]+ \([0-9.]+%\)""")
    }
}
