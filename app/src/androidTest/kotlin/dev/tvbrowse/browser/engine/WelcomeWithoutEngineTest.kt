package dev.tvbrowse.browser.engine

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** T-22 requires a second cleared-data instrumentation invocation after the main regression suite. */
@FreshProcessFirstRun
@RunWith(AndroidJUnit4::class)
class WelcomeWithoutEngineTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Test
    fun backDoesNotCompleteAndEmptyChoiceOpensPicker() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists("welcome") }
            robot.pressKey("BACK")
            compose.waitUntil(PAGE_TIMEOUT_MS) { scenario.state == Lifecycle.State.DESTROYED }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists("welcome") }
            robot.waitUntilFocused("welcome_engine_bing")
            repeat(6) { robot.pressKey("DPAD_DOWN") }
            robot.waitUntilFocused("welcome_continue")
            robot.pressKey("DPAD_CENTER")
            robot.waitForHome()
            assertFalse(robot.exists("welcome"))
            robot.typeAddress("weather lahore")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists("search_engine_picker") }
            robot.pressKey("BACK")
            robot.waitForHome()
        }
    }
}
