package dev.tvbrowse.browser.core.engine

/** Commands that features send to a [BrowserEngine]. */
sealed interface EngineCommand {
    /** Load [url] in the active tab. */
    class LoadUrl(val url: String) : EngineCommand

    /** Go one entry back in the engine's own history (TECH_SPEC §3.5). */
    object GoBack : EngineCommand

    /** Reload the current page. */
    object Reload : EngineCommand
}
