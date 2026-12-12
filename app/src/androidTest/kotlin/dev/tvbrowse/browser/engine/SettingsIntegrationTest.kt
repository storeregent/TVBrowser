package dev.tvbrowse.browser.engine

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.core.engine.SearchEngine
import dev.tvbrowse.browser.debug.DebugHooks
import dev.tvbrowse.browser.engine.webview.NavigationEventKind
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** T-23: exercise Settings through the HUD, then read back live and newly created WebViews. */
@RunWith(AndroidJUnit4::class)
class SettingsIntegrationTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun changesEngineAndSafeBrowsingForLiveAndNewViews() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val debug = DebugHooks.from(instrumentation.targetContext)
        val hooks = debug.webViewTestHooks()
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(BrowserRobot.PAGE_A_TEXT)
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.LOADING_PANEL) }
            robot.pressKey("MENU")
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
            repeat(2) { robot.pressKey("DPAD_DOWN") }
            robot.waitUntilFocused("hud_settings")
            robot.pressKey("DPAD_CENTER")
            robot.waitUntilFocused("settings_engine")
            robot.pressKey("DPAD_CENTER")
            robot.waitUntilFocused("settings_engine_bing")
            repeat(2) { robot.pressKey("DPAD_DOWN") }
            robot.waitUntilFocused("settings_engine_ecosia")
            robot.pressKey("DPAD_CENTER")
            robot.waitUntilFocused("settings_engine")
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                runBlocking { debug.preferences().values.first().engine == SearchEngine.Ecosia }
            }
            repeat(2) { robot.pressKey("DPAD_DOWN") }
            robot.waitUntilFocused("settings_safe_browsing")
            val live = AtomicReference<Boolean?>()
            try {
                if (safeBrowsingState() == ToggleableState.On) robot.pressKey("DPAD_CENTER")
                compose.waitUntil(PAGE_TIMEOUT_MS) { safeBrowsingState() == ToggleableState.Off }
                compose.waitUntil(PAGE_TIMEOUT_MS) {
                    instrumentation.runOnMainSync { live.set(hooks.liveSafeBrowsingEnabled()) }
                    live.get() == false
                }
                val fresh = AtomicReference<Boolean>()
                instrumentation.runOnMainSync {
                    fresh.set(hooks.readBackSecuritySettings(instrumentation.targetContext).safeBrowsingEnabled)
                }
                assertEquals(false, fresh.get())
            } finally {
                if (safeBrowsingState() == ToggleableState.Off) {
                    robot.pressKey("DPAD_CENTER")
                    compose.waitUntil(PAGE_TIMEOUT_MS) { safeBrowsingState() == ToggleableState.On }
                    compose.waitUntil(PAGE_TIMEOUT_MS) {
                        instrumentation.runOnMainSync { live.set(hooks.liveSafeBrowsingEnabled()) }
                        live.get() == true
                    }
                }
            }
            repeat(2) { robot.pressKey("DPAD_UP") }
            robot.waitUntilFocused("settings_engine")
            robot.pressKey("DPAD_CENTER")
            robot.waitUntilFocused("settings_engine_bing")
            robot.pressKey("DPAD_CENTER")
            robot.waitUntilFocused("settings_engine")
            robot.pressKey("BACK")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists("settings") }
        }
    }

    @Test
    fun settingsBackKeepsPageAndPausesVideo() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("settings-video.html"))
            robot.waitForPageText("Settings video test")
            robot.moveCursorToElementWithDpad("play")
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { videoTime() > 0.5 }
            val viewId = robot.liveWebViewId()
            assertNotNull(viewId)
            robot.clearNavigationTrace()
            robot.pressKey("MENU")
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
            repeat(2) { robot.pressKey("DPAD_DOWN") }
            robot.waitUntilFocused("hud_settings")
            robot.pressKey("DPAD_CENTER")
            robot.waitUntilFocused("settings_engine")
            val before = videoTime()
            // This is an observation interval to detect continuing playback, not synchronization.
            CountDownLatch(1).await(2, TimeUnit.SECONDS)
            val after = videoTime()
            assertTrue("video time unavailable behind Settings", before >= 0 && after >= 0)
            assertTrue("video advanced behind Settings: $before -> $after", after - before < 0.25)
            robot.pressKey("BACK")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists("settings") }
            robot.waitForPageText("Settings video test")
            assertEquals("Settings must retain the same WebView", viewId, robot.liveWebViewId())
            val reloaded = robot.navigationTrace().any { it.kind == NavigationEventKind.Started }
            assertFalse("Settings must not reload the page", reloaded)
        }
    }

    private fun videoTime(): Double = robot.evaluate("document.getElementById('video').currentTime")
        ?.toDoubleOrNull() ?: -1.0

    private fun safeBrowsingState(): ToggleableState? =
        compose.onNodeWithTag("settings_safe_browsing").fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.ToggleableState)
}
