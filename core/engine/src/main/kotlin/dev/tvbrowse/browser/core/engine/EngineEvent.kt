package dev.tvbrowse.browser.core.engine

/** Events that a [BrowserEngine] reports. */
sealed interface EngineEvent {
    /** A page load for [url] started. */
    class PageStarted(val url: String) : EngineEvent

    /** The page load for [url] finished. */
    class PageFinished(val url: String) : EngineEvent

    /** The engine's back/forward list changed; [canGoBack] is the engine's truth (TECH_SPEC §3.5). */
    class HistoryChanged(val canGoBack: Boolean) : EngineEvent

    /** The renderer process is gone (FR-43); recovery arrives in W1.2. */
    object RendererGone : EngineEvent
}
