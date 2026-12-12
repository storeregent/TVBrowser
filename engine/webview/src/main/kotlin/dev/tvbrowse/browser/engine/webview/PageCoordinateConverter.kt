package dev.tvbrowse.browser.engine.webview

/** Input target screen geometry and WebView's physical-pixels-per-CSS-pixel scale. */
internal data class PageCoordinateConverter(
    val screenLeft: Float,
    val screenTop: Float,
    val width: Float,
    val height: Float,
    val scale: Float,
) {
    val valid: Boolean get() = scale.isFinite() && scale > 0f && width > 0f && height > 0f &&
        listOf(screenLeft, screenTop, width, height).all(Float::isFinite)

    fun cssPoint(localX: Float, localY: Float): Pair<Float, Float>? =
        if (valid && localX.isFinite() && localY.isFinite()) localX / scale to localY / scale else null

    fun screenBounds(rect: FocusedElementBounds): ScreenFocusRect? {
        if (!valid) return null
        val left = (screenLeft + rect.left.toFloat() * scale).coerceIn(screenLeft, screenLeft + width)
        val top = (screenTop + rect.top.toFloat() * scale).coerceIn(screenTop, screenTop + height)
        val right = (screenLeft + rect.right.toFloat() * scale).coerceIn(screenLeft, screenLeft + width)
        val bottom = (screenTop + rect.bottom.toFloat() * scale).coerceIn(screenTop, screenTop + height)
        return if (right > left && bottom > top) ScreenFocusRect(left, top, right, bottom) else null
    }
}

internal data class ScreenFocusRect(val left: Float, val top: Float, val right: Float, val bottom: Float)
