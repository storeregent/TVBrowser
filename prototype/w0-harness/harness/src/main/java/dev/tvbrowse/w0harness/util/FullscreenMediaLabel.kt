package dev.tvbrowse.w0harness.util

import kotlin.math.abs
import kotlin.math.roundToInt

/** Labels describe measured JS results, never the requested seek distance. */
object FullscreenMediaLabel {
    fun text(action: FullscreenMediaKeys.Action, found: Boolean?, paused: Boolean?, before: Double?, after: Double?, error: String?): String {
        if (found == false) return "No video in page"
        if (error != null || found != true) return "No JS result: ${error ?: "js_result_unavailable"}"
        if (action == FullscreenMediaKeys.Action.FORWARD || action == FullscreenMediaKeys.Action.REWIND) {
            if (before == null || after == null || !before.isFinite() || !after.isFinite()) return "No JS result: missing_time"
            val delta = after - before
            if (abs(delta) < .5) return "Seek did not move"
            return "${if (delta > 0) "+" else "-"}${abs(delta).roundToInt()} s"
        }
        return when (paused) { true -> "Paused"; false -> "Playing"; null -> "No JS result: missing_paused" }
    }
}
