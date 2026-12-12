package dev.tvbrowse.browser.feature.browser

/** Indeterminate and timed-out page queries fall back to the outer WebView scroll rule (D-1). */
internal enum class TopEdgeDecision { CanScroll, AtTop, Unknown, Timeout }

internal fun shouldStopWheel(result: TopEdgeDecision, rootCanScrollUp: Boolean): Boolean =
    !rootCanScrollUp && result != TopEdgeDecision.CanScroll

internal fun shouldRevealHud(result: TopEdgeDecision, rootCanScrollUp: Boolean, fresh: Boolean): Boolean =
    fresh && shouldStopWheel(result, rootCanScrollUp)

internal fun topQueryDue(lastQuery: Long, now: Long): Boolean =
    lastQuery == Long.MIN_VALUE || now - lastQuery >= TOP_QUERY_INTERVAL_MS

private const val TOP_QUERY_INTERVAL_MS = 200L
