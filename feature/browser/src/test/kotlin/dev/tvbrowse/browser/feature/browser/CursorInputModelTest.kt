package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.CursorDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorInputModelTest {
    @Test
    fun usesWebViewScreenBoundsAndBothSafeAreaMinimums() {
        val geometry = CursorPageGeometry(
            CursorScreenRect(100.0, 50.0, 2020.0, 1130.0),
            0.05,
            96.0,
            CursorPoint(30.0, 20.0),
        )
        val safe = geometry.safeBounds()
        assertEquals(196.0, safe.left, 0.001)
        assertEquals(1924.0, safe.right, 0.001)
        assertEquals(146.0, safe.top, 0.001)
        assertEquals(1034.0, safe.bottom, 0.001)
        val center = geometry.center()
        assertEquals(1060.0, center.x, 0.001)
        assertEquals(590.0, center.y, 0.001)
        assertEquals(960.0, geometry.localX(center.x), 0.001)
        assertEquals(540.0, geometry.localY(center.y), 0.001)
        assertEquals(1030.0, geometry.overlayX(center.x), 0.001)
        assertEquals(570.0, geometry.overlayY(center.y), 0.001)
    }

    @Test
    fun safeInsetsRemainValidOnTinySurfaces() {
        val geometry = CursorPageGeometry(CursorScreenRect(10.0, 20.0, 110.0, 100.0), 0.05, 96.0, CursorPoint(0.0, 0.0))
        val bounds = geometry.safeBounds()
        assertEquals(60.0, bounds.left, 0.001)
        assertEquals(60.0, bounds.right, 0.001)
        assertEquals(60.0, bounds.top, 0.001)
        assertEquals(60.0, bounds.bottom, 0.001)
    }

    @Test
    fun heldDirectionsIgnoreRepeatAndCancelOppositeKeys() {
        val keys = CursorHeldKeys()
        assertTrue(keys.down(CursorKey.Right, repeat = false))
        assertFalse(keys.down(CursorKey.Right, repeat = true))
        assertTrue(keys.down(CursorKey.Down, repeat = false))
        assertTrue(keys.direction == CursorDirection(1, 1))
        assertTrue(keys.down(CursorKey.Left, repeat = false))
        assertTrue(keys.direction == CursorDirection(0, 1))
        assertTrue(keys.up(CursorKey.Left))
        assertTrue(keys.direction == CursorDirection(1, 1))
        keys.clear()
        assertTrue(keys.direction.isStill)
        assertFalse(keys.down(CursorKey.Up, repeat = true))
        assertTrue(keys.direction.isStill)
    }
}
