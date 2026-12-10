package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression tests for the Lead review of the initial physics implementation. */
class CursorPhysicsReviewTest {
    private val bounds = CursorBounds(0.0, 0.0, 1920.0, 1080.0)
    private val right = CursorDirection(1, 0)
    private val still = CursorDirection(0, 0)

    private fun at(x: Double = 0.0, y: Double = 0.0) = CursorState(x = x, y = y)

    private fun frames(start: CursorState, direction: CursorDirection, fromMs: Int, toMs: Int): CursorState {
        var state = start
        for (ms in fromMs..toMs step 10) {
            state = CursorPhysics.step(state, direction, ms * NANOS_PER_MS, bounds)
        }
        return state
    }

    @Test
    fun maximumSpeedReleaseStopsWithin48PixelsAnd60Milliseconds() {
        val start = CursorPhysics.step(at(), right, 0L, bounds)
        val held = frames(start, right, 10, 600)
        assertEquals(CursorPhysics.MAX_SPEED_PX_PER_SECOND, held.vx, EPSILON)
        val released = CursorPhysics.step(held, still, 600 * NANOS_PER_MS, bounds)
        val stopped = frames(released, still, 610, 660)
        assertTrue(stopped.x - released.x <= 48.0)
        assertFalse(stopped.needsFrame)
    }

    @Test
    fun reversalRestartsPrecisionButPerpendicularAdditionKeepsRamp() {
        val start = CursorPhysics.step(at(x = 500.0, y = 500.0), right, 0L, bounds)
        val held = frames(start, right, 10, 600)
        val added = CursorPhysics.step(held, CursorDirection(1, 1), 610 * NANOS_PER_MS, bounds)
        val diagonal = CursorPhysics.step(added, CursorDirection(1, 1), 620 * NANOS_PER_MS, bounds)
        assertEquals(CursorPhysics.MAX_SPEED_PX_PER_SECOND, kotlin.math.hypot(diagonal.vx, diagonal.vy), EPSILON)
        val reversed = CursorPhysics.step(held, CursorDirection(-1, 0), 610 * NANOS_PER_MS, bounds)
        val next = CursorPhysics.step(reversed, CursorDirection(-1, 0), 650 * NANOS_PER_MS, bounds)
        assertEquals(-CursorPhysics.PRECISION_SPEED_PX_PER_SECOND, next.vx, EPSILON)
        assertTrue(next.x < reversed.x)
    }

    @Test
    fun longFrameGapsAreCappedForBothMotionAndAcceleration() {
        val start = CursorPhysics.step(at(), right, 0L, bounds)
        val held = frames(start, right, 10, 600)
        val stalled = CursorPhysics.step(held, right, 900 * NANOS_PER_MS, bounds)
        assertTrue(stalled.x - held.x <= CursorPhysics.MAX_SPEED_PX_PER_SECOND * 0.05 + EPSILON)
        val firstStall = CursorPhysics.step(start, right, 300 * NANOS_PER_MS, bounds)
        assertEquals(CursorPhysics.PRECISION_SPEED_PX_PER_SECOND, firstStall.vx, EPSILON)
        assertTrue(firstStall.x <= CursorPhysics.PRECISION_SPEED_PX_PER_SECOND * 0.05 + EPSILON)
    }

    @Test
    fun reversingEitherAxisOfADiagonalStartsANewPress() {
        val diagonal = CursorDirection(1, 1)
        val first = CursorPhysics.step(at(x = 500.0, y = 500.0), diagonal, 0L, bounds)
        val held = frames(first, diagonal, 10, 600)
        for (direction in listOf(CursorDirection(-1, 1), CursorDirection(1, -1))) {
            val reversed = CursorPhysics.step(held, direction, 610 * NANOS_PER_MS, bounds)
            val next = CursorPhysics.step(reversed, direction, 650 * NANOS_PER_MS, bounds)
            assertEquals(CursorPhysics.PRECISION_SPEED_PX_PER_SECOND, kotlin.math.hypot(next.vx, next.vy), EPSILON)
        }
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000L
        const val EPSILON = 0.001
    }
}
