package dev.tvbrowse.browser.engine.webview

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Looper
import android.view.accessibility.AccessibilityManager
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tvbrowse.browser.core.engine.BackLandingGuard
import dev.tvbrowse.browser.core.engine.BrowserEngine
import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.ExternalNavigationPolicy
import dev.tvbrowse.browser.core.engine.SignInPolicy
import dev.tvbrowse.browser.core.engine.TabManager
import dev.tvbrowse.browser.core.engine.isSameDocumentNavigation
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
    private val bus: EngineEventBus,
    observer: Optional<NavigationObserver>,
    private val guard: BackLandingGuard,
    @param:ApplicationContext private val context: Context,
) : BrowserEngine {
    private val navigationObserver = observer.orElse(null)
    private val client = EngineWebViewClient(
        owner,
        tabManager,
        bus,
        navigationObserver,
        guard,
        ::touchExploration,
        ::networkAvailable,
    )

    init {
        navigationObserver?.let { observer -> guard.onTransition = observer::onGuardTransition }
    }

    override val events: Flow<EngineEvent> = bus.events

    private fun accessibilityManager(): AccessibilityManager =
        context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager

    private fun touchExploration(): Boolean = accessibilityManager().isTouchExplorationEnabled

    private fun networkAvailable(): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return manager.getNetworkCapabilities(manager.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    override fun execute(command: EngineCommand) {
        check(Looper.myLooper() == Looper.getMainLooper()) { "BrowserEngine commands run on the main thread" }
        when (command) {
            is EngineCommand.LoadUrl -> loadUrl(command)
            EngineCommand.GoBack -> owner.liveWebView?.takeIf { it.canGoBack() }?.let { view ->
                val ime = ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true
                val manager = accessibilityManager()
                val accessibility = AccessibilityState(manager.isEnabled, manager.isTouchExplorationEnabled)
                navigationObserver?.onEvent(NavigationEventKind.GoBack, view, view.url, accessibility = accessibility)
                guard.arm(view.url, imeVisible = ime, touchExploration = accessibility.touchExploration)
                view.url?.let(client::beginNavigation)
                view.goBack()
            }
            EngineCommand.GoForward -> owner.liveWebView?.takeIf { it.canGoForward() }?.let { view ->
                guard.command()
                view.url?.let(client::beginNavigation)
                view.goForward()
            }
            EngineCommand.StopForHome -> {
                guard.command()
                client.cancelRoot()
                owner.liveWebView?.let { view ->
                    view.stopLoading()
                    view.onPause()
                }
            }
            is EngineCommand.OpenExternal -> openExternal(command.target)
            EngineCommand.UserInput -> guard.input()
            EngineCommand.Reload -> {
                guard.command()
                owner.liveWebView?.let { view ->
                    view.url?.let(client::beginNavigation)
                    view.reload()
                }
            }
        }
    }

    /** A new implicit intent contains only confirmed data and BROWSABLE; no page-supplied metadata survives. */
    private fun openExternal(target: String) {
        val safe = ExternalNavigationPolicy.sanitizedTarget(target)
        if (safe == null) {
            bus.emit(EngineEvent.NoExternalApp)
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, safe.toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            bus.emit(EngineEvent.NoExternalApp)
        } catch (_: SecurityException) {
            bus.emit(EngineEvent.NoExternalApp)
        }
    }

    private fun loadUrl(command: EngineCommand.LoadUrl) {
        guard.command()
        if (SignInPolicy.isBlockedUrl(command.url)) {
            client.cancelRoot()
            bus.emit(EngineEvent.SignInBlocked)
        } else {
            owner.webViewForNavigation(client)?.let { view ->
                if (command.newRoot) {
                    client.startRoot()
                    navigationObserver?.onEvent(NavigationEventKind.RootCommand, view, command.url)
                } else {
                    client.cancelRoot()
                }
                if (!isSameDocumentNavigation(view.url, command.url)) client.beginNavigation(command.url)
                view.loadUrl(command.url)
            }
        }
    }
}
