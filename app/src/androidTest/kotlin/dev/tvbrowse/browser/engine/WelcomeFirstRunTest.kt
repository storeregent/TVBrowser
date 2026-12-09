package dev.tvbrowse.browser.engine

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.debug.DebugHooks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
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
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists("welcome") }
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
        }
    }

    private fun suggestionState(): ToggleableState? =
        compose.onNodeWithTag("welcome_suggestions").fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.ToggleableState)
}
