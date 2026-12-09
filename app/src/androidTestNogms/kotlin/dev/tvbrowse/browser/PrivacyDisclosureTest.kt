package dev.tvbrowse.browser

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.core.ui.theme.TvBrowseTheme
import dev.tvbrowse.browser.feature.browser.WelcomeScreen
import dev.tvbrowse.browser.feature.browser.WelcomeState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose renders the merged nogms disclosure, not a Play-build statement. */
@RunWith(AndroidJUnit4::class)
class PrivacyDisclosureTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun welcomeShowsNogmsDisclosureWithoutPlayWording() {
        compose.setContent { TvBrowseTheme { WelcomeScreen(WelcomeState(), false) {} } }
        compose.onNodeWithText("TVBrowse does not send crash reports.").assertIsDisplayed()
        compose.onNodeWithText("Play", substring = true, ignoreCase = true).assertDoesNotExist()
    }
}
