package dev.tvbrowse.browser.engine

import android.os.Bundle
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.ui.theme.TvLayout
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
@Suppress("TooManyFunctions") // The shared robot exercises the complete Focus-mode acceptance suite.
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
    fun imageLinkWithBadgeUsesWholeThumbnail() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-title.html", "Focus title test")
            robot.evaluate("document.querySelector('.thumbnail').focus()")
            scenario.onActivity { it.window.decorView.viewTreeObserver.dispatchOnGlobalLayout() }
            assertIndicationMatches(scenario, "document.querySelector('.thumbnail')", 2.0, expectElementBounds = true)
        }
    }

    @Test
    fun hiddenFocusedElementDoesNotPaintFullPage() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-shadow-frame.html", "Focus shadow and frame test")
            focusByFixture("document.getElementById('check-label').querySelector('input')")
            robot.evaluate("document.getElementById('unlabelled-hidden').focus()")
            scenario.onActivity { it.window.decorView.viewTreeObserver.dispatchOnGlobalLayout() }
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.FOCUS_INDICATION) }
            assertNoFallback()
        }
    }

    @Test
    fun invalidGeometryClearsExistingIndicationWithoutFallback() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-links.html", "Focus links test")
            startNativeFocus()
            // Test-only fault injection: a read-only geometry operation fails in the page environment.
            robot.evaluate("document.createTreeWalker = function(){ throw new Error('geometry test') }")
            scenario.onActivity { it.window.decorView.viewTreeObserver.dispatchOnGlobalLayout() }
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.FOCUS_INDICATION) }
            assertNoFallback()
        }
    }

    @Test
    fun clampedTwoLineBlockTitleUsesTextUnionNotCardWidth() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-title.html", "Focus title test")
            robot.evaluate("document.getElementById('title').focus()")
            scenario.onActivity { it.window.decorView.viewTreeObserver.dispatchOnGlobalLayout() }
            val visibleLines = robot.evaluate(
                """
                (()=>{const e=document.getElementById('title'),b=e.getBoundingClientRect(),r=document.createRange();
                r.selectNodeContents(e.querySelector('span').firstChild);
                return [...r.getClientRects()].filter(q=>q.top<b.bottom && q.bottom>b.top).length})()
                """.trimIndent(),
            )
            assertEquals("2", visibleLines)
            assertIndicationMatches(scenario, "document.getElementById('title')", 2.0)
            val elementWidth = checkNotNull(
                robot.evaluate("document.getElementById('title').getBoundingClientRect().width"),
            ).toDouble()
            val actual = compose.onNodeWithTag(BrowserTestTags.FOCUS_INDICATION).fetchSemanticsNode().boundsInRoot
            val page = AtomicReference<android.graphics.Rect?>()
            scenario.onActivity { page.set(robot.hooks.webViewTestHooks().livePageBounds()) }
            val viewport = checkNotNull(robot.evaluate("innerWidth")).toDouble()
            val scale = checkNotNull(page.get()).width() / viewport
            assertTrue("Text indication must be narrower than its block anchor", actual.width < elementWidth * scale)
            val sameHref = "document.querySelector('.thumbnail').href === document.getElementById('title').href"
            assertEquals("true", robot.evaluate(sameHref))
        }
    }

    @Test
    @Suppress("NestedBlockDepth", "LoopWithTooManyJumpStatements") // Stop on focus or a stalled scroll.
    fun tallHeaderScrollsWithoutFallbackAndEventuallyFocusesFirstLink() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            load("focus-tall.html", "Focus tall page test")
            val steps = mutableListOf<Double>()
            try {
                for (attempt in 1..40) {
                    if (robot.evaluate("document.activeElement.id") == "\"first-link\"") break
                    val previous = checkNotNull(robot.evaluate("window.scrollY")).toDouble()
                    robot.pressKey("DPAD_DOWN")
                    val advanced = runCatching {
                        compose.waitUntil(2_000) {
                            checkNotNull(robot.evaluate("window.scrollY")).toDouble() > previous ||
                                robot.evaluate("document.activeElement.id") == "\"first-link\""
                        }
                    }.isSuccess
                    val current = checkNotNull(robot.evaluate("window.scrollY")).toDouble()
                    steps.add(current - previous)
                    assertTrue("No cursor after DOWN attempt $attempt", !robot.exists(BrowserTestTags.CURSOR))
                    assertNoFallback()
                    if (!advanced) break
                }
            } finally {
                val message = "F-2: DOWN presses=${steps.size}; scroll steps CSS px=${steps.joinToString(",")}"
                InstrumentationRegistry.getInstrumentation().sendStatus(
                    0,
                    Bundle().apply { putString("shell_result", message) },
                )
            }
            assertTrue(
                "The first DOWN must scroll the taller-than-viewport header",
                steps.firstOrNull()?.let { it > 0 } == true,
            )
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
    fun switchingCursorToFocusReturnsPageFocusAndMenuStillWorks() {
        setMode(PageInputMode.Cursor)
        ActivityScenario.launch(MainActivity::class.java).use {
            load("focus-links.html", "Focus links test")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.CURSOR) }
            selectNextMode()
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.cursorDiagnostics().page.focused }
            assertTrue("HUD must be passive", !robot.cursorDiagnostics().hud.focused)
            assertTrue("Cursor must be hidden", !robot.exists(BrowserTestTags.CURSOR))
            startNativeFocus()
            assertTrue(
                "native direction should select an element",
                robot.evaluate("document.activeElement !== document.body") == "true",
            )
            robot.pressKey("MENU")
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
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

    private fun assertIndicationMatches(
        scenario: ActivityScenario<MainActivity>,
        expression: String,
        tolerance: Double = RECT_TOLERANCE_PX,
        expectElementBounds: Boolean = false,
    ) {
        val page = AtomicReference<android.graphics.Rect?>()
        val origin = IntArray(2)
        var density = 0f
        scenario.onActivity {
            page.set(robot.hooks.webViewTestHooks().livePageBounds())
            it.window.decorView.getLocationOnScreen(origin)
            density = it.resources.displayMetrics.density
        }
        val bounds = checkNotNull(page.get())
        // Independent read-only DOM measurement: Range rectangles are text fragments even for block anchors.
        val raw = robot.evaluate(
            """
            (()=>{const e=$expression,r=e.getBoundingClientRect(),d=e.ownerDocument,w=d.createTreeWalker(e,4);
            let n,lines=[];while((n=w.nextNode())){let g=d.createRange();g.selectNodeContents(n);
            for(const q of g.getClientRects()){let x=[Math.max(q.left,r.left,0),Math.max(q.top,r.top,0),
            Math.min(q.right,r.right,innerWidth),Math.min(q.bottom,r.bottom,innerHeight)];
            if(x[2]>x[0]&&x[3]>x[1])lines.push(x);}}
            return [Math.max(r.left,0),Math.max(r.top,0),Math.min(r.right,innerWidth),
            Math.min(r.bottom,innerHeight),innerWidth,lines.slice(0,8)]})()
            """.trimIndent(),
        )
        val chosen = expectedContentBounds(
            checkNotNull(raw),
            bounds.width(),
            bounds.height(),
            density,
            expectElementBounds,
        )
        val expected = listOf(
            bounds.left + chosen[0] - origin[0],
            bounds.top + chosen[1] - origin[1],
            bounds.left + chosen[2] - origin[0],
            bounds.top + chosen[3] - origin[1],
        )
        compose.waitUntil(PAGE_TIMEOUT_MS) {
            runCatching {
                val rect = compose.onNodeWithTag(BrowserTestTags.FOCUS_INDICATION).fetchSemanticsNode().boundsInRoot
                listOf(rect.left, rect.top, rect.right, rect.bottom).zip(expected).all { (actual, wanted) ->
                    abs(actual - wanted) <= tolerance
                }
            }.getOrDefault(false)
        }
    }

    @Suppress("LongParameterList") // Test expectation uses actual page scale, density and fallback mode.
    private fun expectedContentBounds(
        raw: String,
        width: Int,
        height: Int,
        density: Float,
        expectElementBounds: Boolean,
    ): List<Double> {
        val values = JSONArray(raw)
        val scale = width / values.getDouble(4)
        val box = (0..3).map { values.getDouble(it) * scale }
        val lines = values.getJSONArray(5)
        var chosen = box
        if (lines.length() > 0 && !expectElementBounds) {
            val rects = (0 until lines.length()).map { index ->
                val line = lines.getJSONArray(index)
                (0..3).map { line.getDouble(it) * scale }
            }
            val union = listOf(
                rects.minOf { it[0] },
                rects.minOf { it[1] },
                rects.maxOf { it[2] },
                rects.maxOf { it[3] },
            )
            val growX = maxOf(0.0, (TvLayout.PageFocusMinimumWidth.value * density - union[2] + union[0]) / 2)
            val growY = maxOf(0.0, (TvLayout.PageFocusMinimumHeight.value * density - union[3] + union[1]) / 2)
            val padding = TvLayout.PageFocusPadding.value * density
            chosen = listOf(
                maxOf(0.0, maxOf(box[0], union[0] - growX) - padding),
                maxOf(0.0, maxOf(box[1], union[1] - growY) - padding),
                minOf(width.toDouble(), minOf(box[2], union[2] + growX) + padding),
                minOf(height.toDouble(), minOf(box[3], union[3] + growY) + padding),
            )
        }
        return chosen
    }

    private companion object {
        const val RECT_TOLERANCE_PX = 3.0
    }
}
