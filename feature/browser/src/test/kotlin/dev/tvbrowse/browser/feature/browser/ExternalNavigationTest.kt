package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExternalNavigationTest {
    private val page = UiState(screen = Screen.Page, openTabs = 1, pageUrl = "https://example.test/")
    private val target = "market://details?id=example"

    @Test
    fun requestAndCancelNeverLaunchAnApp() {
        val dialog = BrowserReducer.reduce(page, BrowserIntent.Engine(EngineEvent.ExternalNavigationRequested(target)))
        assertEquals(target, dialog.state.externalTarget)
        assertNull(dialog.command)
        val cancel = BrowserReducer.reduce(dialog.state, BrowserIntent.CancelExternal)
        assertNull(cancel.state.externalTarget)
        assertNull(cancel.command)
        assertEquals(page.pageUrl, cancel.state.pageUrl)
        assertNull(BrowserReducer.reduce(dialog.state, BrowserIntent.Back).state.externalTarget)
    }

    @Test
    fun onlyConfirmProducesAnExternalCommand() {
        val state = page.copy(externalTarget = target)
        val open = BrowserReducer.reduce(state, BrowserIntent.ConfirmExternal)
        assertEquals(EngineCommand.OpenExternal(target), open.command)
        assertNull(open.state.externalTarget)
        assertNull(BrowserReducer.reduce(page, BrowserIntent.ConfirmExternal).command)
        val failed = BrowserReducer.reduce(page, BrowserIntent.Engine(EngineEvent.NoExternalApp))
        assertEquals(UserMessage.NoExternalApp, failed.state.message)
    }
}
