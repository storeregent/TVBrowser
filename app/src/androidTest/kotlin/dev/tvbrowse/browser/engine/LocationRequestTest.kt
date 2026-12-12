package dev.tvbrowse.browser.engine

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.webview.debug.LocationCallbackProbe
import dev.tvbrowse.browser.engine.webview.debug.MediaCallbackProbe
import dev.tvbrowse.browser.engine.webview.debug.PermissionCallbackProbe
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

/** Exercise a real secure-context request; a synthetic Chrome callback would not prove delivery. */
@RunWith(AndroidJUnit4::class)
class LocationRequestTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun locationRequestIsDeniedAndExplainedToTheUser() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val url = robot.pageUrl("w13-location.html").replace("10.0.2.2", "localhost")
            robot.typeAddress(url)
            robot.waitForPageText("Location request test")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.LOADING_PANEL) }
            assertEquals("localhost must be a secure context", "true", robot.evaluate("window.isSecureContext"))
            robot.moveCursorToElementWithDpad("to-next")
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.evaluate("window.geoResult") != "\"not-requested\"" }
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.evaluate("window.geoResult") != "\"pending\"" }
            assertEquals("location is denied", "\"denied-1\"", robot.evaluate("window.geoResult"))
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.MESSAGE) }
            compose.onNodeWithTag(BrowserTestTags.MESSAGE).assertTextEquals("Location isn't supported in TVBrowse")
        }
    }

    @Test
    fun callbackAlwaysDeniesWithoutRetentionAndStaleViewsCannotEmitMessages() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("w13-location.html"))
            robot.waitForPageText("Location request test")
            val live = AtomicReference<PermissionCallbackProbe>()
            val stale = AtomicReference<PermissionCallbackProbe>()
            instrumentation.runOnMainSync {
                val hooks = robot.hooks.webViewTestHooks()
                live.set(hooks.probePermissionCallbacks(instrumentation.targetContext, useLive = true))
                stale.set(hooks.probePermissionCallbacks(instrumentation.targetContext, useLive = false))
            }
            val expected = PermissionCallbackProbe(
                LocationCallbackProbe("https://probe.example", false, false, 1, 1),
                MediaCallbackProbe(true, false, 1),
            )
            assertEquals(expected, live.get())
            assertEquals(
                expected.copy(location = expected.location.copy(events = 0), media = expected.media.copy(events = 0)),
                stale.get(),
            )
        }
    }
}
