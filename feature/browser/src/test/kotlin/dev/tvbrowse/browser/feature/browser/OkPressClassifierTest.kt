package dev.tvbrowse.browser.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Test

/** The clock is supplied by the caller: no Android event loop or sleeps are needed. */
class OkPressClassifierTest {
    private val classifier = OkPressClassifier(timeoutMillis = 500)

    @Test
    fun shortPressReplaysOnePair() {
        assertEquals(OkPressResult.Consume, classifier.down(100))
        assertEquals(OkPressResult.Replay, classifier.up(599))
        assertEquals(OkPressResult.Ignore, classifier.up(600))
    }

    @Test
    fun longPressOpensOnceAndNeverReplays() {
        classifier.down(100)
        assertEquals(OkPressResult.Ignore, classifier.timeout(599))
        assertEquals(OkPressResult.OpenMenu, classifier.timeout(600))
        assertEquals(OkPressResult.Ignore, classifier.timeout(700))
        assertEquals(OkPressResult.Consume, classifier.up(800))
    }

    @Test
    fun keyUpExactlyAtDeadlineIsLong() {
        classifier.down(100)
        assertEquals(OkPressResult.OpenMenu, classifier.up(600))
        assertEquals(OkPressResult.Ignore, classifier.timeout(600))
    }

    @Test
    fun repeatsAreConsumedWithoutResettingTheDeadline() {
        classifier.down(100)
        assertEquals(OkPressResult.Consume, classifier.down(300))
        assertEquals(OkPressResult.OpenMenu, classifier.timeout(600))
        assertEquals(OkPressResult.Consume, classifier.up(700))
    }

    @Test
    fun lostKeyUpCanBeCancelledWithoutReplayingOrOpening() {
        classifier.down(100)
        classifier.cancel()
        assertEquals(OkPressResult.Ignore, classifier.timeout(600))
        assertEquals(OkPressResult.Ignore, classifier.up(700))
        assertEquals(OkPressResult.Consume, classifier.down(800))
        assertEquals(OkPressResult.Replay, classifier.up(900))
    }
}
