package dev.tvbrowse.browser.engine.webview

import android.app.Activity
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import dev.tvbrowse.browser.core.engine.BackLandingGuard
import dev.tvbrowse.browser.core.engine.CrashDecision
import dev.tvbrowse.browser.core.engine.CrashLoopGuard
import dev.tvbrowse.browser.core.engine.EngineDiagnostics
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.EngineUnavailableReason
import dev.tvbrowse.browser.core.engine.GuardReason
import dev.tvbrowse.browser.core.engine.LogLevel
import dev.tvbrowse.browser.core.engine.Logger
import dev.tvbrowse.browser.core.engine.SafeBrowsingController
import dev.tvbrowse.browser.core.engine.TabManager
import dev.tvbrowse.browser.core.engine.WebViewStatus
import dev.tvbrowse.browser.core.engine.WebViewVersionPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Process-wide owner of the WebView lifetime (TECH_SPEC §3.4). Main thread only.
 *
 * 1. **Timers (M-9, L1).** The only caller of `pauseTimers()` / `resumeTimers()`. They follow the host
 *    Activity's `onStart` / `onStop`: the app has one Activity, so its start and stop are exactly the app's
 *    foreground and background, without the 700 ms delay of `ProcessLifecycleOwner` and without a new
 *    dependency. `pauseTimers()` is process-wide and survives the WebView, so the paused state is remembered
 *    and the next WebView resumes the timers: a relaunch after a Back exit always plays (T-5).
 * 2. **Renderer crashes (FR-43).** `onRenderProcessGone` destroys the dead WebView, creates a new one through
 *    [WebViewFactory], reloads the last real URL of the [TabManager] mirror and returns `true`. [CrashLoopGuard]
 *    allows 2 recoveries per 60 s; the next crash shows the recovery-limit message instead.
 * 3. **Version guard (NFR-12).** No WebView is created when the package is missing or too old.
 */
@Singleton
// This process-wide owner needs each dependency for its lifecycle, recovery and logging responsibilities.
@Suppress("LongParameterList", "TooManyFunctions")
class WebViewProcessOwner @Inject constructor(
    private val host: WebViewHost,
    private val factory: WebViewFactory,
    private val crashLoopGuard: CrashLoopGuard,
    private val tabManager: TabManager,
    private val bus: EngineEventBus,
    private val logger: Logger,
    private val backLandingGuard: BackLandingGuard,
) : SafeBrowsingController {
    private var client: WebViewClient? = null
    private var hostStarted = false
    private var surfaceShown = false
    private var pageFocusable = true
    private var timersPaused = false
    private var restoreUrl: String? = null
    private val mutableDiagnostics = MutableStateFlow(EngineDiagnostics())

    /** Counters for the debug diagnostics strip (TECH_SPEC §7.5). */
    val diagnostics: StateFlow<EngineDiagnostics> = mutableDiagnostics.asStateFlow()

    /** The live WebView, or null when there is none. */
    val liveWebView: WebView? get() = host.webView
    val inputTargetView: android.view.View? get() = host.inputTargetView
    val isFullscreen: Boolean get() = host.isFullscreen
    val pageHasFocus: Boolean get() = host.pageHasFocus
    internal var onInputTargetChanged: (() -> Unit)?
        get() = host.onTargetChanged
        set(value) { host.onTargetChanged = value }

    fun exitFullscreen() = host.hideFullscreen()

    override fun setEnabled(enabled: Boolean) = factory.setSafeBrowsing(enabled, liveWebView)

    /** Called from `Activity.onCreate`, before the content is set. */
    fun attachHost(activity: Activity, lifecycle: Lifecycle) {
        backLandingGuard.reset(GuardReason.HostReset)
        if (host.context != null) host.detach()
        host.attach(activity)
        lifecycle.addObserver(HostObserver(activity))
        // The previous Activity was recreated (a configuration change outside the P-4 list): show the same page.
        val url = restoreUrl
        val knownClient = client
        restoreUrl = null
        if (url != null && knownClient != null) create(knownClient)?.loadUrl(url)
    }

    /** The view that `AndroidView` shows: the container of the live WebView (P-4). */
    fun surfaceContainer(): View = host.container()

    /**
     * Remounting a page after Home resumes the instance paused by StopForHome/onSurfaceHidden.
     * Same-activity timer/media resumption is NOT TESTED until the new Home-return instrumentation runs;
     * T-5 proves the separate background/relaunch timer path only.
     */
    fun onSurfaceShown() {
        surfaceShown = true
        host.webView?.let { view ->
            if (hostStarted) view.onResume()
            host.focus(view)
        }
    }

    /** An error panel owns focus; WebView cannot take it back on a late internal error-page commit. */
    fun setPageFocusable(focusable: Boolean) {
        pageFocusable = focusable
        host.inputTargetView?.let { view ->
            view.isFocusableInTouchMode = focusable
            view.isFocusable = focusable
            if (!focusable) view.clearFocus()
        }
    }

    /** Return input focus to the live page when focused browser chrome closes. */
    fun focusPage(stillAllowed: () -> Boolean = { true }) {
        if (pageFocusable && stillAllowed() && !host.focusFullscreen()) {
            host.webView?.let { view -> focusPageView(view, stillAllowed) }
        }
    }

    private fun focusPageView(view: WebView, stillAllowed: () -> Boolean) {
        if (view.isAttachedToWindow && view.isFocusable) {
            if (stillAllowed()) view.requestFocus()
        } else {
            host.focus(view) { pageFocusable && stillAllowed() }
        }
    }

    /** Home covers the page: pause its media and rendering (the WebView itself stays alive). */
    fun onSurfaceHidden() {
        surfaceShown = false
        host.hideFullscreen(restoreFocus = false)
        host.webView?.onPause()
    }

    /** The WebView for a navigation, created lazily on the first one (NFR-03, NFR-11). Null: none can exist. */
    fun webViewForNavigation(client: WebViewClient): WebView? {
        this.client = client
        return host.webView ?: create(client)
    }

    /**
     * `WebViewClient.onRenderProcessGone` for every WebView. Returns `true`: the app handled the loss and stays
     * alive (returning false would kill the app process).
     */
    fun onRenderProcessGone(view: WebView, didCrash: Boolean): Boolean {
        val wasLive = view === host.webView
        if (wasLive) backLandingGuard.reset(GuardReason.RendererGone)
        host.discard(view)
        logger.log(LogLevel.Warn, TAG, "Renderer process gone (crash: $didCrash, live WebView: $wasLive)")
        if (wasLive) recover()
        return true
    }

    /** The installed WebView version name, or null when none is installed or enabled. Any thread. */
    fun currentWebViewVersion(): String? = factory.currentVersionName()

    /**
     * A fresh crash-loop window and counter for each instrumented test (T-3, T-4). Called only by the debug
     * source set's `WebViewTestHooks`; `internal`, so nothing outside this module can call it, and R8 removes it
     * from `releaseLike` because nothing there calls it.
     */
    internal fun resetRecoveryState() {
        crashLoopGuard.reset()
        mutableDiagnostics.update { it.copy(rendererCrashesRecovered = 0) }
    }

    private fun create(client: WebViewClient): WebView? {
        val context = host.context ?: return null
        val reason = when (WebViewVersionPolicy.decide(currentWebViewVersion())) {
            is WebViewStatus.Supported -> null
            WebViewStatus.Missing -> EngineUnavailableReason.WebViewMissing
            is WebViewStatus.TooOld -> EngineUnavailableReason.WebViewTooOld
        }
        val view = if (reason == null) factory.create(context, client) { it === liveWebView } else null
        if (view == null) {
            val unavailable = reason ?: EngineUnavailableReason.WebViewMissing
            logger.log(LogLevel.Warn, TAG, "No WebView: $unavailable")
            bus.emit(EngineEvent.EngineUnavailable(unavailable))
        } else {
            if (timersPaused) {
                view.resumeTimers()
                timersPaused = false
            }
            host.install(view)
            setPageFocusable(pageFocusable)
            mutableDiagnostics.update { it.copy(webViewVersion = currentWebViewVersion()) }
            if (surfaceShown) host.focus(view)
        }
        return view
    }

    private fun recover() {
        when (crashLoopGuard.onCrash()) {
            CrashDecision.Recover -> {
                mutableDiagnostics.update { it.copy(rendererCrashesRecovered = it.rendererCrashesRecovered + 1) }
                val count = mutableDiagnostics.value.rendererCrashesRecovered
                val url = tabManager.activeTab.nav.lastRealUrl
                val view = url?.let { client?.let(::create) }
                if (view == null) tabManager.clear()
                bus.emit(EngineEvent.RendererRecovered(count, reloading = view != null))
                if (url != null) view?.loadUrl(url)
            }
            CrashDecision.LimitReached -> {
                logger.log(LogLevel.Warn, TAG, "Renderer crash loop: recovery limit reached")
                tabManager.clear()
                bus.emit(EngineEvent.RecoveryLimitReached)
            }
        }
    }

    private inner class HostObserver(private val activity: Activity) : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            if (!host.isAttachedTo(activity)) return
            hostStarted = true
            host.webView?.let { view ->
                view.resumeTimers()
                timersPaused = false
                if (surfaceShown) view.onResume()
            }
        }

        override fun onStop(owner: LifecycleOwner) {
            if (!host.isAttachedTo(activity)) return
            hostStarted = false
            host.webView?.let { view ->
                view.onPause()
                view.pauseTimers()
                timersPaused = true
            }
        }

        override fun onDestroy(owner: LifecycleOwner) {
            owner.lifecycle.removeObserver(this)
            if (!host.isAttachedTo(activity)) return
            if (activity.isFinishing) {
                // Back on Home finished the Activity: a relaunch starts on Home (§3.5 case 2).
                tabManager.clear()
            } else {
                restoreUrl = tabManager.activeTab.nav.lastRealUrl
            }
            backLandingGuard.reset(GuardReason.HostReset)
            host.detach()
        }
    }

    private companion object {
        const val TAG = "WebViewProcessOwner"
    }
}
