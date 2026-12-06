package dev.tvbrowse.browser.engine

import android.os.Process
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** T-3 and T-4 (brief §4.6, FR-43, TECH_SPEC §3.5 case 4): `chrome://crash` in a debug build. */
@RunWith(AndroidJUnit4::class)
class RendererRecoveryTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    /** From page A: Back shows Home (A is the first page), then `chrome://crash` kills the renderer. */
    private fun crashFromPageA() {
        robot.pressKey("BACK")
        robot.waitForHome()
        robot.typeAddress("chrome://crash")
    }

    @Test
    fun t3CrashReloadsTheLastRealPageInTheSameProcess() {
        val pid = Process.myPid()
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(PAGE_A_TEXT)

            crashFromPageA()

            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.recoveredCount() == 1 }
            robot.waitForPageText(PAGE_A_TEXT)
            assertEquals(pid, Process.myPid())
            assertEquals(1, robot.recoveredCount())
            compose.onNodeWithText("Renderer crashes recovered: 1", substring = true).assertIsDisplayed()
            // Case 4 (W1–2 limit): the reloaded page is the first page, so Back shows Home.
            robot.pressKey("BACK")
            robot.waitForHome()
        }
    }

    @Test
    fun t4ThirdCrashInTheWindowShowsTheLimitMessageAndOkDismissesIt() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(PAGE_A_TEXT)
            for (expected in 1..2) {
                crashFromPageA()
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.recoveredCount() == expected }
                robot.waitForPageText(PAGE_A_TEXT)
            }

            crashFromPageA()

            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.RECOVERY_LIMIT) }
            assertEquals(2, robot.recoveredCount())
            robot.waitUntilFocused(BrowserTestTags.RECOVERY_LIMIT_DISMISS)
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.RECOVERY_LIMIT) }
            robot.waitForHome()
            compose.onNodeWithTag(BrowserTestTags.ADDRESS_FIELD).assertIsDisplayed()
        }
    }
}
