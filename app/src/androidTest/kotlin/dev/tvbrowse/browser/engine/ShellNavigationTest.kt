package dev.tvbrowse.browser.engine

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_B_TEXT
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URL

/** Shell remote navigation and FR-56 against the local test server. */
@RunWith(AndroidJUnit4::class)
class ShellNavigationTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun t9AndT10AddressAndLoadingPanelPrecedeThePageWithinPressBudget() {
        serverGet("i1-reset")
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                var actions = 0
                robot.waitForHome()
                robot.waitUntilFocused(BrowserTestTags.ADDRESS_FIELD)
                robot.pressKey("DPAD_CENTER")
                actions++
                val url = robot.pageUrl("i1-pending")
                robot.typeText(url)
                robot.pressKey("ENTER")
                actions++
                compose.waitUntil(PAGE_TIMEOUT_MS) { serverGet("i1-pending-state") == "pending" }
                compose.onNodeWithTag(BrowserTestTags.LOADING_PANEL).assertIsDisplayed()
                val shownUrl = compose.onNodeWithTag(BrowserTestTags.HUD_URL).fetchSemanticsNode()
                    .config.getOrNull(SemanticsProperties.EditableText)?.text
                assertEquals(url, shownUrl)
                assertEquals(2, actions)
                serverGet("i1-release")
                robot.waitForPageText("I-1 pending destination")
                waitForPage()
            }
        } finally {
            serverGet("i1-release")
        }
    }

    @Test
    fun t11HomeFromDeepPageTakesTwoRemoteActions() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openDeepPage()
            var actions = 0
            robot.shell("input keyevent --longpress DPAD_CENTER")
            actions++
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
            robot.pressKey("DPAD_CENTER")
            actions++
            robot.waitForHome()
            assertEquals(2, actions)
        }
    }

    @Test
    fun t12NewSiteFromHomeHasNoEarlierBackHistory() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openDeepPage()
            robot.shell("input keyevent --longpress DPAD_CENTER")
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
            robot.pressKey("DPAD_CENTER")
            robot.waitForHome()
            robot.typeAddress(robot.pageUrl("i1-final.html"))
            robot.waitForPageText("I-1 redirect destination")
            waitForPage()
            robot.pressKey("BACK")
            robot.waitForHome()
        }
    }

    @Test
    fun t13PassiveHudDoesNotConsumeBack() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openDeepPage()
            compose.onNodeWithTag(BrowserTestTags.HUD).assertIsDisplayed()
            robot.pressKey("BACK")
            robot.waitForPageText(PAGE_A_TEXT)
            waitForPage()
        }
    }

    @Test
    fun focusedHudBackButtonNavigatesThePage() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openDeepPage()
            robot.shell("input keyevent --longpress DPAD_CENTER")
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
            compose.onNodeWithTag(BrowserTestTags.HUD_BACK).performSemanticsAction(SemanticsActions.RequestFocus)
            robot.waitUntilFocused(BrowserTestTags.HUD_BACK)
            robot.pressKey("DPAD_CENTER")
            robot.waitForPageText(PAGE_A_TEXT)
            waitForPage()
        }
    }

    @Test
    fun t14TypedGoogleAccountShowsTheFocusedDialog() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress("accounts.google.com")
            assertSignInDialog()
            robot.pressKey("DPAD_CENTER")
            robot.waitForHome()
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.SIGN_IN_DIALOG) }
        }
    }

    @Test
    fun t14RedirectToGoogleAccountKeepsThePreviousPage() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("w13-sign-in.html"))
            robot.waitForPageText("Sign in test page")
            waitForPage()
            robot.moveCursorToElementWithDpad("to-next")
            robot.pressKey("DPAD_CENTER")
            assertSignInDialog()
            robot.pressKey("DPAD_CENTER")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.SIGN_IN_DIALOG) }
            robot.waitForPageText("Sign in test page")
        }
    }

    private fun assertSignInDialog() {
        compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.SIGN_IN_DIALOG) }
        robot.waitUntilFocused(BrowserTestTags.SIGN_IN_OK)
        compose.onNodeWithTag(BrowserTestTags.SIGN_IN_OK).assertIsFocused()
    }

    private fun openDeepPage() {
        robot.typeAddress(robot.pageUrl("a.html"))
        robot.waitForPageText(PAGE_A_TEXT)
        waitForPage()
        robot.moveCursorToElementWithDpad("to-b")
        robot.pressKey("DPAD_CENTER")
        robot.waitForPageText(PAGE_B_TEXT)
        waitForPage()
    }

    private fun serverGet(path: String): String {
        val connection = URL(robot.pageUrl(path)).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = SERVER_TIMEOUT_MS
            connection.readTimeout = SERVER_TIMEOUT_MS
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun waitForPage() {
        compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.LOADING_PANEL) }
    }
}

private const val SERVER_TIMEOUT_MS = 5_000
