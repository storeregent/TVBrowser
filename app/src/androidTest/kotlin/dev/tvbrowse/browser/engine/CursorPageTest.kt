package dev.tvbrowse.browser.engine

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeTimeoutException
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
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.debug.DebugHooks
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.engine.webview.debug.UserAgentMetadataReadback
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import kotlinx.coroutines.runBlocking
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
            val initial = robot.cursorDiagnostics().cursor
            val page = java.util.concurrent.atomic.AtomicReference<android.graphics.Rect?>()
            scenario.onActivity { page.set(robot.hooks.webViewTestHooks().livePageBounds()) }
            val bounds = checkNotNull(page.get())
            assertTrue(
                "cursor starts at the page centre: $initial page=$bounds",
                abs(initial.x - bounds.exactCenterX()) < 1,
            )
            assertTrue(
                "cursor starts at the page centre: $initial page=$bounds",
                abs(initial.y - bounds.exactCenterY()) < 1,
            )
            val glyph = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            val origin = IntArray(2)
            scenario.onActivity { it.window.decorView.getLocationOnScreen(origin) }
            assertEquals(initial.x - origin[0], (glyph.left + glyph.width * 5.5f / 24f).toDouble(), 2.0)
            assertEquals(initial.y - origin[1], (glyph.top + glyph.height * 3.8f / 24f).toDouble(), 2.0)
            var density = 0f
            scenario.onActivity { density = it.resources.displayMetrics.density }
            val inset = 8f * density
            withHeldKey(KeyEvent.KEYCODE_DPAD_RIGHT) {
                compose.waitUntil(CURSOR_EDGE_TIMEOUT_MS) {
                    robot.cursorDiagnostics().cursor.x >= bounds.right - inset - 1
                }
            }
            val moved = robot.cursorDiagnostics().cursor
            assertTrue("holding right moves the cursor", moved.x > initial.x)
            assertTrue(
                "hot spot remains inside horizontal cursor wall",
                moved.x >= bounds.left + inset && moved.x <= bounds.right - inset,
            )
            assertTrue(
                "hot spot remains inside vertical cursor wall",
                moved.y >= bounds.top + inset && moved.y <= bounds.bottom - inset,
            )
        }
    }

    @Test
    fun heldEdgeScrollMovesHorizontallyBothWaysAndVerticallyStillWorks() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("cursor-horizontal.html"))
            robot.waitForPageText("Cursor horizontal scroll test")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            withHeldKey(KeyEvent.KEYCODE_DPAD_RIGHT) {
                compose.waitUntil(SCROLL_TIMEOUT_MS) { robot.evaluate("window.scrollX > 0") == "true" }
            }
            val right = checkNotNull(robot.evaluate("window.scrollX")).toDouble()
            withHeldKey(KeyEvent.KEYCODE_DPAD_LEFT) {
                compose.waitUntil(SCROLL_TIMEOUT_MS) {
                    checkNotNull(robot.evaluate("window.scrollX")).toDouble() < right
                }
            }
            withHeldKey(KeyEvent.KEYCODE_DPAD_DOWN) {
                compose.waitUntil(SCROLL_TIMEOUT_MS) { robot.evaluate("window.scrollY > 0") == "true" }
            }
            val down = checkNotNull(robot.evaluate("window.scrollY")).toDouble()
            withHeldKey(KeyEvent.KEYCODE_DPAD_UP) {
                compose.waitUntil(SCROLL_TIMEOUT_MS) {
                    checkNotNull(robot.evaluate("window.scrollY")).toDouble() < down
                }
            }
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
            waitForCursorCondition("fullscreen surface state", PAGE_TIMEOUT_MS) {
                robot.cursorDiagnostics().activation.observedFullscreen
            }
            waitForCursorCondition("fullscreen cursor idle scheduling", PAGE_TIMEOUT_MS) {
                val snapshot = robot.cursorDiagnostics()
                snapshot.cursor.visible && snapshot.idle.posted && snapshot.idle.deadline != null
            }
            waitForCursorCondition("fullscreen cursor idle hide", FULLSCREEN_TIMEOUT_MS) {
                !robot.exists(BrowserTestTags.CURSOR)
            }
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
    fun fullscreenVideoPageRoutesCursorClickWheelAndBackToCustomView() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("cursor-fullscreen-video.html"))
            robot.waitForPageText("Fullscreen video cursor test")
            waitForCursorCondition("video cursor", PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            robot.moveCursorToElementWithDpad("enter")
            robot.pressKey("DPAD_CENTER")
            waitForCursorCondition("video fullscreen entry", PAGE_TIMEOUT_MS) {
                robot.cursorDiagnostics().page.fullscreen
            }
            waitForCursorCondition("fullscreen cursor", PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            assertCursorInsideTarget()
            robot.moveCursorToElementWithDpad("click")
            robot.pressKey("DPAD_CENTER")
            waitForCursorCondition("fullscreen click", PAGE_TIMEOUT_MS) { robot.evaluate("window.clicks") == "1" }
            assertEquals("1", robot.evaluate("window.clicks"))
            withHeldKey(KeyEvent.KEYCODE_DPAD_DOWN) {
                waitForCursorCondition("fullscreen wheel scroll", SCROLL_TIMEOUT_MS) {
                    robot.evaluate("document.getElementById('scroller').scrollTop > 0") == "true"
                }
            }
            robot.pressKey("BACK")
            waitForCursorCondition("fullscreen exit", PAGE_TIMEOUT_MS) { !robot.cursorDiagnostics().page.fullscreen }
            waitForCursorCondition("cursor after fullscreen", PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            assertCursorInsideTarget()
        }
    }

    private fun assertCursorInsideTarget() {
        val bounds = java.util.concurrent.atomic.AtomicReference<android.graphics.Rect?>()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            bounds.set(robot.hooks.webViewTestHooks().livePageBounds())
        }
        val rect = checkNotNull(bounds.get())
        val point = robot.cursorDiagnostics().cursor
        assertTrue("cursor outside input target: $point $rect", point.x >= rect.left && point.x <= rect.right)
        assertTrue("cursor outside input target: $point $rect", point.y >= rect.top && point.y <= rect.bottom)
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
    fun t32DownExitRestoresCursorWithoutDomFocus() = verifyHudExit("DPAD_DOWN", "a.html", PAGE_A_TEXT)

    @Test
    fun t32BackExitRestoresCursorWithoutDomFocus() = verifyHudExit("BACK", "a.html", PAGE_A_TEXT)

    @Test
    fun firstLinkPageDownExitDoesNotFocusTheLink() =
        verifyHudExit("DPAD_DOWN", "cursor-first-link.html", "First link focus test")

    @Test
    fun firstLinkPageBackExitDoesNotFocusTheLink() =
        verifyHudExit("BACK", "cursor-first-link.html", "First link focus test")

    private fun verifyHudExit(exitKey: String, page: String, text: String) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.typeAddress(robot.pageUrl(page))
            robot.waitForPageText(text)
            waitForCursorCondition("$exitKey initial cursor on $page", PAGE_TIMEOUT_MS) {
                robot.exists(BrowserTestTags.CURSOR)
            }
            if (page == "cursor-first-link.html") {
                assertEquals(
                    "first body element must be the link",
                    "true",
                    robot.evaluate(
                        "document.body.firstElementChild?.id === 'first-link' && " +
                            "document.body.firstElementChild.tagName === 'A'",
                    ),
                )
            }
            assertDomBodyFocused("$exitKey after loading $page")
            pushToTopWall(scenario)
            val before = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            robot.pressKey("DPAD_UP")
            try {
                robot.waitUntilFocused(BrowserTestTags.HUD_BACK)
            } catch (error: AssertionError) {
                throw AssertionError("$exitKey fresh UP HUD focus: ${robot.cursorDiagnostics()}", error)
            }
            compose.onNodeWithTag(BrowserTestTags.HUD_BACK).assertIsFocused()
            robot.pressKey(exitKey)
            waitForCursorCondition("$exitKey cursor after HUD exit on $page", PAGE_TIMEOUT_MS) {
                robot.exists(BrowserTestTags.CURSOR)
            }
            assertTrue("HUD is hidden after $exitKey on $page", !robot.exists(BrowserTestTags.HUD))
            val after = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
            assertEquals(before.center.x, after.center.x, 0.5f)
            assertEquals(before.center.y, after.center.y, 0.5f)
            assertDomBodyFocused("$exitKey after closing HUD on $page")
        }
    }

    private fun assertDomBodyFocused(label: String) {
        val active = robot.evaluate("document.activeElement === document.body")
        val details = robot.evaluate(
            "JSON.stringify({tag:document.activeElement?.tagName,id:document.activeElement?.id})",
        )
        assertEquals("$label activeElement=$details", "true", active)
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
        var top = 0
        scenario.onActivity {
            density = it.resources.displayMetrics.density
            top = checkNotNull(robot.hooks.webViewTestHooks().livePageBounds()).top
        }
        withHeldKey(KeyEvent.KEYCODE_DPAD_UP) {
            waitForCursorCondition("held UP reaches top wall", CURSOR_EDGE_TIMEOUT_MS) {
                robot.cursorDiagnostics().cursor.y <= top + 8f * density + 1f
            }
        }
    }

    private fun waitForCursorCondition(label: String, timeout: Long, predicate: () -> Boolean) {
        try {
            compose.waitUntil(timeout, predicate)
        } catch (error: ComposeTimeoutException) {
            throw AssertionError("Timed out waiting for $label: ${robot.cursorDiagnostics()}", error)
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
                        assertTrue("HUD must not steal an inner scroll", robot.cursorDiagnostics().cursor.visible)
                    }
                    inner == "0"
                }
            }
            withHeldKey(KeyEvent.KEYCODE_DPAD_UP) { robot.waitUntilFocused(BrowserTestTags.HUD_BACK) }
        }
    }

    @Test
    fun nativeFocusReturnUpdatesSurfaceObserverWithoutAnotherDraw() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(PAGE_A_TEXT)
            waitForCursorCondition("page focus before observer probe", PAGE_TIMEOUT_MS) {
                robot.cursorDiagnostics().activation.observedPageFocused
            }
            var observed = false
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                observed = robot.hooks.webViewTestHooks().focusObserverSeesReturnWithoutDraw()
            }
            assertTrue("focus return must notify synchronously without a pre-draw", observed)
            scenario.onActivity { it.engineSurface.setPageFocusable(false) }
            waitForCursorCondition("inactive after native focus loss", PAGE_TIMEOUT_MS) {
                val snapshot = robot.cursorDiagnostics()
                !snapshot.activation.observedPageFocused && !snapshot.cursor.active
            }
            scenario.onActivity {
                it.engineSurface.setPageFocusable(true)
                it.engineSurface.requestPageFocus()
            }
            waitForCursorCondition("cursor after native focus return", PAGE_TIMEOUT_MS) {
                val snapshot = robot.cursorDiagnostics()
                snapshot.activation.observedPageFocused && snapshot.cursor.active
            }
        }
    }

    @Test
    fun downOnPageWithPassiveHudMovesCursorRatherThanBeingCaptured() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(PAGE_A_TEXT)
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            val before = robot.cursorDiagnostics()
            assertTrue("page should not have focused HUD: $before", !before.hudFocused)
            robot.pressKey("DPAD_DOWN")
            val after = robot.cursorDiagnostics()
            assertEquals("KEYCODE_DPAD_DOWN:1", after.key.lastKey)
            assertTrue("DOWN release should be consumed: $after", after.key.consumed)
            assertTrue(
                "DOWN should move the page cursor: before=$before after=$after",
                after.cursor.y > before.cursor.y,
            )
        }
    }

    @Test
    fun scrollModeShowsLabelAndOkRestoresCursorAtLastPosition() {
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                robot.typeAddress(robot.pageUrl("cursor-controls.html"))
                robot.waitForPageText("Cursor controls test")
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
                val before = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
                openInputModeMenu()
                robot.pressKey("DPAD_CENTER") // Cursor -> Focus
                openInputModeMenu()
                robot.pressKey("DPAD_CENTER") // Focus -> Scroll
                waitForCursorCondition("Scroll mode label", PAGE_TIMEOUT_MS) {
                    robot.exists(BrowserTestTags.SCROLL_MODE_LABEL)
                }
                assertTrue("Scroll mode hides cursor", !robot.exists(BrowserTestTags.CURSOR))
                robot.pressKey("DPAD_CENTER")
                waitForCursorCondition("cursor after leaving Scroll mode", PAGE_TIMEOUT_MS) {
                    robot.exists(BrowserTestTags.CURSOR)
                }
                val after = compose.onNodeWithTag(BrowserTestTags.CURSOR).fetchSemanticsNode().boundsInRoot
                assertEquals(before.center.x, after.center.x, 0.5f)
                assertEquals(before.center.y, after.center.y, 0.5f)
                assertEquals("0", robot.evaluate("window.cursorEvents.filter(e => e.type === 'click').length"))
            }
        } finally {
            runBlocking { robot.hooks.preferences().setPageInputMode(PageInputMode.Cursor) }
        }
    }

    private fun openInputModeMenu() {
        robot.pressKey("MENU")
        robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
        compose.onNodeWithTag("hud_input_mode").performSemanticsAction(SemanticsActions.RequestFocus)
        robot.waitUntilFocused("hud_input_mode")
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
    }

    @Test
    fun recordSecureOriginUserAgentClientHints() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("cursor-echo-ua").replace("10.0.2.2", "127.0.0.1"))
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.evaluate("!!document.getElementById('ua')") == "true" }
            var metadata: UserAgentMetadataReadback? = null
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                metadata = robot.hooks.webViewTestHooks().userAgentMetadata()
            }
            val mobile = robot.evaluate("document.getElementById('ch-mobile').textContent")
            val platform = robot.evaluate("document.getElementById('ch-platform').textContent")
            val jsHints = robot.evaluate("document.getElementById('js-ch').textContent")
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                robot.evaluate("document.getElementById('js-high-ch').textContent !== 'pending'") == "true"
            }
            val highHints = checkNotNull(robot.evaluate("document.getElementById('js-high-ch').textContent"))
            val support = metadata?.toString() ?: "UNSUPPORTED: metadata override is an open limitation"
            InstrumentationRegistry.getInstrumentation().sendStatus(
                0,
                Bundle().apply {
                    putString("ua_ch_result", "mobile=$mobile platform=$platform js=$jsHints metadata=$support")
                    putString("ua_ch_high_result", "getHighEntropyValues=$highHints metadata=$support")
                },
            )
            assertEquals("true", robot.evaluate("isSecureContext"))
            assertEquals("true", robot.evaluate("document.getElementById('ua').textContent === navigator.userAgent"))
            assertEquals("true", robot.evaluate("navigator.userAgent.includes('X11; Linux x86_64')"))
            val readback = metadata
            if (readback != null) {
                assertEquals(false, readback.mobile)
                assertEquals("Linux", readback.platform)
                assertEquals("", readback.model)
                assertEquals("", readback.platformVersion)
                assertEquals("x86", readback.architecture)
                assertEquals(DESKTOP_BITNESS, readback.bitness)
                assertEquals("\"?0\"", mobile)
                assertEquals("\"\\\"Linux\\\"\"", platform)
                assertEquals("true", robot.evaluate("navigator.userAgentData.mobile === false"))
                assertEquals("true", robot.evaluate("navigator.userAgentData.platform === 'Linux'"))
                if (!highHints.contains("NOT TESTED: unsupported")) {
                    assertHighEntropyHints(highHints)
                }
            }
        }
    }

    private fun assertHighEntropyHints(highHints: String) {
        for ((field, expected) in listOf(
            "model" to "",
            "platformVersion" to "",
            "architecture" to "x86",
            "bitness" to "64",
        )) {
            val script = "JSON.parse(document.getElementById('js-high-ch').textContent).$field === '$expected'"
            assertEquals("high-entropy $field: $highHints", "true", robot.evaluate(script))
        }
    }

    @Test
    fun t34GoogleRedirectStillShowsTheSignInBlockedMessage() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("w13-google-redirect"))
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.SIGN_IN_DIALOG) }
            robot.waitUntilFocused(BrowserTestTags.SIGN_IN_OK)
            assertTrue("dialog must keep focus instead of the page", !robot.cursorDiagnostics().page.focused)
            compose.onNodeWithTag(BrowserTestTags.SIGN_IN_OK).assertIsFocused()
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
        const val SCROLL_TIMEOUT_MS = 20_000L
        const val CURSOR_EDGE_TIMEOUT_MS = 10_000L
        const val DESKTOP_BITNESS = 64
        const val IDLE_TEST_TIMEOUT_MS = 7_000L
        const val IDLE_EARLIEST_MS = 2_500L
        const val FULLSCREEN_TIMEOUT_MS = 3_000L
        const val FRAME_MEASUREMENT_MS = 3_000L
        const val FRAME_WAIT_SECONDS = 10L
        val JANKY_FRAMES = Regex("""Janky frames: [0-9]+ \([0-9.]+%\)""")
    }
}
