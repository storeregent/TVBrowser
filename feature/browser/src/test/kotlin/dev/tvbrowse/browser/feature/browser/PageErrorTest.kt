package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.CertificateFailure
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
        val lateFinish = BrowserIntent.Engine(EngineEvent.PageFinished(url, 7))
        assertEquals(result.state, BrowserReducer.reduce(result.state, lateFinish).state)
        val retry = BrowserReducer.reduce(result.state, BrowserIntent.RetryError)
        assertNull(retry.state.pageError)
        assertEquals(EngineCommand.LoadUrl(url), retry.command)
    }

    @Test
    fun unknownNetworkErrorUsesGenericPanelAndRetry() {
        val failure = BrowserReducer.reduce(loading, BrowserIntent.Engine(EngineEvent.NavigationError(7, null, url)))
        assertEquals(PageError.Network(NetworkFailure.Connection, url), failure.state.pageError)
        assertEquals(EngineCommand.LoadUrl(url), BrowserReducer.reduce(failure.state, BrowserIntent.RetryError).command)
    }

    @Test
    fun staleErrorsCannotReplaceCurrentPage() {
        val error = BrowserIntent.Engine(EngineEvent.NavigationError(6, NetworkFailure.Dns))
        val result = BrowserReducer.reduce(loading, error)
        assertEquals(loading, result.state)
    }

    @Test
    fun sslErrorShowsDetailsButCannotProceed() {
        val failure = BrowserIntent.Engine(EngineEvent.SslFailure(7, "example.test", CertificateFailure.Expired))
        val result = BrowserReducer.reduce(loading, failure)
        assertEquals(PageError.Ssl("example.test", CertificateFailure.Expired), result.state.pageError)
        val details = BrowserReducer.reduce(result.state, BrowserIntent.ShowErrorDetails)
        val expected = PageError.Ssl("example.test", CertificateFailure.Expired, detailsVisible = true)
        assertEquals(expected, details.state.pageError)
        assertNull(details.command)
        assertNull(BrowserReducer.reduce(result.state, BrowserIntent.RetryError).command)
        val afterNetworkError = BrowserIntent.Engine(EngineEvent.NavigationError(7, NetworkFailure.Connection))
        assertEquals(result.state, BrowserReducer.reduce(result.state, afterNetworkError).state)
    }

    @Test
    fun sslErrorAlsoSurvivesItsErrorDocumentCallbacks() {
        val state = BrowserReducer.reduce(
            loading,
            BrowserIntent.Engine(EngineEvent.SslFailure(7, "example.test", CertificateFailure.Expired)),
        ).state
        val events = listOf(
            EngineEvent.PageStarted(url, 7),
            EngineEvent.PageVisualCommit(url, 7),
            EngineEvent.PageFinished(url, 7),
        )
        val after = events.fold(state) { current, event ->
            BrowserReducer.reduce(current, BrowserIntent.Engine(event)).state
        }
        assertEquals(state, after)
    }

    @Test
    fun sameFailedUrlStartCommitAndFinishCannotDismissThePanel() {
        val initialError = BrowserReducer.reduce(
            loading,
            BrowserIntent.Engine(EngineEvent.NavigationError(7, NetworkFailure.Connection, url)),
        ).state
        val callbacks = listOf(
            EngineEvent.PageStarted(url, 7),
            EngineEvent.PageVisualCommit(url, 7),
            EngineEvent.PageFinished(url, 7),
            EngineEvent.PageStarted(url, 8),
        )
        val after = callbacks.fold(initialError) { state, event ->
            BrowserReducer.reduce(state, BrowserIntent.Engine(event)).state
        }
        assertEquals(initialError, after)
        val different = BrowserReducer.reduce(
            after,
            BrowserIntent.Engine(EngineEvent.PageStarted("https://other.test/", 9)),
        ).state
        assertNull(different.pageError)
        assertEquals(9L, different.navigationId)
        val retry = BrowserReducer.reduce(after, BrowserIntent.RetryError)
        assertNull(retry.state.pageError)
        val retryStarted = BrowserReducer.reduce(retry.state, BrowserIntent.Engine(EngineEvent.PageStarted(url, 10)))
        assertEquals(10L, retryStarted.state.navigationId)
        assertNull(retryStarted.state.pageError)
    }
}
