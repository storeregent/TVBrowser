package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.UrlDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** L-1/L-3: a passive HUD does not intercept Back, but focused chrome does. */
class HudReducerTest {
    private val home = BrowserReducer.initialState(openTabs = 1)
    private val url = "https://example.com/"

    @Test
    fun lostHudFocusHidesChromeAndClosesTheMenu() {
        val state = home.copy(screen = Screen.Page, hudVisible = true, hudFocused = true, hudMenuOpen = true)
        val result = BrowserReducer.reduce(state, BrowserIntent.HudFocusLost(state.hudFocusRequest))
        assertFalse(result.state.hudVisible)
        assertFalse(result.state.hudFocused)
        assertFalse(result.state.hudMenuOpen)
    }

    @Test
    fun submissionShowsRequestedUrlAndPassiveLoadingImmediately() {
        val page = BrowserReducer.reduce(home, BrowserIntent.SubmitAddress(UrlDecision.Allowed(url))).state
        assertEquals(url, page.pageUrl)
        assertTrue(page.loading)
        assertTrue(page.hudVisible)
        assertFalse(page.hudFocused)
    }

    @Test
    fun submittingFromHudReturnsFocusToThePageWhileLoading() {
        val focused = home.copy(screen = Screen.Page, pageUrl = url, hudVisible = true, hudFocused = true)
        val result = BrowserReducer.reduce(focused, BrowserIntent.SubmitAddress(UrlDecision.Allowed("https://c.test")))
        assertEquals(EngineCommand.LoadUrl("https://c.test", newRoot = false), result.command)
        assertTrue(result.state.loading)
        assertTrue(result.state.hudVisible)
        assertFalse(result.state.hudFocused)
    }

    @Test
    fun visibleCommitFinishesLoadingAndIdleHideOnlyAffectsPassiveHud() {
        val loading = home.copy(screen = Screen.Page, pageUrl = url, loading = true, hudVisible = true)
        val visible = BrowserReducer.reduce(loading, BrowserIntent.Engine(EngineEvent.PageVisualCommit(url, 0))).state
        assertFalse(visible.loading)
        assertTrue(visible.hudVisible)
        val hidden = BrowserReducer.reduce(visible, BrowserIntent.HidePassiveHud).state
        assertFalse(hidden.hudVisible)
        val focused = visible.copy(hudFocused = true)
        assertEquals(focused, BrowserReducer.reduce(focused, BrowserIntent.HidePassiveHud).state)
    }

    @Test
    fun backWithPassiveHudGoesBackImmediately() {
        val page = home.copy(screen = Screen.Page, canGoBack = true, hudVisible = true)
        val back = BrowserReducer.reduce(page, BrowserIntent.Back)
        assertEquals(EngineCommand.GoBack, back.command)
        assertEquals(Screen.Page, back.state.screen)
    }

    @Test
    fun hudBackButtonNavigatesEvenWhenHudHasFocus() {
        val page = home.copy(screen = Screen.Page, canGoBack = true, hudVisible = true, hudFocused = true)
        val result = BrowserReducer.reduce(page, BrowserIntent.NavigateBack)
        assertEquals(EngineCommand.GoBack, result.command)
        assertEquals(Screen.Page, result.state.screen)
    }

    @Test
    fun backClosesFocusedHudBeforeNavigating() {
        val page = home.copy(screen = Screen.Page, canGoBack = true, hudVisible = true, hudFocused = true)
        val back = BrowserReducer.reduce(page, BrowserIntent.Back)
        assertNull(back.command)
        assertFalse(back.state.hudFocused)
        assertFalse(back.state.hudVisible)
    }

    @Test
    fun backClosesMenuBeforeFocusedHud() {
        val page = home.copy(screen = Screen.Page, canGoBack = true, hudVisible = true, hudFocused = true)
        val menu = BrowserReducer.reduce(page, BrowserIntent.OpenHudMenu).state
        assertTrue(menu.hudMenuOpen)
        val back = BrowserReducer.reduce(menu, BrowserIntent.Back)
        assertNull(back.command)
        assertFalse(back.state.hudMenuOpen)
        assertFalse(back.state.hudFocused)
        assertFalse(back.state.hudVisible)
    }

    @Test
    fun longOkAndMenuKeyToggleTheMenuAndReturnFocusToThePage() {
        val page = home.copy(screen = Screen.Page, pageUrl = url)
        // Both remote gestures deliver the same intent.
        repeat(2) {
            val opened = BrowserReducer.reduce(page, BrowserIntent.OpenHudMenu).state
            assertTrue(opened.hudMenuOpen)
            assertTrue(opened.hudFocused)
            val closed = BrowserReducer.reduce(opened, BrowserIntent.OpenHudMenu).state
            assertFalse(closed.hudMenuOpen)
            assertFalse(closed.hudFocused)
            assertFalse(closed.hudVisible)
            assertEquals(Screen.Page, closed.screen)
        }
    }

    @Test
    fun aQueuedPageFocusChecksCurrentHudAndModalState() {
        var state = home.copy(screen = Screen.Page, hudFocused = false)
        val stillAllowed = { pageFocusAllowed(state) }
        assertTrue(stillAllowed())
        state = state.copy(hudFocused = true, hudMenuOpen = true)
        assertFalse(stillAllowed())
        state = state.copy(hudFocused = false, signInDialog = true)
        assertFalse(stillAllowed())
        state = state.copy(signInDialog = false, screen = Screen.Home)
        assertFalse(stillAllowed())
    }

    @Test
    fun reopeningMenuInvalidatesOldFocusLoss() {
        val page = home.copy(screen = Screen.Page)
        val first = BrowserReducer.reduce(page, BrowserIntent.OpenHudMenu).state
        val closed = BrowserReducer.reduce(first, BrowserIntent.HudFocusLost(first.hudFocusRequest)).state
        val reopened = BrowserReducer.reduce(closed, BrowserIntent.OpenHudMenu).state
        assertTrue(reopened.hudMenuOpen)
        assertTrue(reopened.hudFocusRequest > first.hudFocusRequest)
        val stale = BrowserReducer.reduce(reopened, BrowserIntent.HudFocusLost(first.hudFocusRequest)).state
        assertEquals(reopened, stale)
        assertTrue(stale.hudMenuOpen)
        val current = BrowserReducer.reduce(stale, BrowserIntent.HudFocusLost(stale.hudFocusRequest)).state
        assertFalse(current.hudMenuOpen)
    }

    @Test
    fun explicitModeToggleCloseDoesNotDependOnFocusCallback() {
        val page = home.copy(screen = Screen.Page)
        val opened = BrowserReducer.reduce(page, BrowserIntent.OpenHudMenu).state
        val closed = BrowserReducer.reduce(opened, BrowserIntent.CloseHud).state
        assertFalse(closed.hudMenuOpen)
        assertFalse(closed.hudFocused)
        assertFalse(closed.hudVisible)
    }

    @Test
    fun focusHudRequestsAnewGenerationEvenWhenAlreadyFocused() {
        val page = home.copy(screen = Screen.Page)
        val first = BrowserReducer.reduce(page, BrowserIntent.FocusHud).state
        val second = BrowserReducer.reduce(first, BrowserIntent.FocusHud).state
        assertTrue(second.hudFocusRequest > first.hudFocusRequest)
        assertEquals(second, BrowserReducer.reduce(second, BrowserIntent.HudFocusLost(first.hudFocusRequest)).state)
    }
}
