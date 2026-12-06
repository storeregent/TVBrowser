package dev.tvbrowse.browser.core.engine

import kotlinx.coroutines.flow.Flow

/**
 * The browser engine as seen by features. Features talk only to this interface (TECH_SPEC §3.3 rule 2);
 * the WebView implementation lives in `:engine:webview`.
 */
interface BrowserEngine {
    /** Events from the engine, in the order they happen. */
    val events: Flow<EngineEvent>

    /** Sends one command to the engine. */
    fun execute(command: EngineCommand)
}
