package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.CursorBounds
import dev.tvbrowse.browser.core.engine.CursorDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorEdgeScrollTest {
    private val bounds = CursorBounds(100.0, 100.0, 900.0, 900.0)

    @Test
    fun scrollsOnlyWhenHeldOutwardAgainstAnEdge() {
        assertTrue(CursorEdgeScroll(0, -1) == edgeScroll(500.0, 900.0, bounds, CursorDirection(0, 1), 1))
        assertTrue(CursorEdgeScroll(0, 1) == edgeScroll(500.0, 100.0, bounds, CursorDirection(0, -1), 1))
        assertTrue(CursorEdgeScroll(1, 0) == edgeScroll(900.0, 500.0, bounds, CursorDirection(1, 0), 1))
        assertTrue(CursorEdgeScroll(-1, 0) == edgeScroll(100.0, 500.0, bounds, CursorDirection(-1, 0), 1))
        assertTrue(CursorEdgeScroll(0, 0) == edgeScroll(500.0, 500.0, bounds, CursorDirection(0, 1), 1))
        assertTrue(CursorEdgeScroll(0, 0) == edgeScroll(500.0, 900.0, bounds, CursorDirection(0, -1), 1))
    }

    @Test
    fun preAndPostChangeUseOppositeHorizontalWheelAndSameVertical() {
        assertEquals(CursorEdgeScroll(-1, -1), edgeScroll(900.0, 900.0, bounds, CursorDirection(1, 1), -1))
        assertEquals(CursorEdgeScroll(1, -1), edgeScroll(900.0, 900.0, bounds, CursorDirection(1, 1), 1))
        assertEquals(CursorEdgeScroll(1, 0), edgeScroll(100.0, 500.0, bounds, CursorDirection(-1, 0), -1))
        assertEquals(1, horizontalCanScrollDirection(-1, -1))
        assertEquals(1, horizontalCanScrollDirection(1, 1))
        assertEquals(-1, horizontalCanScrollDirection(1, -1))
        assertEquals(-1, horizontalCanScrollDirection(-1, 1))
    }

    @Test
    fun rightWallDispatchesEitherWheelSignRegardlessOfRootScrollability() {
        listOf(false, true).forEach { rootCanScroll ->
            listOf(-1, 1).forEach { sign ->
                val edge = edgeScroll(900.0, 500.0, bounds, CursorDirection(1, 0), sign)
                val dispatch = horizontalWheelDispatch(edge, rootCanScroll)
                assertEquals(sign, dispatch.wheel)
                assertEquals(rootCanScroll, dispatch.rootCanScroll)
            }
        }
    }
}
