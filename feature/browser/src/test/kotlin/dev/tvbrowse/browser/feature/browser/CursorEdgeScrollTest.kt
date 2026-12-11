package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.CursorBounds
import dev.tvbrowse.browser.core.engine.CursorDirection
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorEdgeScrollTest {
    private val bounds = CursorBounds(100.0, 100.0, 900.0, 900.0)

    @Test
    fun scrollsOnlyWhenHeldOutwardAgainstAnEdge() {
        assertTrue(EdgeScroll(0, -1) == edgeScroll(500.0, 900.0, bounds, CursorDirection(0, 1)))
        assertTrue(EdgeScroll(0, 1) == edgeScroll(500.0, 100.0, bounds, CursorDirection(0, -1)))
        assertTrue(EdgeScroll(-1, 0) == edgeScroll(900.0, 500.0, bounds, CursorDirection(1, 0)))
        assertTrue(EdgeScroll(1, 0) == edgeScroll(100.0, 500.0, bounds, CursorDirection(-1, 0)))
        assertTrue(EdgeScroll(0, 0) == edgeScroll(500.0, 500.0, bounds, CursorDirection(0, 1)))
        assertTrue(EdgeScroll(0, 0) == edgeScroll(500.0, 900.0, bounds, CursorDirection(0, -1)))
    }
}
