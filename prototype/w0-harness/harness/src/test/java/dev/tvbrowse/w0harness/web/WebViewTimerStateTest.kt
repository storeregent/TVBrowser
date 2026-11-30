package dev.tvbrowse.w0harness.web

import org.junit.Assert.*
import org.junit.Test
import dev.tvbrowse.w0harness.web.WebViewTimerState.Action.*

class WebViewTimerStateTest {
    @Test fun pauseLiveResumeLive() {
        val s = WebViewTimerState()
        assertEquals(PAUSE, s.pause(2)); s.applied(PAUSE)
        assertTrue(s.paused)
        assertEquals(RESUME, s.resume(1)); s.applied(RESUME)
        assertFalse(s.paused); assertNull(s.pending)
    }
    @Test fun pauseDestroyAllResumeEmptyThenFirstCreateResumesProcess() {
        val s = WebViewTimerState()
        s.pause(1); s.applied(PAUSE)
        // All handles/pool destroyed; process-owned state remains.
        assertNull(s.resume(0)); assertTrue(s.paused)
        assertEquals(RESUME, s.created()); s.applied(RESUME)
        assertFalse(s.paused); assertNull(s.created())
    }
    @Test fun pauseEmptyDefersUntilCreateWhileStopped() {
        val s = WebViewTimerState()
        assertNull(s.pause(0)); assertTrue(s.paused)
        assertEquals(PAUSE, s.created()); s.applied(PAUSE)
        assertNull(s.created())
    }
    @Test fun pendingPauseThenResumeEmptyMustNotPauseNewForegroundView() {
        val s = WebViewTimerState()
        s.pause(0); s.resume(0)
        assertEquals(RESUME, s.created()); s.applied(RESUME)
        assertFalse(s.paused)
    }
    @Test fun doubleResumeIsIdempotentAndTruthfullyApplied() {
        val s = WebViewTimerState()
        repeat(2) { assertEquals(RESUME, s.resume(1)); s.applied(RESUME); assertFalse(s.paused) }
        assertNull(s.created())
    }
    @Test fun resumeEmptyThenStopBeforeFirstCreateNeverResumesBackground() {
        val s = WebViewTimerState()
        s.resume(0); s.pause(0)
        assertFalse(s.resumed); assertEquals(PAUSE, s.created())
    }
    @Test fun nativeFailureRetainsIntentUntilSuccessfulCreate() {
        val s = WebViewTimerState()
        s.pause(1); s.applied(PAUSE)
        assertEquals(RESUME, s.resume(1)) // simulated failure: no applied ack
        assertTrue(s.paused); assertEquals(RESUME, s.created())
        s.applied(RESUME); assertFalse(s.paused)
    }
    @Test fun onPauseBeforeOnStopCannotApplyDeferredResume() {
        val s = WebViewTimerState()
        s.resume(0); s.notResumed()
        assertNull(s.created())
        assertEquals(RESUME, s.resume(1)); s.applied(RESUME)
        assertFalse(s.paused)
    }
    @Test fun initialResumeWithoutViewsAppliesOnceToFirstCreatedView() {
        val s = WebViewTimerState()
        assertNull(s.resume(0)); assertEquals(RESUME, s.created())
        s.applied(RESUME); assertNull(s.created())
    }
}
