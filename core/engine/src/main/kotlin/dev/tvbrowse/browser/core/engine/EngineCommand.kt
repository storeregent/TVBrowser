package dev.tvbrowse.browser.core.engine

/** Commands that features send to a [BrowserEngine]. */
sealed interface EngineCommand {
    /** Load [url] in the active tab. */
    data class LoadUrl(val url: String, val newRoot: Boolean = false) : EngineCommand

    /** Stop the old page before showing Home. */
    data object StopForHome : EngineCommand

    /** Go one entry back in the engine's own history (TECH_SPEC §3.5). */
    data object GoBack : EngineCommand

    /** Go one entry forward in the engine history. */
    data object GoForward : EngineCommand

    /** Open a confirmed external target; engine revalidates it before launching. */
    data class OpenExternal(val target: String) : EngineCommand

    /** Disarm the Back landing guard after user input or IME visibility. */
    data object UserInput : EngineCommand

    /** Reload the current page. */
    data object Reload : EngineCommand
}
