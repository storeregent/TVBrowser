package dev.tvbrowse.w0harness.web

import org.junit.Assert.*
import org.junit.Test

class PageErrorReducerTest {
    private val a = "https://example.com/"
    private val b = "https://other.example/page"
    private fun failed(code: String) = PageErrorReducer.Event.Failed(PageLoadRules.PageError(a, code, true))
    private fun sequence(vararg events: PageErrorReducer.Event): PageErrorReducer.State =
        events.fold(PageErrorReducer.State(), PageErrorReducer::reduce)
    private fun assertLatched(state: PageErrorReducer.State, code: String) {
        assertEquals(a, state.failedUrl)
        assertEquals(PageLoadRules.PageError(a, code, true), state.error)
    }
    @Test fun httpErrorBeforeStartCommitAndFinishStaysLatched() {
        assertLatched(sequence(failed("HTTP_404"), PageErrorReducer.Event.Started(a),
            PageErrorReducer.Event.Committed(a), PageErrorReducer.Event.Finished(a)), "HTTP_404")
    }
    @Test fun httpErrorAfterStartStaysThroughCommit() {
        assertLatched(sequence(PageErrorReducer.Event.Started(a), failed("HTTP_403"),
            PageErrorReducer.Event.Committed(a)), "HTTP_403")
    }
    @Test fun networkErrorBeforeSameUrlStartStaysThroughCommit() {
        assertLatched(sequence(failed("NET_-2"), PageErrorReducer.Event.Started(a),
            PageErrorReducer.Event.Committed(a)), "NET_-2")
    }
    @Test fun differentUrlStartClearsErrorAndFailedUrl() {
        val state = sequence(failed("HTTP_404"), PageErrorReducer.Event.Started(b))
        assertNull(state.error)
        assertNull(state.failedUrl)
    }
    @Test fun normalLoadHasNoPanel() {
        assertEquals(PageErrorReducer.State(), sequence(PageErrorReducer.Event.Started(a),
            PageErrorReducer.Event.Committed(a), PageErrorReducer.Event.Finished(a)))
    }
    @Test fun timeoutCreatesPanelOnlyAtTwentySecondsAndSurvivesLateCallbacks() {
        val overlay = PageLoadRules.Overlay(a, 100, 1)
        assertNull(sequence(PageErrorReducer.Event.Timeout(overlay, 20_099)).error)
        assertLatched(sequence(PageErrorReducer.Event.Timeout(overlay, 20_100),
            PageErrorReducer.Event.Started(a), PageErrorReducer.Event.Committed(a)), "TIMEOUT_20000")
    }
    @Test fun canonicalSameUrlStartDoesNotClearPanel() {
        assertLatched(sequence(failed("HTTP_404"), PageErrorReducer.Event.Started("https://EXAMPLE.com")), "HTTP_404")
    }
    @Test fun explicitUserClearResetsLatchForRetryAndShowPage() {
        assertEquals(PageErrorReducer.State(), sequence(failed("HTTP_404"), PageErrorReducer.Event.Clear,
            PageErrorReducer.Event.Started(a), PageErrorReducer.Event.Committed(a)))
    }
    @Test fun laterCommitForDifferentUrlAloneCannotEraseError() {
        assertLatched(sequence(failed("HTTP_404"), PageErrorReducer.Event.Committed(b),
            PageErrorReducer.Event.Finished(b)), "HTTP_404")
    }
}
