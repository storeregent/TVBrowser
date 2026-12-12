package dev.tvbrowse.browser.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorMotionSessionTest {
    private val geometry = CursorPageGeometry(
        CursorScreenRect(100.0, 50.0, 2020.0, 1130.0),
        0.05,
        96.0,
        CursorPoint(30.0, 20.0),
    )

    @Test
    fun firstPageStartsCenteredAndShortPressMovesOnceDespiteRepeats() {
        var clock = 0L
        val scheduler = SessionScheduler()
        val cursor = CursorMotionSession(scheduler) { clock }
        cursor.layout(geometry)
        cursor.setActive(true)
        assertTrue(cursor.visible)
        assertEquals(1060.0, cursor.position.x, EPSILON)
        assertTrue(cursor.key(CursorKey.Right, down = true, repeat = false, allowed = true))
        assertTrue(cursor.key(CursorKey.Right, down = true, repeat = true, allowed = true))
        clock = 80_000_000L
        assertTrue(cursor.key(CursorKey.Right, down = false, repeat = false, allowed = true))
        assertEquals(1072.0, cursor.position.x, EPSILON)
        assertFalse(cursor.position.needsFrame)
        assertTrue(scheduler.pending == null)
    }

    @Test
    fun hoverAndTapUseWebViewLocalCoordinatesNotOverlayCoordinates() {
        var clock = 0L
        val moves = mutableListOf<Pair<Float, Float>>()
        val cursor = CursorMotionSession(SessionScheduler(), onMove = { x, y -> moves.add(x to y) }) { clock }
        cursor.layout(geometry)
        cursor.setActive(true)
        assertTrue(moves == listOf(960f to 540f))
        assertTrue(cursor.localPosition() == 960f to 540f)
        cursor.key(CursorKey.Right, down = true, repeat = false, allowed = true)
        clock = 80_000_000L
        cursor.key(CursorKey.Right, down = false, repeat = false, allowed = true)
        assertTrue(moves.last() == 972f to 540f)
        assertEquals(1042.0, cursor.overlayPosition().x, EPSILON)
        cursor.setActive(false)
        assertTrue(cursor.localPosition() == null)
    }

    @Test
    fun losingPageFocusStopsMotionButConsumesTheCapturedRelease() {
        val scheduler = SessionScheduler()
        val cursor = CursorMotionSession(scheduler) { 0L }
        cursor.layout(geometry)
        cursor.setActive(true)
        assertTrue(cursor.key(CursorKey.Right, down = true, repeat = false, allowed = true))
        cursor.setActive(false)
        assertFalse(cursor.visible)
        assertTrue(scheduler.pending == null)
        assertTrue(cursor.key(CursorKey.Right, down = false, repeat = false, allowed = false))
        assertFalse(cursor.key(CursorKey.Left, down = true, repeat = false, allowed = false))
        cursor.setActive(true)
        assertTrue(cursor.visible)
        assertEquals(1060.0, cursor.position.x, EPSILON)
    }

    @Test
    fun idleHidePreservesPositionAndWakeDoesNotMove() {
        val cursor = CursorMotionSession(SessionScheduler()) { 0L }
        cursor.layout(geometry)
        cursor.setActive(true)
        val original = cursor.position
        cursor.hideForIdle()
        assertFalse(cursor.visible)
        assertTrue(cursor.wake())
        assertTrue(cursor.visible)
        assertEquals(original.x, cursor.position.x, EPSILON)
        assertEquals(original.y, cursor.position.y, EPSILON)
        assertFalse(cursor.wake())
    }

    @Test
    fun heldEdgeEmitsLocalWheelTicksOnlyWhileMoving() {
        var clock = 0L
        val scheduler = SessionScheduler()
        val edges = mutableListOf<Triple<Float, Float, CursorEdgeScroll>>()
        val cursor = CursorMotionSession(scheduler, onEdge = { x, y, edge -> edges.add(Triple(x, y, edge)) }) { clock }
        cursor.layout(CursorPageGeometry(CursorScreenRect(50.0, 60.0, 250.0, 260.0), 0.05, 48.0, CursorPoint(0.0, 0.0)))
        cursor.setActive(true)
        cursor.key(CursorKey.Down, down = true, repeat = false, allowed = true)
        repeat(30) {
            clock += 50_000_000L
            scheduler.frame(clock)
        }
        assertTrue(edges.isNotEmpty())
        assertTrue(edges.all { it.second == 152f && it.third == CursorEdgeScroll(0, -1) })
        val before = edges.size
        cursor.key(CursorKey.Down, down = false, repeat = false, allowed = true)
        scheduler.pending?.let {
            clock += 50_000_000L
            scheduler.frame(clock)
        }
        assertTrue(edges.size == before)
    }

    @Test
    fun freshTopPushIsDistinctFromTheHeldMovementThatReachedTheWall() {
        var clock = 0L
        var fresh = 0
        val scheduler = SessionScheduler()
        val cursor = CursorMotionSession(scheduler, onFreshTop = { _, _ -> fresh += 1 }) { clock }
        cursor.layout(CursorPageGeometry(CursorScreenRect(0.0, 0.0, 200.0, 200.0), 0.0, 16.0, CursorPoint(0.0, 0.0)))
        cursor.setActive(true)
        cursor.key(CursorKey.Up, down = true, repeat = false, allowed = true)
        repeat(30) {
            clock += 50_000_000L
            scheduler.frame(clock)
        }
        assertTrue(cursor.atTopWall())
        assertEquals(0, fresh)
        cursor.key(CursorKey.Up, down = false, repeat = false, allowed = true)
        cursor.key(CursorKey.Up, down = true, repeat = false, allowed = true)
        assertEquals(1, fresh)
        cursor.key(CursorKey.Up, down = true, repeat = true, allowed = true)
        assertEquals(1, fresh)
    }

    @Test
    fun releaseStopsAtWallAndGlideEndsWithoutAnyPendingFrames() {
        for (wall in listOf(false, true)) {
            var clock = 0L
            val scheduler = SessionScheduler()
            val cursor = CursorMotionSession(scheduler) { clock }
            val extent = if (wall) 200.0 else 20_000.0
            cursor.layout(
                CursorPageGeometry(CursorScreenRect(0.0, 0.0, extent, extent), 0.0, 16.0, CursorPoint(0.0, 0.0)),
            )
            cursor.setActive(true)
            cursor.key(CursorKey.Right, down = true, repeat = false, allowed = true)
            repeat(20) {
                clock += 50_000_000L
                scheduler.frame(clock)
            }
            cursor.key(CursorKey.Right, down = false, repeat = false, allowed = true)
            repeat(4) {
                if (scheduler.pending != null) {
                    clock += 50_000_000L
                    scheduler.frame(clock)
                }
            }
            assertFalse("release must end held motion", cursor.position.needsFrame)
            assertTrue("release and glide must leave no scheduled frame", scheduler.pending == null)
        }
    }

    @Test
    fun targetBoundsChangesClampWithoutRecentering() {
        val cursor = CursorMotionSession(SessionScheduler()) { 0L }
        cursor.layout(geometry)
        cursor.setActive(true)
        val narrower = CursorPageGeometry(
            CursorScreenRect(0.0, 0.0, 800.0, 600.0),
            0.0,
            16.0,
            CursorPoint(0.0, 0.0),
        )
        cursor.layout(narrower)
        assertEquals(784.0, cursor.position.x, EPSILON)
        assertEquals(584.0, cursor.position.y, EPSILON)
        cursor.layout(geometry)
        assertEquals(784.0, cursor.position.x, EPSILON)
        assertEquals(584.0, cursor.position.y, EPSILON)
    }

    @Test
    fun pageCloseAndReopenResetsToTheNewCenter() {
        val cursor = CursorMotionSession(SessionScheduler()) { 0L }
        cursor.layout(geometry)
        cursor.setActive(true)
        cursor.endPage()
        assertFalse(cursor.visible)
        cursor.layout(CursorPageGeometry(CursorScreenRect(0.0, 0.0, 800.0, 600.0), 0.05, 48.0, CursorPoint(0.0, 0.0)))
        cursor.setActive(true)
        assertEquals(400.0, cursor.position.x, EPSILON)
        assertEquals(300.0, cursor.position.y, EPSILON)
    }

    private companion object {
        const val EPSILON = 0.001
    }
}

private class SessionScheduler : CursorFrameScheduler {
    var pending: ((Long) -> Unit)? = null
    fun frame(nanos: Long) {
        val callback = checkNotNull(pending)
        pending = null
        callback(nanos)
    }
    override fun post(callback: (Long) -> Unit) {
        check(pending == null)
        pending = callback
    }
    override fun remove(callback: (Long) -> Unit) {
        if (pending === callback) pending = null
    }
}
