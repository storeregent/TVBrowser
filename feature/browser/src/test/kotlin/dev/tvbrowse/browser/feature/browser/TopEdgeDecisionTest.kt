package dev.tvbrowse.browser.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class TopEdgeDecisionTest {
    @Test
    fun pageResultAndRootScrollDetermineHudVisibility() {
        for (result in TopEdgePageResult.entries) {
            assertEquals("$result with root scroll", false, shouldRevealHud(result, rootCanScrollUp = true))
            assertEquals(
                "$result with root at top",
                result != TopEdgePageResult.CanScroll,
                shouldRevealHud(result, rootCanScrollUp = false),
            )
        }
    }
}
