package dev.tvbrowse.browser.feature.browser

/** Indeterminate and timed-out page queries fall back to the outer WebView scroll rule (D-1). */
internal enum class TopEdgeDecision { CanScroll, AtTop, Unknown, Timeout }

internal fun shouldRevealHud(result: TopEdgeDecision, rootCanScrollUp: Boolean): Boolean =
    !rootCanScrollUp && result != TopEdgeDecision.CanScroll
