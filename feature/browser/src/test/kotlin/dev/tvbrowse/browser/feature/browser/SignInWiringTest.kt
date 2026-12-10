package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.TabManager
import dev.tvbrowse.browser.core.engine.UrlPolicy
import dev.tvbrowse.browser.core.engine.testing.FakeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** FR-56 must block both a typed URL and a page/redirect, without replacing the previous screen. */
@OptIn(ExperimentalCoroutinesApi::class)
class SignInWiringTest {
    private val dispatcher = StandardTestDispatcher()
    private val engine = FakeEngine()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun typedGoogleAccountShowsDialogWithoutLoading() {
        val viewModel = BrowserViewModel(TabManager(), engine, UrlPolicy(false), TestBrowserPreferences())
        viewModel.onAddressSubmitted("accounts.google.com")
        assertTrue(viewModel.state.value.signInDialog)
        assertEquals(Screen.Home, viewModel.state.value.screen)
        assertFalse(engine.commands.any { it is EngineCommand.LoadUrl })
        assertFalse(viewModel.state.value.loading)
    }

    @Test
    fun aBlockedRedirectKeepsThePreviousPageAndEndsLoading() {
        val previous = UiState(screen = Screen.Page, openTabs = 1, pageUrl = "https://example.com/", loading = true)
        val blocked = BrowserReducer.reduce(previous, BrowserIntent.Engine(EngineEvent.SignInBlocked)).state
        assertTrue(blocked.signInDialog)
        assertEquals(previous.pageUrl, blocked.pageUrl)
        assertFalse(blocked.loading)
        val dismissed = BrowserReducer.reduce(blocked, BrowserIntent.DismissSignIn).state
        assertFalse(dismissed.signInDialog)
        assertEquals(Screen.Page, dismissed.screen)
        assertFalse(BrowserReducer.reduce(blocked, BrowserIntent.Back).state.signInDialog)
    }
}
