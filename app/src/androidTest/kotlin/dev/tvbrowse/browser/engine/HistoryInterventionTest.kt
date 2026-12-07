package dev.tvbrowse.browser.engine

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_B_TEXT
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Why T-2 opens page B with the remote (Lead review R-5 of #62). It records a Chromium behaviour, not an app
 * rule: `evaluateJavascript` runs without user activation, so a script `click()` navigates from a page that never
 * had user activation. Chromium's history manipulation intervention then marks that page skippable, and
 * `WebView.canGoBack()` skips it (`NavigationControllerImpl::SetShouldSkipOnBackForwardUIIfNeeded` and
 * `GetIndexWithSkipping`). With nothing left to go back to, the app's Back shows Home (TECH_SPEC §3.5 case 2).
 * The `via=script-click` query marks this load in the JSONL; the smoke summary quotes its `can_go_back`.
 */
@RunWith(AndroidJUnit4::class)
class HistoryInterventionTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun scriptClickWithoutUserActivationLeavesNothingToGoBackTo() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(PAGE_A_TEXT)
            robot.evaluate(
                "var link = document.getElementById('to-b'); link.href = 'b.html?via=script-click'; link.click()",
            )
            robot.waitForPageText(PAGE_B_TEXT)

            assertEquals("canGoBack on page B after a script click", false, robot.canGoBack())
            robot.pressKey("BACK")
            robot.waitForHome()
        }
    }
}
