package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.ui.PageFocusRect
import dev.tvbrowse.browser.core.ui.PageFocusResult

/** Grow short text inside the element, then pad and clip to the visible page. */
internal fun focusIndicationRect(
    geometry: PageFocusResult.Visible,
    page: PageFocusRect,
    padding: Float,
    minimumWidth: Float,
    minimumHeight: Float,
): PageFocusRect {
    val lines = geometry.lines
    if (lines.isEmpty()) return geometry.rect
    val left = lines.minOf { it.left }
    val top = lines.minOf { it.top }
    val right = lines.maxOf { it.right }
    val bottom = lines.maxOf { it.bottom }
    val growX = ((minimumWidth - (right - left)) / 2f).coerceAtLeast(0f)
    val growY = ((minimumHeight - (bottom - top)) / 2f).coerceAtLeast(0f)
    val bounds = geometry.rect
    return PageFocusRect(
        (maxOf(left - growX, bounds.left) - padding).coerceAtLeast(page.left),
        (maxOf(top - growY, bounds.top) - padding).coerceAtLeast(page.top),
        (minOf(right + growX, bounds.right) + padding).coerceAtMost(page.right),
        (minOf(bottom + growY, bounds.bottom) + padding).coerceAtMost(page.bottom),
    )
}
