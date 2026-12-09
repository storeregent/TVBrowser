package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.UrlDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** Back case 3: leaving for Home and opening a new address must not revive earlier pages. */
class RootNavigationTest {
    private val home = BrowserReducer.initialState(openTabs = 1)

    @Test
    fun homeStopsThePageAndTheNextAddressStartsANewRoot() {
        val pageB = home.copy(screen = Screen.Page, canGoBack = true, pageUrl = "https://example.com/b")
        val goHome = BrowserReducer.reduce(pageB, BrowserIntent.GoHome)
        assertEquals(Screen.Home, goHome.state.screen)
        assertEquals(EngineCommand.StopForHome, goHome.command)
        val openC = BrowserReducer.reduce(
            goHome.state,
            BrowserIntent.SubmitAddress(UrlDecision.Allowed("https://c.test")),
        )
        assertEquals(EngineCommand.LoadUrl("https://c.test", newRoot = true), openC.command)
        assertFalse(openC.state.canGoBack)
    }

    @Test
    fun anAddressOpenedFromTheHudRetainsTheCurrentHistory() {
        val page = home.copy(screen = Screen.Page, canGoBack = true, pageUrl = "https://example.com/a")
        val result = BrowserReducer.reduce(page, BrowserIntent.SubmitAddress(UrlDecision.Allowed("https://c.test")))
        assertEquals(EngineCommand.LoadUrl("https://c.test", newRoot = false), result.command)
    }
}
