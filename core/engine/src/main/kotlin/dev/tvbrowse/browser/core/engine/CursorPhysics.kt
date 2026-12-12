package dev.tvbrowse.browser.core.engine

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Cursor coordinates and speeds are in physical pixels; timestamps use monotonic frame nanoseconds. */
data class CursorBounds(val left: Double, val top: Double, val right: Double, val bottom: Double) {
    init {
        require(left <= right && top <= bottom)
    }
}

/** Combined held directions, with opposite keys cancelling and diagonal speed normalised. */
data class CursorDirection(val x: Int, val y: Int) {
    init {
        require(x in -1..1 && y in -1..1)
    }

    val isStill: Boolean get() = x == 0 && y == 0
}

/** Immutable state: the caller retains it and drives [CursorPhysics.step] only while [needsFrame]. */
data class CursorState(
    val x: Double,
    val y: Double,
    val vx: Double = 0.0,
    val vy: Double = 0.0,
    val held: CursorDirection = CursorDirection(0, 0),
    val lastFrameNanos: Long? = null,
    val heldNanos: Long = 0L,
    val pressX: Double = x,
    val pressY: Double = y,
) {
    val needsFrame: Boolean get() = !held.isStill || vx != 0.0 || vy != 0.0
}

/** A deterministic timestamp-driven model. This type has no Android or scheduler dependency. */
object CursorPhysics {
    const val SHORT_STEP_PX = 12.0
    const val PRECISION_SPEED_PX_PER_SECOND = 80.0
    const val MAX_SPEED_PX_PER_SECOND = 2600.0
    const val PRECISION_SECONDS = 0.15
    const val ACCELERATION_SECONDS = 0.35
    const val FRICTION_PX_PER_SECOND_SQUARED = 75_000.0
    const val MAX_FRAME_NANOS = 50_000_000L
    private const val NANOS_PER_SECOND = 1_000_000_000.0
    private const val CUBIC_INTEGRAL_DIVISOR = 4.0

    fun step(state: CursorState, held: CursorDirection, frameNanos: Long, bounds: CursorBounds): CursorState {
        val previous = state.lastFrameNanos
        require(previous == null || frameNanos >= previous) { "Frame timestamps must be monotonic" }
        val base = clamp(state, bounds)
        if (previous == null || base.held.isStill && !held.isStill) {
            return base.copy(
                held = held,
                lastFrameNanos = frameNanos,
                heldNanos = 0L,
                pressX = base.x,
                pressY = base.y,
                vx = 0.0,
                vy = 0.0,
            )
        }
        val elapsedNanos = (frameNanos - previous).coerceAtMost(MAX_FRAME_NANOS)
        val elapsed = elapsedNanos / NANOS_PER_SECOND
        val next = if (base.held.isStill) glide(base, elapsed) else moveHeld(base, held, elapsedNanos)
        val bounded = clamp(next.copy(held = held, lastFrameNanos = frameNanos), bounds)
        return if (reversed(base.held, held)) {
            bounded.copy(vx = 0.0, vy = 0.0, heldNanos = 0L, pressX = bounded.x, pressY = bounded.y)
        } else {
            bounded
        }
    }

    private fun reversed(previous: CursorDirection, current: CursorDirection): Boolean =
        previous.x * current.x < 0 || previous.y * current.y < 0

    private fun moveHeld(state: CursorState, held: CursorDirection, elapsedNanos: Long): CursorState {
        val before = state.heldNanos / NANOS_PER_SECOND
        val duration = state.heldNanos + elapsedNanos
        val after = duration / NANOS_PER_SECOND
        val length = hypot(state.held.x.toDouble(), state.held.y.toDouble())
        val dx = state.held.x / length
        val dy = state.held.y / length
        if (held.isStill && after < PRECISION_SECONDS) {
            return state.copy(
                x = state.pressX + SHORT_STEP_PX * dx,
                y = state.pressY + SHORT_STEP_PX * dy,
                vx = 0.0,
                vy = 0.0,
                heldNanos = 0L,
            )
        }
        val distance = positionAt(after) - positionAt(before)
        val speed = speedAt(after)
        return state.copy(
            x = state.x + distance * dx,
            y = state.y + distance * dy,
            vx = speed * dx,
            vy = speed * dy,
            heldNanos = if (held.isStill) 0L else duration,
        )
    }

    private fun speedAt(time: Double): Double {
        val ramp = ((time - PRECISION_SECONDS) / ACCELERATION_SECONDS).coerceIn(0.0, 1.0)
        return PRECISION_SPEED_PX_PER_SECOND + (MAX_SPEED_PX_PER_SECOND - PRECISION_SPEED_PX_PER_SECOND) *
            ramp * ramp * ramp
    }

    private fun positionAt(time: Double): Double {
        val rampTime = (time - PRECISION_SECONDS).coerceIn(0.0, ACCELERATION_SECONDS)
        val cubeIntegral = rampTime * rampTime * rampTime * rampTime /
            (CUBIC_INTEGRAL_DIVISOR * ACCELERATION_SECONDS * ACCELERATION_SECONDS * ACCELERATION_SECONDS)
        val beyond = max(0.0, time - PRECISION_SECONDS - ACCELERATION_SECONDS)
        return PRECISION_SPEED_PX_PER_SECOND * time +
            (MAX_SPEED_PX_PER_SECOND - PRECISION_SPEED_PX_PER_SECOND) * (cubeIntegral + beyond)
    }

    private fun glide(state: CursorState, elapsed: Double): CursorState {
        val speed = hypot(state.vx, state.vy)
        if (speed == 0.0) return state
        val stopTime = speed / FRICTION_PX_PER_SECOND_SQUARED
        val active = min(elapsed, stopTime)
        val nextSpeed = max(0.0, speed - FRICTION_PX_PER_SECOND_SQUARED * active)
        val distance = (speed + nextSpeed) * active / 2
        return state.copy(
            x = state.x + distance * state.vx / speed,
            y = state.y + distance * state.vy / speed,
            vx = nextSpeed * state.vx / speed,
            vy = nextSpeed * state.vy / speed,
        )
    }

    private fun clamp(state: CursorState, bounds: CursorBounds): CursorState {
        val x = state.x.coerceIn(bounds.left, bounds.right)
        val y = state.y.coerceIn(bounds.top, bounds.bottom)
        val vx = velocityWithinBounds(x, bounds.left, bounds.right, state.vx)
        val vy = velocityWithinBounds(y, bounds.top, bounds.bottom, state.vy)
        return state.copy(x = x, y = y, vx = vx, vy = vy)
    }

    private fun velocityWithinBounds(position: Double, minimum: Double, maximum: Double, velocity: Double) = when {
        position == minimum && velocity < 0 -> 0.0
        position == maximum && velocity > 0 -> 0.0
        else -> velocity
    }
}
