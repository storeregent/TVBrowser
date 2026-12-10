package dev.tvbrowse.browser

import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Compose renders the merged nogms disclosure, not a Play-build statement. */
@RunWith(AndroidJUnit4::class)
class PrivacyDisclosureTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun welcomeShowsNogmsDisclosureWithoutPlayWording() {
        assumeTrue(
            "API 26 TV image has an unsupported WebView; Welcome is behind the version guard",
            Build.VERSION.SDK_INT >= FIRST_SUPPORTED_TEST_API,
        )
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(OBSERVATION_TIMEOUT_MS) {
                compose.onAllNodesWithText("TVBrowse does not send crash reports.").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("TVBrowse does not send crash reports.").assertIsDisplayed()
            compose.onNodeWithText("Play", substring = true, ignoreCase = true).assertDoesNotExist()
        }
    }

    private companion object {
        const val FIRST_SUPPORTED_TEST_API = 36
        const val OBSERVATION_TIMEOUT_MS = 30_000L
    }
}
