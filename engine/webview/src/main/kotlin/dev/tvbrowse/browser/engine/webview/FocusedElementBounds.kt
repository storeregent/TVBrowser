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
internal fun parseFocusBounds(raw: String?): FocusBoundsResult = when {
    raw == null || raw.length > MAX_FOCUS_RESULT_LENGTH -> FocusBoundsResult.Invalid
    raw == "null" -> FocusBoundsResult.None
    else -> FOCUS_RECT_PATTERN.matchEntire(raw)?.let(::parseFocusRect) ?: FocusBoundsResult.Invalid
}

private fun parseFocusRect(match: MatchResult): FocusBoundsResult {
    val values = match.groupValues.drop(1).mapNotNull(String::toDoubleOrNull)
    return if (values.size != RECT_COMPONENTS || values.any { !it.isFinite() || it !in 0.0..MAX_FOCUS_COORDINATE }) {
        FocusBoundsResult.Invalid
    } else {
        val left = values[0]
        val top = values[1]
        val right = values[2]
        val bottom = values.last()
        if (right <= left || bottom <= top) {
            FocusBoundsResult.Invalid
        } else {
            FocusBoundsResult.Visible(FocusedElementBounds(left, top, right, bottom))
        }
    }
}

private const val RECT_COMPONENTS = 4
private const val MAX_FOCUS_RESULT_LENGTH = 160
private const val MAX_FOCUS_COORDINATE = 1_000_000.0
private const val NUMBER = "(-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?)"
private val FOCUS_RECT_PATTERN = Regex("\\[\\s*$NUMBER\\s*,\\s*$NUMBER\\s*,\\s*$NUMBER\\s*,\\s*$NUMBER\\s*]")
