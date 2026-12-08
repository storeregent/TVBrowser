package dev.tvbrowse.browser.engine

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.webview.NavigationEventKind
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** T-15: errors must be visible, focused and retry the same URL. HTTP pages are not replaced. */
@RunWith(AndroidJUnit4::class)
class ErrorPanelTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun t15DnsFailureShowsRetryAndRetries() {
        assertErrorAndRetry("http://tvbrowse-does-not-exist.invalid/", "Address not found")
    }

    @Test
    fun t15RefusedPortShowsRetryAndRetries() {
        assertErrorAndRetry("http://10.0.2.2:1/", "Unable to connect")
    }

    private fun assertErrorAndRetry(url: String, title: String) {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(url)
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.ERROR_PANEL) }
            robot.waitUntilFocused(BrowserTestTags.ERROR_PRIMARY)
            compose.onNodeWithTag(BrowserTestTags.ERROR_PRIMARY).assertIsFocused()
            compose.onNodeWithTag(BrowserTestTags.ERROR_TITLE).assertTextEquals(title)
            robot.clearNavigationTrace()
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                robot.navigationTrace().any { event -> event.kind == NavigationEventKind.Started && event.url == url }
            }
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.ERROR_PANEL) }
        }
    }
}
