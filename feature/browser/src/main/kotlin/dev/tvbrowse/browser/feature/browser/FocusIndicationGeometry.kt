package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.ui.PageFocusRect
import dev.tvbrowse.browser.core.ui.PageFocusResult

/** Line bounds already use the shared CSS-to-screen converter and are clipped to the visible element. */
@Suppress("ReturnCount") // Empty or undersized text uses the element rectangle.
internal fun focusIndicationRect(
    geometry: PageFocusResult.Visible,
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
    if (right - left < minimumWidth || bottom - top < minimumHeight) return geometry.rect
    val bounds = geometry.rect
    return PageFocusRect(
        (left - padding).coerceAtLeast(bounds.left),
        (top - padding).coerceAtLeast(bounds.top),
        (right + padding).coerceAtMost(bounds.right),
        (bottom + padding).coerceAtMost(bounds.bottom),
    )
}
