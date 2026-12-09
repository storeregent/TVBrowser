package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.UrlDecision
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** All terminal events end loading for the active navigation, never for a stale one. */
class LoadingCompletionTest {
    private val initial = BrowserReducer.initialState(1).copy(screen = Screen.Page)

    private fun UiState.event(event: EngineEvent): UiState =
        BrowserReducer.reduce(this, BrowserIntent.Engine(event)).state

    @Test
    fun visualCommitUsesGenerationNotExactUrl() {
        val started = initial.event(EngineEvent.PageStarted("http://example.test/a", navigationId = 4))
        val redirected = started.event(EngineEvent.PageVisualCommit("https://example.test/a/", navigationId = 4))
        assertFalse(redirected.loading)
    }

    @Test
    fun oldNavigationCannotCompleteTheCurrentOneEvenWithSameUrl() {
        val current = initial.event(EngineEvent.PageStarted("https://example.test/", navigationId = 9))
        val stale = current.event(EngineEvent.PageVisualCommit("https://example.test/", navigationId = 8))
        assertTrue(stale.loading)
    }

    @Test
    fun finishedEndsLoadingWhenBackRestoreHasNoVisualCommit() {
        val current = initial.event(EngineEvent.PageStarted("https://example.test/", navigationId = 3))
        assertFalse(current.event(EngineEvent.PageFinished("https://example.test/", navigationId = 3)).loading)
    }

    @Test
    fun mainFrameErrorOrCancellationEndsLoading() {
        val current = initial.event(EngineEvent.PageStarted("https://example.test/", navigationId = 6))
        assertFalse(current.event(EngineEvent.NavigationError(6)).loading)
        assertFalse(current.event(EngineEvent.NavigationCancelled(6)).loading)
        assertTrue(current.event(EngineEvent.NavigationError(5)).loading)
        assertTrue(current.event(EngineEvent.NavigationCancelled(5)).loading)
    }

    @Test
    fun aFragmentOnlyAddressChangeKeepsTheCurrentPageVisible() {
        val page = initial.copy(pageUrl = "https://example.test/path#one")
        val fragment = BrowserReducer.reduce(
            page,
            BrowserIntent.SubmitAddress(UrlDecision.Allowed("https://example.test/path#two")),
        ).state
        assertFalse(fragment.loading)
        val query = BrowserReducer.reduce(
            page,
            BrowserIntent.SubmitAddress(UrlDecision.Allowed("https://example.test/path?q=other")),
        ).state
        assertTrue(query.loading)
    }

    @Test
    fun otherEngineCancellationPathsEndLoading() {
        val current = initial.event(EngineEvent.PageStarted("https://example.test/", navigationId = 7))
        assertFalse(current.event(EngineEvent.BackLandingReturnCancelled).loading)
        assertFalse(current.event(EngineEvent.NonWebSchemeBlocked).loading)
        assertFalse(current.event(EngineEvent.SslErrorCancelled).loading)
    }
}
