package dev.tvbrowse.browser.core.engine

/** Events that a [BrowserEngine] reports. */
sealed interface EngineEvent {
    /** A page load for [url] started. */
    data class PageStarted(val url: String) : EngineEvent

    /** The page load for [url] finished. */
    data class PageFinished(val url: String) : EngineEvent

    /** The engine's back/forward list changed; [canGoBack] is the engine's truth (TECH_SPEC §3.5). */
    data class HistoryChanged(val canGoBack: Boolean) : EngineEvent

    /** The renderer process is gone (FR-43); recovery arrives in W1.2. */
    data object RendererGone : EngineEvent
}
