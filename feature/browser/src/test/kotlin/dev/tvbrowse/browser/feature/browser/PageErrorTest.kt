package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.NetworkFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

/** Browser panels are only for terminal network and SSL errors; stale callbacks cannot replace the current page. */
class PageErrorTest {
    private val url = "https://example.test/"
    private val loading = UiState(screen = Screen.Page, openTabs = 1, pageUrl = url, navigationId = 7, loading = true)

    @Test
    fun networkFailureShowsPanelAndRetryLoadsTheSameAddress() {
        val error = BrowserIntent.Engine(EngineEvent.NavigationError(7, NetworkFailure.Dns))
        val result = BrowserReducer.reduce(loading, error)
        assertEquals(PageError.Network(NetworkFailure.Dns, url), result.state.pageError)
        assertFalse(result.state.loading)
        val retry = BrowserReducer.reduce(result.state, BrowserIntent.RetryError)
        assertNull(retry.state.pageError)
        assertEquals(EngineCommand.LoadUrl(url), retry.command)
    }

    @Test
    fun staleErrorsCannotReplaceCurrentPage() {
        val error = BrowserIntent.Engine(EngineEvent.NavigationError(6, NetworkFailure.Dns))
        val result = BrowserReducer.reduce(loading, error)
        assertEquals(loading, result.state)
    }

    @Test
    fun sslErrorShowsDetailsButCannotProceed() {
        val failure = BrowserIntent.Engine(EngineEvent.SslFailure(7, "example.test", "expired"))
        val result = BrowserReducer.reduce(loading, failure)
        assertEquals(PageError.Ssl("example.test", "expired"), result.state.pageError)
        val details = BrowserReducer.reduce(result.state, BrowserIntent.ShowErrorDetails)
        assertEquals(PageError.Ssl("example.test", "expired", detailsVisible = true), details.state.pageError)
        assertNull(details.command)
        assertNull(BrowserReducer.reduce(result.state, BrowserIntent.RetryError).command)
    }
}
