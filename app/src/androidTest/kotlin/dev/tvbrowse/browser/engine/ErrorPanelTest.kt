package dev.tvbrowse.browser.engine

import android.os.Bundle
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.webview.NavigationEventKind
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import dev.tvbrowse.browser.feature.browser.BrowserViewModel
import dev.tvbrowse.browser.feature.browser.PageError
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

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
        assertErrorAndRetry("DNS", "http://tvbrowse-does-not-exist.invalid/", "Address not found")
    }

    @Test
    fun t15RefusedPortShowsRetryAndRetries() {
        assertErrorAndRetry("refused", "http://10.0.2.2:59999/", "Unable to connect")
    }

    private fun assertErrorAndRetry(case: String, url: String, title: String) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.clearNavigationTrace()
            try {
                robot.typeAddress(url)
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.ERROR_PANEL) }
                robot.waitUntilFocused(BrowserTestTags.ERROR_PRIMARY)
                compose.onNodeWithTag(BrowserTestTags.ERROR_PRIMARY).assertIsFocused()
                val pageFocused = AtomicBoolean()
                scenario.onActivity { pageFocused.set(it.engineSurface.hasPageFocus()) }
                assertFalse("WebView must not hold focus under the error panel", pageFocused.get())
                compose.onNodeWithTag(BrowserTestTags.ERROR_TITLE).assertTextEquals(title)
                val previousEvents = robot.navigationTrace().size
                robot.pressKey("DPAD_CENTER")
                compose.waitUntil(PAGE_TIMEOUT_MS) {
                    robot.navigationTrace().drop(previousEvents).any { event ->
                        event.kind == NavigationEventKind.Started && event.url == url
                    }
                }
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.ERROR_PANEL) }
                robot.waitUntilFocused(BrowserTestTags.ERROR_PRIMARY)
                scenario.onActivity { pageFocused.set(it.engineSurface.hasPageFocus()) }
                assertFalse("WebView took focus after retry failure", pageFocused.get())
                robot.pressKey("DPAD_RIGHT")
                robot.waitUntilFocused(BrowserTestTags.ERROR_SECONDARY)
                robot.pressKey("DPAD_CENTER")
                robot.waitForHome()
                robot.typeAddress(robot.pageUrl("a.html"))
                robot.waitForPageText(BrowserRobot.PAGE_A_TEXT)
                compose.waitUntil(PAGE_TIMEOUT_MS) {
                    scenario.onActivity { pageFocused.set(it.engineSurface.hasPageFocus()) }
                    pageFocused.get()
                }
            } finally {
                val state = AtomicReference<String>()
                scenario.onActivity { activity ->
                    val value = ViewModelProvider(activity)[BrowserViewModel::class.java].state.value
                    val error = when (val current = value.pageError) {
                        is PageError.Network -> "Network:${current.failure}"
                        is PageError.Ssl -> "SSL:${current.errorType}"
                        null -> "none"
                    }
                    state.set("screen=${value.screen},error=$error,loading=${value.loading},id=${value.navigationId}")
                }
                val trace = robot.describeNavigationTrace().ifEmpty { "no callbacks observed" }
                val status = Bundle().apply { putString("shell_result", "T-15 $case: ${state.get()}; $trace") }
                InstrumentationRegistry.getInstrumentation().sendStatus(0, status)
            }
        }
    }
}
