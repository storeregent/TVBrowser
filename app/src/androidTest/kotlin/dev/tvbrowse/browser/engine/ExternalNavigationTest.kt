package dev.tvbrowse.browser.engine

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExternalNavigationTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun confirmedUnknownSchemeReportsNoApp() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("w13-scheme.html"))
            robot.waitForPageText("External link test page")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.LOADING_PANEL) }
            robot.moveCursorToElementWithDpad("to-next")
            robot.pressKey("DPAD_CENTER")
            robot.waitUntilFocused(BrowserTestTags.EXTERNAL_CANCEL)
            robot.pressKey("DPAD_RIGHT")
            robot.waitUntilFocused(BrowserTestTags.EXTERNAL_OPEN)
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.MESSAGE) }
            robot.waitForPageText("External link test page")
        }
    }

    @Test
    fun t16CancelIsFocusedAndKeepsThePage() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("w13-scheme.html"))
            robot.waitForPageText("External link test page")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.LOADING_PANEL) }
            robot.moveCursorToElementWithDpad("to-next")
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.EXTERNAL_DIALOG) }
            robot.waitUntilFocused(BrowserTestTags.EXTERNAL_CANCEL)
            compose.onNodeWithTag(BrowserTestTags.EXTERNAL_CANCEL).assertIsFocused()
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.EXTERNAL_DIALOG) }
            robot.waitForPageText("External link test page")
        }
    }
}
