package dev.tvbrowse.browser.engine.webview

/** CSS viewport coordinates, clipped to the visible top-level viewport. */
internal data class FocusedElementBounds(val left: Double, val top: Double, val right: Double, val bottom: Double)

/** Invalid script results are distinct from a valid observation that no element is focused. */
internal sealed interface FocusBoundsResult {
    data class Visible(val bounds: FocusedElementBounds) : FocusBoundsResult
    data object None : FocusBoundsResult
    data object Invalid : FocusBoundsResult
}

/** evaluateJavascript returns JSON; accept only null or a bounded array of four finite numbers. */
internal fun parseFocusBounds(raw: String?): FocusBoundsResult {
    if (raw == null || raw.length > MAX_FOCUS_RESULT_LENGTH) return FocusBoundsResult.Invalid
    if (raw == "null") return FocusBoundsResult.None
    val match = FOCUS_RECT_PATTERN.matchEntire(raw) ?: return FocusBoundsResult.Invalid
    val values = match.groupValues.drop(1).map { it.toDoubleOrNull() ?: return FocusBoundsResult.Invalid }
    if (values.any { !it.isFinite() || it < 0.0 || it > MAX_FOCUS_COORDINATE }) return FocusBoundsResult.Invalid
    val (left, top, right, bottom) = values
    if (right <= left || bottom <= top) return FocusBoundsResult.Invalid
    return FocusBoundsResult.Visible(FocusedElementBounds(left, top, right, bottom))
}

private const val MAX_FOCUS_RESULT_LENGTH = 160
private const val MAX_FOCUS_COORDINATE = 1_000_000.0
private const val NUMBER = "(-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?)"
private val FOCUS_RECT_PATTERN = Regex("\\[\\s*$NUMBER\\s*,\\s*$NUMBER\\s*,\\s*$NUMBER\\s*,\\s*$NUMBER\\s*]")
