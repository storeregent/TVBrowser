package dev.tvbrowse.browser

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import dev.tvbrowse.browser.core.ui.R as UiR

/** Instrumented smoke test (brief §4.8): the app starts and the user sees the Home wordmark. */
@RunWith(AndroidJUnit4::class)
class HomeSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeShowsTheWordmark() {
        val wordmark = composeRule.activity.getString(UiR.string.home_wordmark)

        composeRule.onNodeWithText(wordmark).assertIsDisplayed()
        composeRule.onNodeWithTag(BrowserTestTags.HOME_CLOCK).assertIsDisplayed()
        composeRule.onNodeWithTag(BrowserTestTags.ADDRESS_FIELD).assertIsFocused()
    }
}
