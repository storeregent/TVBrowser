package dev.tvbrowse.browser.feature.browser

/** Indeterminate and timed-out page queries fall back to the outer WebView scroll rule (D-1). */
internal enum class TopEdgePageResult { CanScroll, AtTop, Unknown, Timeout }

internal fun shouldRevealHud(result: TopEdgePageResult, rootCanScrollUp: Boolean): Boolean =
    !rootCanScrollUp && result != TopEdgePageResult.CanScroll
