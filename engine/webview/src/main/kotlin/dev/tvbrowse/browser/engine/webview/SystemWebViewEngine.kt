package dev.tvbrowse.browser.engine.webview

import android.os.Looper
import dev.tvbrowse.browser.core.engine.BrowserEngine
import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.TabManager
import kotlinx.coroutines.flow.Flow
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The system WebView engine (TECH_SPEC §3.4): exactly one live WebView (X-2), owned by [WebViewProcessOwner].
 * Commands and events are on the main thread.
 */
@Singleton
class SystemWebViewEngine @Inject constructor(
    private val owner: WebViewProcessOwner,
    tabManager: TabManager,
    bus: EngineEventBus,
    observer: Optional<NavigationObserver>,
) : BrowserEngine {
    private val navigationObserver = observer.orElse(null)
    private val client = EngineWebViewClient(owner, tabManager, bus, navigationObserver)

    override val events: Flow<EngineEvent> = bus.events

    override fun execute(command: EngineCommand) {
        check(Looper.myLooper() == Looper.getMainLooper()) { "BrowserEngine commands run on the main thread" }
        when (command) {
            is EngineCommand.LoadUrl -> owner.webViewForNavigation(client)?.loadUrl(command.url)
            EngineCommand.GoBack -> owner.liveWebView?.takeIf { it.canGoBack() }?.let { view ->
                navigationObserver?.onEvent("goBack", view, view.url)
                view.goBack()
            }
            EngineCommand.Reload -> owner.liveWebView?.reload()
        }
    }
}
