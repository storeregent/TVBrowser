package dev.tvbrowse.browser.engine.webview

/** CSS viewport coordinates, clipped to the visible top-level viewport. */
internal data class FocusedElementBounds(val left: Double, val top: Double, val right: Double, val bottom: Double)

/** Invalid script results are distinct from a valid observation that no element is focused. */
internal sealed interface FocusBoundsResult {
    data class Visible(
        val bounds: FocusedElementBounds,
        val lines: List<FocusedElementBounds> = emptyList(),
    ) : FocusBoundsResult
    data object None : FocusBoundsResult
    data object Invalid : FocusBoundsResult
}

/** Accept only the fixed bounded schema: [clipped element rect, [up to eight clipped line rects]]. */
@Suppress("ReturnCount") // Each malformed or out-of-range field fails closed.
internal fun parseFocusBounds(raw: String?): FocusBoundsResult {
    if (raw == null || raw.length > MAX_FOCUS_RESULT_LENGTH) return FocusBoundsResult.Invalid
    if (raw == "null") return FocusBoundsResult.None
    val match = FOCUS_RESULT_PATTERN.matchEntire(raw) ?: return FocusBoundsResult.Invalid
    val bounds = parseFocusRect(match.groupValues[1]) ?: return FocusBoundsResult.Invalid
    val lineMatches = FOCUS_RECT_PATTERN.findAll(match.groupValues[2]).toList()
    if (lineMatches.size > MAX_LINE_RECTS) return FocusBoundsResult.Invalid
    val lines = lineMatches.map { parseFocusRect(it.value) ?: return FocusBoundsResult.Invalid }
    val outside = lines.any {
        it.left < bounds.left || it.top < bounds.top || it.right > bounds.right || it.bottom > bounds.bottom
    }
    if (outside) {
        return FocusBoundsResult.Invalid
    }
    return FocusBoundsResult.Visible(bounds, lines)
}

private fun parseFocusRect(raw: String): FocusedElementBounds? {
    val values = FOCUS_NUMBER_PATTERN.findAll(raw).mapNotNull { it.value.toDoubleOrNull() }.toList()
    if (values.size != RECT_COMPONENTS || values.any { !it.isFinite() || it !in 0.0..MAX_FOCUS_COORDINATE }) {
        return null
    }
    val left = values[0]
    val top = values[1]
    val right = values[2]
    val bottom = values.last()
    return if (right > left && bottom > top) FocusedElementBounds(left, top, right, bottom) else null
}

private const val RECT_COMPONENTS = 4
private const val MAX_LINE_RECTS = 8
private const val MAX_FOCUS_RESULT_LENGTH = 2048
private const val MAX_FOCUS_COORDINATE = 1_000_000.0
private const val NUMBER = "-?(?:0|[1-9][0-9]*)(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?"
private const val RECT = "\\[\\s*$NUMBER\\s*,\\s*$NUMBER\\s*,\\s*$NUMBER\\s*,\\s*$NUMBER\\s*]"
private val FOCUS_NUMBER_PATTERN = Regex(NUMBER)
private val FOCUS_RECT_PATTERN = Regex(RECT)
private val FOCUS_RESULT_PATTERN = Regex("\\[\\s*($RECT)\\s*,\\s*\\[\\s*((?:$RECT(?:\\s*,\\s*$RECT)*)?)\\s*]\\s*]")
