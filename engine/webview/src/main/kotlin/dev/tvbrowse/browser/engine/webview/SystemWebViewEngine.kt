package dev.tvbrowse.browser.engine.webview

import dev.tvbrowse.browser.core.engine.BrowserEngine
import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The system WebView engine. W1.1 skeleton: it creates no WebView and ignores every command
 * (no crash, no network). W1.2 adds the WebView, created through WebViewFactory and WebViewProcessOwner.
 */
@Singleton
class SystemWebViewEngine @Inject constructor() : BrowserEngine {
    override val events: Flow<EngineEvent> = emptyFlow()

    override fun execute(command: EngineCommand) = Unit
}
