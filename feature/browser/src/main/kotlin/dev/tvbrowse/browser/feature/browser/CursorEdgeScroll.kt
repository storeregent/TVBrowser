package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.CursorBounds
import dev.tvbrowse.browser.core.engine.CursorDirection

/** Scroll axes follow Android MotionEvent: vertical positive is up; horizontal positive is right. */
internal data class CursorEdgeScroll(val horizontal: Int, val vertical: Int)

internal fun edgeScroll(x: Double, y: Double, bounds: CursorBounds, held: CursorDirection): CursorEdgeScroll {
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
    return CursorEdgeScroll(horizontal, vertical)
}
