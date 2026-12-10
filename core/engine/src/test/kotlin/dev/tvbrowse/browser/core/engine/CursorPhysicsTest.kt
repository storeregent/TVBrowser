package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorPhysicsTest {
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
    fun shortPressIsOneFixedStepAndStops() {
        val down = CursorPhysics.step(at(), right, 0L, bounds)
        val held = CursorPhysics.step(down, right, 80 * NANOS_PER_MS, bounds)
        val released = CursorPhysics.step(held, still, 100 * NANOS_PER_MS, bounds)
        assertEquals(CursorPhysics.SHORT_STEP_PX, released.x, EPSILON)
        assertFalse(released.needsFrame)
    }

    @Test
    fun precisionThenCubicAccelerationThenMaximumSpeed() {
        val first = CursorPhysics.step(at(), right, 0L, bounds)
        val precision = frames(first, right, 10, 150)
        assertEquals(CursorPhysics.PRECISION_SPEED_PX_PER_SECOND, precision.vx, EPSILON)
        val cubic = frames(precision, right, 160, 320)
        assertTrue(cubic.vx > precision.vx)
        assertTrue(cubic.vx < CursorPhysics.MAX_SPEED_PX_PER_SECOND)
        val maximum = frames(cubic, right, 330, 600)
        assertEquals(CursorPhysics.MAX_SPEED_PX_PER_SECOND, maximum.vx, EPSILON)
    }

    @Test
    fun frictionGlidesThenStopsWithoutIdleFrames() {
        val start = CursorPhysics.step(at(), right, 0L, bounds)
        val held = frames(start, right, 10, 600)
        val released = CursorPhysics.step(held, still, 610 * NANOS_PER_MS, bounds)
        assertTrue(released.needsFrame)
        val gliding = frames(released, still, 620, 630)
        assertTrue(gliding.x > released.x)
        assertTrue(gliding.vx < released.vx)
        val stopped = frames(gliding, still, 640, 670)
        assertEquals(0.0, stopped.vx, EPSILON)
        assertFalse(stopped.needsFrame)
    }

    @Test
    fun diagonalMovesBothAxesWithoutGoingFaster() {
        val first = CursorPhysics.step(at(), CursorDirection(1, 1), 0L, bounds)
        val moved = frames(first, CursorDirection(1, 1), 10, 600)
        assertTrue(moved.x > 0 && moved.y > 0)
        assertEquals(moved.x, moved.y, EPSILON)
        val speed = kotlin.math.sqrt(moved.vx * moved.vx + moved.vy * moved.vy)
        assertEquals(CursorPhysics.MAX_SPEED_PX_PER_SECOND, speed, EPSILON)
    }

    @Test
    fun clampsEdgesAndCanCrossAFullHdWidthWithinOneAndAHalfSeconds() {
        val first = CursorPhysics.step(at(), right, 0L, bounds)
        val crossed = frames(first, right, 10, 1500)
        assertEquals(1920.0, crossed.x, EPSILON)
        val released = CursorPhysics.step(crossed, still, 1510 * NANOS_PER_MS, bounds)
        assertEquals(1920.0, released.x, EPSILON)
        assertFalse(released.needsFrame)
    }

    @Test
    fun shortPressesCanReachA24DpTarget() {
        var state = at(x = 120.0, y = 120.0)
        for (index in 0 until 4) {
            val start = index * 200L * NANOS_PER_MS
            state = CursorPhysics.step(state, right, start, bounds)
            state = CursorPhysics.step(state, still, start + 80 * NANOS_PER_MS, bounds)
        }
        assertEquals(168.0, state.x, EPSILON)
        assertTrue(state.x >= 156.0 && state.x <= 180.0)
    }

    @Test
    fun timeBasedMotionDoesNotDependOnFrameFrequency() {
        fun sampled(interval: Int): CursorState {
            var state = CursorPhysics.step(at(), right, 0L, bounds)
            var ms = interval
            while (ms < 990) {
                state = CursorPhysics.step(state, right, ms * NANOS_PER_MS, bounds)
                ms += interval
            }
            return CursorPhysics.step(state, right, 990 * NANOS_PER_MS, bounds)
        }
        val frequent = sampled(16)
        val slower = sampled(33)
        assertEquals(frequent.x, slower.x, EPSILON)
        assertEquals(frequent.vx, slower.vx, EPSILON)
    }

    @Test
    fun acceptsDirectionChangesAndRejectsInvalidInput() {
        val first = CursorPhysics.step(at(x = 100.0, y = 100.0), right, 0L, bounds)
        val turn = CursorPhysics.step(first, CursorDirection(0, 1), 40 * NANOS_PER_MS, bounds)
        val moved = CursorPhysics.step(turn, CursorDirection(0, 1), 80 * NANOS_PER_MS, bounds)
        assertTrue(moved.x > 100.0 && moved.y > 100.0)
        assertTrue(runCatching { CursorDirection(2, 0) }.isFailure)
        assertTrue(runCatching { CursorBounds(1.0, 0.0, 0.0, 1.0) }.isFailure)
        assertTrue(runCatching { CursorPhysics.step(moved, still, 0L, bounds) }.isFailure)
    }

    @Test
    fun restingAndClampingDoNotScheduleFrames() {
        val outside = CursorPhysics.step(at(x = -20.0, y = 1200.0), still, 0L, bounds)
        assertEquals(0.0, outside.x, EPSILON)
        assertEquals(1080.0, outside.y, EPSILON)
        val resting = CursorPhysics.step(outside, still, 20 * NANOS_PER_MS, bounds)
        assertFalse(resting.needsFrame)
        val start = CursorPhysics.step(at(), CursorDirection(-1, 0), 0L, bounds)
        val held = frames(start, CursorDirection(-1, 0), 10, 600)
        assertEquals(0.0, held.x, EPSILON)
        val end = CursorPhysics.step(held, still, 610 * NANOS_PER_MS, bounds)
        assertFalse(end.needsFrame)
    }

    private companion object {
        const val NANOS_PER_MS = 1_000_000L
        const val EPSILON = 0.001
    }
}
