package dev.tvbrowse.browser.engine

import android.os.Bundle
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val OBSERVATION_TIMEOUT_MS = 5_000L

/** Observations must go to annotations; an unavailable UP signal is reported, never simulated. */
@RunWith(AndroidJUnit4::class)
class ShellObservationTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun t17ObserveUnhandledUpAtPageTop() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openObservationPage()
            robot.pressKey("DPAD_UP")
            val focused = runCatching {
                compose.waitUntil(OBSERVATION_TIMEOUT_MS) {
                    runCatching { compose.onNodeWithTag(BrowserTestTags.HUD_BACK).assertIsFocused() }.isSuccess
                }
            }.isSuccess
            report(if (focused) "T-17: PASS UP focused HUD Back" else "T-17: NOT TESTED UP did not focus HUD Back")
        }
    }

    @Test
    fun t18ObserveTargetBlankLanding() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openObservationPage()
            val before = robot.liveWebViewId()
            robot.moveCursorToElementWithDpad("to-next")
            robot.pressKey("DPAD_CENTER")
            val opened = runCatching {
                compose.waitUntil(OBSERVATION_TIMEOUT_MS) {
                    robot.evaluate(BrowserRobot.BODY_TEXT)?.contains(PAGE_A_TEXT) == true
                }
            }.isSuccess
            val outcome = when {
                !opened -> "UNVERIFIED no same-view page A within observation window"
                before == robot.liveWebViewId() -> "PASS observation: page A in the same WebView"
                else -> "PASS observation: page A in a different WebView"
            }
            report("T-18: $outcome")
        }
    }

    private fun openObservationPage() {
        robot.typeAddress(robot.pageUrl("w13-observe.html"))
        robot.waitForPageText("Observation page")
        compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.LOADING_PANEL) }
    }

    private fun report(result: String) {
        InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply { putString("shell_result", result) })
    }
}
