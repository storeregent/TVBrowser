package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.CursorBounds
import dev.tvbrowse.browser.core.engine.CursorDirection

/** Wheel axes: vertical positive is up; horizontal depends on the running WebView. */
internal data class CursorEdgeScroll(val horizontal: Int, val vertical: Int)

/**
 * Choose the edge wheel without a root scrollability gate: the root cannot report carousels under the cursor,
 * and an unconsumed wheel at a wall is a no-op.
 */
internal fun edgeScroll(
    x: Double,
    y: Double,
    bounds: CursorBounds,
    held: CursorDirection,
    horizontalSign: Int,
): CursorEdgeScroll {
    val horizontal = when {
        x <= bounds.left && held.x < 0 -> -1
        x >= bounds.right && held.x > 0 -> 1
        else -> 0
    }
    val vertical = when {
        y <= bounds.top && held.y < 0 -> 1
        y >= bounds.bottom && held.y > 0 -> -1
        else -> 0
    }
    return CursorEdgeScroll(horizontal * horizontalSign, vertical)
}

/** Convert the injected wheel axis back to Android View.canScrollHorizontally direction. */
internal fun horizontalCanScrollDirection(wheel: Int, horizontalSign: Int): Int = wheel * horizontalSign
