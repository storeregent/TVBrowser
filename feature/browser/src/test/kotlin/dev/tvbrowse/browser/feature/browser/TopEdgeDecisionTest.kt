package dev.tvbrowse.browser.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class TopEdgeDecisionTest {
    @Test
    fun heldQueriesAreThrottledToTwoHundredMilliseconds() {
        assertEquals(true, topQueryDue(Long.MIN_VALUE, 0))
        assertEquals(false, topQueryDue(1_000, 1_199))
        assertEquals(true, topQueryDue(1_000, 1_200))
    }

    @Test
    fun pageResultAndRootScrollDetermineHudVisibility() {
        for (result in TopEdgeDecision.entries) {
            assertEquals(
                "$result with root scroll",
                false,
                shouldRevealHud(result, rootCanScrollUp = true, fresh = true),
            )
            assertEquals(false, shouldRevealHud(result, rootCanScrollUp = false, fresh = false))
            assertEquals(
                "$result with root at top",
                result != TopEdgeDecision.CanScroll,
                shouldRevealHud(result, rootCanScrollUp = false, fresh = true),
            )
        }
    }
}
