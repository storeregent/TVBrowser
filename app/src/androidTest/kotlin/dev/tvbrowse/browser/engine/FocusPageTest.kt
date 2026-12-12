package dev.tvbrowse.browser.engine

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

/** Focus tests exercise the real WebView, native key path, and the browser-owned indication. */
@RunWith(AndroidJUnit4::class)
class FocusPageTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
        setMode(PageInputMode.Focus)
    }

    @After
    fun restoreCursor() = setMode(PageInputMode.Cursor)

    private fun setMode(mode: PageInputMode) = runBlocking { robot.hooks.preferences().setPageInputMode(mode) }

    @Test
    fun t36FiveLinksUseNativeNavigationAndBrowserRect() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-links.html", "Focus links test")
            startNativeFocus()
            for (index in 1..5) {
                val id = "link-$index"
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.evaluate("document.activeElement.id") == "\"$id\"" }
                assertIndicationMatches(scenario, "document.getElementById('$id')")
                if (index < 5) robot.pressKey("DPAD_DOWN")
            }
        }
    }

    @Test
    fun focusModeShortOkActivatesTheFocusedLink() {
        ActivityScenario.launch(MainActivity::class.java).use {
            load("focus-links.html", "Focus links test")
            startNativeFocus()
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.evaluate("location.hash.length > 0") == "true" }
        }
    }

    @Test
    fun t37PageSuppressingItsOutlineStillHasBrowserIndication() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-links.html", "Focus links test")
            startNativeFocus()
            assertEquals("\"none\"", robot.evaluate("getComputedStyle(document.activeElement).outlineStyle"))
            assertIndicationMatches(scenario, "document.activeElement")
        }
    }

    @Test
    fun indicationFollowsScrollAndNativeLayoutChanges() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-links.html", "Focus links test")
            startNativeFocus()
            robot.evaluate("window.scrollBy(0,20)")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.evaluate("window.scrollY > 0") == "true" }
            assertIndicationMatches(scenario, "document.activeElement")
            robot.evaluate("document.activeElement.style.marginLeft = '120px'")
            scenario.onActivity { it.window.decorView.viewTreeObserver.dispatchOnGlobalLayout() }
            assertIndicationMatches(scenario, "document.activeElement")
        }
    }

    @Test
    fun t38ShadowAndCrossOriginFrameAreIndicated() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-shadow-frame.html", "Focus shadow and frame test")
            focusByFixture("document.querySelector('#shadow-host').shadowRoot.querySelector('#shadow-button')")
            assertIndicationMatches(scenario, "document.querySelector('#shadow-host').shadowRoot.activeElement")
            focusByFixture("document.getElementById('focus-frame')")
            assertIndicationMatches(scenario, "document.getElementById('focus-frame')")
        }
    }

    @Test
    fun hiddenCheckboxUsesItsVisibleLabel() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-shadow-frame.html", "Focus shadow and frame test")
            focusByFixture("document.getElementById('hidden-checkbox')")
            assertIndicationMatches(scenario, "document.getElementById('check-label')")
        }
    }

    @Test
    fun tallHeaderScrollsWithoutFallbackAndEventuallyFocusesFirstLink() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-tall.html", "Focus tall page test")
            val start = checkNotNull(robot.evaluate("window.scrollY")).toDouble()
            robot.pressKey("DPAD_DOWN")
            compose.waitUntil(PAGE_TIMEOUT_MS) { checkNotNull(robot.evaluate("window.scrollY")).toDouble() > start }
            assertNoFallback()
            for (attempt in 1..12) {
                if (robot.evaluate("document.activeElement.id") == "\"first-link\"") break
                val previous = checkNotNull(robot.evaluate("window.scrollY")).toDouble()
                robot.pressKey("DPAD_DOWN")
                compose.waitUntil(PAGE_TIMEOUT_MS) {
                    checkNotNull(robot.evaluate("window.scrollY")).toDouble() > previous ||
                        robot.evaluate("document.activeElement.id") == "\"first-link\""
                }
                assertTrue("No cursor after DOWN attempt $attempt", !robot.exists(BrowserTestTags.CURSOR))
                assertNoFallback()
            }
            assertEquals("\"first-link\"", robot.evaluate("document.activeElement.id"))
            assertIndicationMatches(scenario, "document.getElementById('first-link')")
            assertNoFallback()
        }
    }

    @Test
    fun rightAtEndOfRowKeepsFocusAndIndicationWithoutFallback() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-row.html", "Focus row test")
            // Site focus is test setup only; the direction under test is delivered natively.
            robot.evaluate("document.getElementById('last-link').focus()")
            scenario.onActivity { it.window.decorView.viewTreeObserver.dispatchOnGlobalLayout() }
            assertIndicationMatches(scenario, "document.getElementById('last-link')")
            assertEquals("true", robot.evaluate("document.documentElement.scrollWidth <= innerWidth"))
            robot.pressKey("DPAD_RIGHT")
            assertEquals("\"last-link\"", robot.evaluate("document.activeElement.id"))
            assertIndicationMatches(scenario, "document.getElementById('last-link')")
            // Observe the asynchronous callback and query window rather than only the immediate state.
            val deadline = android.os.SystemClock.uptimeMillis() + 500
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                assertNoFallback()
                android.os.SystemClock.uptimeMillis() >= deadline
            }
            assertNoFallback()
            assertEquals("\"last-link\"", robot.evaluate("document.activeElement.id"))
            assertIndicationMatches(scenario, "document.getElementById('last-link')")
        }
    }

    private fun assertNoFallback() {
        assertTrue("Fallback label must not appear", !robot.exists(BrowserTestTags.FOCUS_FALLBACK_LABEL))
        assertTrue("Cursor mode must not be entered", !robot.exists(BrowserTestTags.CURSOR))
    }

    @Test
    fun t39EmptyPageFallsBackOnlyAfterADirection() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-empty.html", "Focus empty test")
            assertTrue("No fallback at load", !robot.exists(BrowserTestTags.CURSOR))
            robot.pressKey("DPAD_DOWN")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.FOCUS_FALLBACK_LABEL) }
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            val cursor = robot.cursorDiagnostics().cursor
            val page = AtomicReference<android.graphics.Rect?>()
            scenario.onActivity { page.set(robot.hooks.webViewTestHooks().livePageBounds()) }
            val bounds = checkNotNull(page.get())
            assertEquals(bounds.exactCenterX().toDouble(), cursor.x, 1.0)
            assertEquals(bounds.exactCenterY().toDouble(), cursor.y, 1.0)
            assertEquals(PageInputMode.Focus, runBlocking { robot.hooks.preferences().values.first().pageInputMode })
        }
    }

    @Test
    fun t40HudModeCycleAndPreferenceSurviveRelaunch() {
        setMode(PageInputMode.Cursor)
        ActivityScenario.launch(MainActivity::class.java).use {
            load("focus-links.html", "Focus links test")
            selectNextMode()
            waitForStoredMode(PageInputMode.Focus)
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            load("focus-links.html", "Focus links test")
            startNativeFocus()
            assertTrue(!robot.exists(BrowserTestTags.CURSOR))
            selectNextMode()
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.SCROLL_MODE_LABEL) }
            assertEquals(PageInputMode.Focus, runBlocking { robot.hooks.preferences().values.first().pageInputMode })
            selectNextMode()
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            waitForStoredMode(PageInputMode.Cursor)
        }
    }

    @Test
    fun unhandledUpFocusesHudAndBackReturnsToPage() {
        ActivityScenario.launch(MainActivity::class.java).use {
            load("focus-links.html", "Focus links test")
            startNativeFocus()
            robot.pressKey("DPAD_UP")
            robot.waitUntilFocused(BrowserTestTags.HUD_BACK)
            robot.pressKey("BACK")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.HUD) }
            robot.pressKey("DPAD_DOWN")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.FOCUS_INDICATION) }
        }
    }

    private fun waitForStoredMode(mode: PageInputMode) {
        compose.waitUntil(PAGE_TIMEOUT_MS) {
            runBlocking { robot.hooks.preferences().values.first().pageInputMode == mode }
        }
    }

    private fun load(page: String, text: String) {
        robot.typeAddress(robot.pageUrl(page))
        robot.waitForPageText(text)
    }

    private fun startNativeFocus() {
        robot.pressKey("DPAD_RIGHT")
        // K-1: the emulator can drop the first RIGHT after native WebView focus; test setup only.
        if (robot.evaluate("document.activeElement === document.body") == "true") robot.pressKey("DPAD_RIGHT")
        compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.FOCUS_INDICATION) }
    }

    private fun focusByFixture(expression: String) {
        // Test setup only: site focus/scroll cases must not be implemented with production DOM writes.
        robot.evaluate("$expression.focus()")
        robot.pressKey("DPAD_DOWN")
        compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.FOCUS_INDICATION) }
    }

    private fun selectNextMode() {
        robot.pressKey("MENU")
        robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
        compose.onNodeWithTag("hud_input_mode").performSemanticsAction(SemanticsActions.RequestFocus)
        robot.waitUntilFocused("hud_input_mode")
        robot.pressKey("DPAD_CENTER")
    }

    private fun assertIndicationMatches(scenario: ActivityScenario<MainActivity>, expression: String) {
        val page = AtomicReference<android.graphics.Rect?>()
        val origin = IntArray(2)
        scenario.onActivity {
            page.set(robot.hooks.webViewTestHooks().livePageBounds())
            it.window.decorView.getLocationOnScreen(origin)
        }
        val bounds = checkNotNull(page.get())
        val raw = robot.evaluate(
            "(()=>{const r=$expression.getBoundingClientRect();return [r.left,r.top,r.right,r.bottom,innerWidth]})()",
        )
        val values = JSONArray(checkNotNull(raw))
        val scale = bounds.width() / values.getDouble(4)
        val expected = listOf(
            bounds.left + values.getDouble(0) * scale - origin[0],
            bounds.top + values.getDouble(1) * scale - origin[1],
            bounds.left + values.getDouble(2) * scale - origin[0],
            bounds.top + values.getDouble(3) * scale - origin[1],
        )
        compose.waitUntil(PAGE_TIMEOUT_MS) {
            runCatching {
                val rect = compose.onNodeWithTag(BrowserTestTags.FOCUS_INDICATION).fetchSemanticsNode().boundsInRoot
                listOf(rect.left, rect.top, rect.right, rect.bottom).zip(expected).all { (actual, wanted) ->
                    abs(actual - wanted) <= RECT_TOLERANCE_PX
                }
            }.getOrDefault(false)
        }
    }

    private companion object {
        const val RECT_TOLERANCE_PX = 3.0
    }
}
