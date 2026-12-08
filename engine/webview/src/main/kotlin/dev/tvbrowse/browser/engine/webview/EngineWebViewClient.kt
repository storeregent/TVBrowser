package dev.tvbrowse.browser.engine.webview

import android.graphics.Bitmap
import android.net.http.SslError
import android.view.KeyEvent
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.net.toUri
import dev.tvbrowse.browser.core.engine.BackLandingGuard
import dev.tvbrowse.browser.core.engine.CertificateFailure
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.ExternalNavigationPolicy
import dev.tvbrowse.browser.core.engine.GuardReason
import dev.tvbrowse.browser.core.engine.NetworkFailure
import dev.tvbrowse.browser.core.engine.PageNavigationPolicy
import dev.tvbrowse.browser.core.engine.SignInPolicy
import dev.tvbrowse.browser.core.engine.TabManager
import dev.tvbrowse.browser.core.engine.isBackLandingGuardAllowed

/**
 * The only WebViewClient. Every callback below runs on the main thread (M-4); `shouldInterceptRequest`, which
 * runs on a WebView worker thread, is deliberately not overridden (ad-block comes in W8–9). Overridden:
 * `onPageStarted`, `onPageFinished`, `doUpdateVisitedHistory`, `shouldOverrideUrlLoading(WebView,
 * WebResourceRequest)`, `onReceivedSslError` and `onRenderProcessGone`. Callbacks from a WebView that is no
 * longer the live one (for example during a teardown) are ignored.
 */
// WebView dispatches each lifecycle and security callback separately; keep the sole client as their owner.
@Suppress("LongParameterList", "TooManyFunctions")
internal class EngineWebViewClient(
    private val owner: WebViewProcessOwner,
    private val tabManager: TabManager,
    private val bus: EngineEventBus,
    private val observer: NavigationObserver?,
    private val guard: BackLandingGuard,
    private val touchExploration: () -> Boolean,
    private val networkAvailable: () -> Boolean,
) : WebViewClient() {
    private var navigationId = 0L
    private var pendingRoot = false
    private var failedUrl: String? = null

    /** The next real main-frame commit should become the first entry after a navigation from Home. */
    fun startRoot() {
        pendingRoot = true
    }

    fun cancelRoot() {
        pendingRoot = false
    }

    /** Begin a browser command before invoking WebView, including commands with no PageStarted callback. */
    fun beginNavigation(url: String) {
        failedUrl = null
        navigationId++
        bus.emit(EngineEvent.PageStarted(url, navigationId))
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        if (url != null && view === owner.liveWebView) {
            observer?.onEvent(NavigationEventKind.Started, view, url)
            // WebView may start its own error document for the failed URL: keep the failure generation.
            if (url != failedUrl) beginNavigation(url)
        }
    }

    override fun onPageFinished(view: WebView, url: String?) {
        if (url != null && view === owner.liveWebView) {
            observer?.onEvent(NavigationEventKind.Finished, view, url)
            bus.emit(EngineEvent.PageFinished(url, navigationId))
        }
    }

    override fun onPageCommitVisible(view: WebView, url: String?) {
        if (view === owner.liveWebView) {
            observer?.onEvent(NavigationEventKind.VisualCommit, view, url)
            guard.commit(url)
            if (url != null) bus.emit(EngineEvent.PageVisualCommit(url, navigationId))
        }
    }

    private fun clearRootHistory(view: WebView, url: String) {
        view.clearHistory()
        observer?.onEvent(NavigationEventKind.RootHistoryCleared, view, url)
        cancelRoot()
        tabManager.onHistoryChanged(listOf(url), 0)
        bus.emit(EngineEvent.HistoryChanged(false, url, currentIndex = 0, historySize = 1))
    }

    override fun onUnhandledKeyEvent(view: WebView, event: KeyEvent) {
        val firstUpDown = event.keyCode == KeyEvent.KEYCODE_DPAD_UP &&
            event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0
        if (view === owner.liveWebView && firstUpDown) {
            bus.emit(EngineEvent.UnhandledUp)
        }
    }

    /** FR-13 W1–2: mirror the back/forward list. The mirror is restore-only; the WebView list stays the truth. */
    override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
        if (view !== owner.liveWebView) return
        val kind = if (isReload) NavigationEventKind.HistoryReload else NavigationEventKind.History
        observer?.onEvent(kind, view, url)
        // Lead's hypothesis: first non-reload history update after LoadUrl(newRoot) is the root commit.
        // The pushState trace and T-12 must verify the ordering; no claim is made until the emulator run.
        if (pendingRoot && !isReload && url != null) clearRootHistory(view, url)
        val list = view.copyBackForwardList()
        val entries = (0 until list.size).map { index -> list.getItemAtIndex(index).url }
        tabManager.onHistoryChanged(entries, list.currentIndex)
        bus.emit(
            EngineEvent.HistoryChanged(
                canGoBack = view.canGoBack(),
                currentUrl = list.currentItem?.url ?: url,
                currentIndex = list.currentIndex,
                historySize = list.size,
                canGoForward = view.canGoForward(),
            ),
        )
    }

    /**
     * Web schemes stay in the WebView. Every other scheme a page opens (`intent:`, `market:`, `tel:`, ...) is
     * blocked and never launched (W1.2 staging, Lead-approved; the §5.1 confirmation dialog comes in W1.3).
     */
    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        if (view === owner.liveWebView) {
            observer?.onEvent(NavigationEventKind.Request, view, request.url.toString(), request)
        }
        val isLiveMainFrame = view === owner.liveWebView && request.isForMainFrame
        if (isLiveMainFrame && !isBackLandingGuardAllowed(touchExploration())) {
            guard.reset(GuardReason.TouchExploration)
        }
        val cancelLandingReturn = isLiveMainFrame && guard.cancelRequest(
            request.url.toString(),
            mainFrame = true,
            hasGesture = request.hasGesture(),
        )
        return when {
            isLiveMainFrame && SignInPolicy.isBlockedUrl(request.url.toString()) -> {
                cancelRoot()
                bus.emit(EngineEvent.NavigationCancelled(navigationId))
                bus.emit(EngineEvent.SignInBlocked)
                true
            }
            cancelLandingReturn -> {
                observer?.onEvent(NavigationEventKind.Cancelled, view, null)
                bus.emit(EngineEvent.NavigationCancelled(navigationId))
                bus.emit(EngineEvent.BackLandingReturnCancelled)
                true
            }
            PageNavigationPolicy.isWebScheme(request.url.scheme) -> false
            else -> blockNonWebScheme(view, request)
        }
    }

    private fun blockNonWebScheme(view: WebView, request: WebResourceRequest): Boolean {
        if (view === owner.liveWebView) {
            if (request.isForMainFrame) {
                bus.emit(EngineEvent.NavigationCancelled(navigationId))
                val target = ExternalNavigationPolicy.sanitizedTarget(request.url.toString())
                bus.emit(target?.let { EngineEvent.ExternalNavigationRequested(it) } ?: EngineEvent.NoExternalApp)
            }
        }
        return true
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (view === owner.liveWebView && request.isForMainFrame) {
            cancelRoot()
            val url = request.url.toString()
            val failure = failureFor(error.errorCode)
            observer?.onEvent(NavigationEventKind.Error, view, url, request)
            if (failure != null) failedUrl = url
            bus.emit(EngineEvent.NavigationError(navigationId, failure, url))
        }
    }

    /** §5.1: a certificate error always cancels the load. There is no "proceed anyway". */
    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        handler.cancel()
        if (view === owner.liveWebView) {
            cancelRoot()
            bus.emit(EngineEvent.NavigationCancelled(navigationId))
            failedUrl = error.url
            observer?.onEvent(NavigationEventKind.Error, view, error.url)
            val host = error.url?.toUri()?.host.orEmpty()
            bus.emit(EngineEvent.SslFailure(navigationId, host, certificateFailure(error.primaryError)))
        }
    }

    private fun failureFor(code: Int): NetworkFailure? = when {
        code !in NETWORK_ERRORS -> null
        !networkAvailable() -> NetworkFailure.NoConnection
        code == ERROR_HOST_LOOKUP -> NetworkFailure.Dns
        code == ERROR_TIMEOUT -> NetworkFailure.Timeout
        else -> NetworkFailure.Connection
    }

    private companion object {
        val NETWORK_ERRORS = setOf(ERROR_HOST_LOOKUP, ERROR_TIMEOUT, ERROR_CONNECT, ERROR_IO)
    }

    private fun certificateFailure(code: Int): CertificateFailure = when (code) {
        SslError.SSL_NOTYETVALID -> CertificateFailure.NotYetValid
        SslError.SSL_EXPIRED -> CertificateFailure.Expired
        SslError.SSL_IDMISMATCH -> CertificateFailure.IdMismatch
        SslError.SSL_UNTRUSTED -> CertificateFailure.Untrusted
        SslError.SSL_DATE_INVALID -> CertificateFailure.DateInvalid
        SslError.SSL_INVALID -> CertificateFailure.Invalid
        else -> CertificateFailure.Other
    }

    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean =
        owner.onRenderProcessGone(view, detail.didCrash())
}
