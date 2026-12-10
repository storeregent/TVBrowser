package dev.tvbrowse.browser.engine

import android.os.Build
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.debug.DebugHooks
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** T-19: run once in a fresh app process and data state before the remaining browser suite. */
@FreshProcessFirstRun
@RunWith(AndroidJUnit4::class)
class WelcomeFirstRunTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Test
    fun firstRunHasNoWebViewAndDpadCanCompleteWelcome() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val hooks = DebugHooks.from(instrumentation.targetContext).webViewTestHooks()
        val constructions = AtomicInteger(-1)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists("welcome") }
            compose.onNodeWithTag("welcome_title").assertIsDisplayed()
            compose.onNodeWithTag("welcome_suggestions").assertIsDisplayed()
            compose.onNodeWithTag("welcome_continue").assertIsDisplayed()
            instrumentation.runOnMainSync { constructions.set(hooks.constructionCount()) }
            assertEquals("no WebView constructed on Welcome", 0, constructions.get())
            assertNull(robot.liveWebViewId())
            assertEquals(0, compose.onAllNodes(hasText("Selected")).fetchSemanticsNodes().size)
            assertEquals(ToggleableState.On, suggestionState())

            robot.waitUntilFocused("welcome_engine_bing")
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                compose.onAllNodes(hasText("Selected")).fetchSemanticsNodes().size == 1
            }
            repeat(5) { robot.pressKey("DPAD_DOWN") }
            robot.waitUntilFocused("welcome_suggestions")
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { suggestionState() == ToggleableState.Off }
            instrumentation.runOnMainSync { constructions.set(hooks.constructionCount()) }
            assertEquals("still no WebView before Continue", 0, constructions.get())
            assertNull(robot.liveWebViewId())
            robot.pressKey("DPAD_DOWN")
            robot.waitUntilFocused("welcome_continue")
            robot.pressKey("DPAD_CENTER")
            robot.waitForHome()
            // T-25: the same two-action address path as T-10, now reached through Welcome.
            serverGet("i1-reset")
            try {
                robot.waitUntilFocused(BrowserTestTags.ADDRESS_FIELD)
                robot.pressKey("DPAD_CENTER")
                // Focus alone precedes the asynchronous IME window/input-session transition. Injecting
                // keys during that transition can lose them; wait for the real keyboard, not a delay.
                compose.waitUntil(PAGE_TIMEOUT_MS) { keyboardReady(scenario) }
                robot.typeText(robot.pageUrl("i1-pending"))
                robot.pressKey("ENTER")
                compose.waitUntil(PAGE_TIMEOUT_MS) { serverGet("i1-pending-state") == "pending" }
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.LOADING_PANEL) }
                serverGet("i1-release")
                robot.waitForPageText("I-1 pending destination")
            } finally {
                serverGet("i1-release")
            }
        }
        // T-20: persisted completion survives Activity relaunch.
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.waitForHome()
            assertFalse(robot.exists("welcome"))
        }
    }

    private fun keyboardReady(scenario: ActivityScenario<MainActivity>): Boolean {
        val ready = AtomicBoolean(false)
        scenario.onActivity { activity ->
            val input = activity.getSystemService(InputMethodManager::class.java)
            val visible = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.window.decorView.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true
            } else {
                true // Pre-R has no reliable IME visibility API; require an active input connection.
            }
            ready.set(visible && input.isAcceptingText)
        }
        return ready.get()
    }

    private fun serverGet(path: String): String {
        val connection = URL(robot.pageUrl(path)).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun suggestionState(): ToggleableState? =
        compose.onNodeWithTag("welcome_suggestions").fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.ToggleableState)
}
