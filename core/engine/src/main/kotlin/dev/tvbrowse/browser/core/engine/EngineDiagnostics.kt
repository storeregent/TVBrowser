package dev.tvbrowse.browser.core.engine

/** Engine counters for the debug diagnostics panel (TECH_SPEC §7.5). */
data class EngineDiagnostics(
    /** The WebView package version, or null before it was read. */
    val webViewVersion: String? = null,
    /** Renderer crashes that `WebViewProcessOwner` recovered from in this process (FR-43). */
    val rendererCrashesRecovered: Int = 0,
)
