package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.CursorBounds
import dev.tvbrowse.browser.core.engine.CursorDirection
import dev.tvbrowse.browser.core.engine.CursorState
import kotlin.math.max
import kotlin.math.min

/** Coordinates are physical pixels on screen, not WebView-local or Compose-local positions. */
internal data class CursorPoint(val x: Double, val y: Double)

internal data class CursorScreenRect(val left: Double, val top: Double, val right: Double, val bottom: Double)

/** Maps the WebView screen rect into the hot-spot safe bounds and the two output coordinate spaces. */
internal data class CursorPageGeometry(
    val page: CursorScreenRect,
    val safeFraction: Double,
    val minimumInsetPx: Double,
    val overlayOrigin: CursorPoint,
) {
    fun safeBounds(): CursorBounds {
        val horizontal = min((page.right - page.left) / 2, max(minimumInsetPx, (page.right - page.left) * safeFraction))
        val vertical = min((page.bottom - page.top) / 2, max(minimumInsetPx, (page.bottom - page.top) * safeFraction))
        return CursorBounds(
            page.left + horizontal,
            page.top + vertical,
            page.right - horizontal,
            page.bottom - vertical,
        )
    }

    fun center() = CursorState((page.left + page.right) / 2, (page.top + page.bottom) / 2)
    fun localX(screenX: Double) = screenX - page.left
    fun localY(screenY: Double) = screenY - page.top
    fun overlayX(screenX: Double) = screenX - overlayOrigin.x
    fun overlayY(screenY: Double) = screenY - overlayOrigin.y
}

internal enum class CursorKey { Up, Down, Left, Right }

/** Repeats never create a new press; simultaneous opposite keys cancel per axis. */
internal class CursorHeldKeys {
    private val pressed = mutableSetOf<CursorKey>()
    val anyPressed: Boolean get() = pressed.isNotEmpty()
    val direction: CursorDirection
        get() = CursorDirection(axis(CursorKey.Right, CursorKey.Left), axis(CursorKey.Down, CursorKey.Up))

    fun down(key: CursorKey, repeat: Boolean): Boolean = !repeat && pressed.add(key)
    fun up(key: CursorKey): Boolean = pressed.remove(key)
    fun contains(key: CursorKey): Boolean = key in pressed
    fun clear() = pressed.clear()

    private fun axis(positive: CursorKey, negative: CursorKey) =
        (if (positive in pressed) 1 else 0) - (if (negative in pressed) 1 else 0)
}
