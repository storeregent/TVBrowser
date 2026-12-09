package dev.tvbrowse.browser.engine

import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.core.engine.WebViewStatus
import dev.tvbrowse.browser.core.engine.WebViewVersionPolicy
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import dev.tvbrowse.browser.feature.browser.R
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * NFR-12 (brief §4.3) on the device's real WebView: a supported version opens the page; an older one shows
 * "Please update Android System WebView" and no WebView is created. Each emulator proves the branch its WebView
 * falls in; the PR records which. "Missing" cannot be produced on a CI emulator (NOT TESTED here; the JVM test
 * covers the decision).
 */
@RunWith(AndroidJUnit4::class)
class WebViewGuardTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)

    @Test
    fun versionGuardMatchesTheInstalledWebView() {
        robot.resetEngine()
        val status = WebViewVersionPolicy.decide(robot.webViewVersion)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ActivityScenario.launch(MainActivity::class.java).use {
            when (status) {
                is WebViewStatus.Supported -> {
                    robot.typeAddress(robot.pageUrl("a.html"))
                    robot.waitForPageText(BrowserRobot.PAGE_A_TEXT)
                    assertNotNull(robot.liveWebViewId())
                }
                is WebViewStatus.TooOld -> {
                    compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.MESSAGE) }
                    compose.onNodeWithTag(BrowserTestTags.MESSAGE)
                        .assertTextEquals(context.getString(R.string.message_webview_too_old))
                    assertNull(robot.liveWebViewId())
                }
                WebViewStatus.Missing -> throw AssertionError("the CI emulator images ship a WebView")
            }
        }
    }
}
