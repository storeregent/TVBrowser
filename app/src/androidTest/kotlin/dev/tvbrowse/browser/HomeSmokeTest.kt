package dev.tvbrowse.browser

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.core.engine.WebViewStatus
import dev.tvbrowse.browser.core.engine.WebViewVersionPolicy
import dev.tvbrowse.browser.debug.DebugHooks
import dev.tvbrowse.browser.engine.engineComposeRule
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import dev.tvbrowse.browser.feature.browser.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import dev.tvbrowse.browser.core.ui.R as UiR

/** Instrumented smoke test (brief §4.8): the app starts and the user sees the Home wordmark. */
@RunWith(AndroidJUnit4::class)
class HomeSmokeTest {
    @get:Rule
    val composeRule = engineComposeRule()

    @Test
    fun homeShowsTheWordmark() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var activity: MainActivity
            scenario.onActivity { activity = it }
            val status = WebViewVersionPolicy.decide(DebugHooks.from(activity).processOwner().currentWebViewVersion())
            if (status is WebViewStatus.Supported) {
                composeRule.waitUntil(30_000) {
                    composeRule.onAllNodes(hasTestTag(BrowserTestTags.ADDRESS_FIELD)).fetchSemanticsNodes().isNotEmpty()
                }
                composeRule.onNodeWithText(activity.getString(UiR.string.home_wordmark)).assertIsDisplayed()
                composeRule.onNodeWithTag(BrowserTestTags.HOME_CLOCK).assertIsDisplayed()
                composeRule.onNodeWithTag(BrowserTestTags.ADDRESS_FIELD).assertIsFocused()
            } else {
                val message = if (status is WebViewStatus.TooOld) {
                    R.string.message_webview_too_old
                } else {
                    R.string.message_webview_missing
                }
                composeRule.onNodeWithText(activity.getString(message)).assertIsDisplayed()
            }
        }
    }
}
