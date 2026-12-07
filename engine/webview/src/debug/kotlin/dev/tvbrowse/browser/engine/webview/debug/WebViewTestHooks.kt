package dev.tvbrowse.browser.engine.webview.debug

import android.content.Context
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import dev.tvbrowse.browser.engine.webview.WebViewFactory
import dev.tvbrowse.browser.engine.webview.WebViewProcessOwner
import javax.inject.Inject

/** What T-6 reads back from a WebView that [WebViewFactory] created (brief §4.4). */
data class SecurityReadback(
    val javaScriptEnabled: Boolean,
    val allowFileAccess: Boolean,
    val allowContentAccess: Boolean,
    val allowFileAccessFromFileUrls: Boolean,
    val allowUniversalAccessFromFileUrls: Boolean,
    val mixedContentNeverAllow: Boolean,
    val javaScriptCanOpenWindowsAutomatically: Boolean,
    val supportMultipleWindows: Boolean,
    val mediaPlaybackRequiresUserGesture: Boolean,
    val safeBrowsingEnabled: Boolean,
    val acceptThirdPartyCookies: Boolean,
)

/** Snapshot for I-1 observations. This is diagnostic only and never drives production navigation. */
data class TestHistorySnapshot(
    val url: String?,
    val currentIndex: Int,
    val historySize: Int,
    val canGoBack: Boolean,
    val progress: Int,
)

/**
 * WebView test hooks for the instrumented tests in `:app` (debug source set only; the P-10 check proves this
 * package is absent from `releaseLike`). The tests reach them through `DebugHooks`, never through an intent
 * (M-1). They exist so that no test code outside `:engine:webview` touches `android.webkit` (§3.3 rule 1).
 * Every function runs on the main thread.
 */
class WebViewTestHooks @Inject constructor(
    private val owner: WebViewProcessOwner,
    private val factory: WebViewFactory,
    private val trace: NavigationTrace,
) {
    /** A fresh crash-loop window and recovery counter (T-3, T-4). */
    fun resetRecoveryState() = owner.resetRecoveryState()

    /** Clear and read I-1 callback diagnostics. Both run on the main thread. */
    fun clearNavigationTrace() = trace.clear()

    fun navigationTrace(): List<NavigationTraceEvent> = trace.snapshot()

    /** The identity of the live WebView (T-7: the same instance after a configuration change), or null. */
    fun liveWebViewId(): Int? = owner.liveWebView?.let(System::identityHashCode)

    /** The live WebView's `canGoBack()`, the value the app's Back uses (TECH_SPEC §3.5), or null without one. */
    fun canGoBack(): Boolean? = owner.liveWebView?.canGoBack()

    /** Main-thread snapshot of a pending load and its back-forward list (I-1). */
    fun historySnapshot(): TestHistorySnapshot? = owner.liveWebView?.let { view ->
        val history = view.copyBackForwardList()
        TestHistorySnapshot(view.url, history.currentIndex, history.size, view.canGoBack(), view.progress)
    }

    /** Runs [script] in the live page; [onResult] gets the JSON result, or null without a live WebView. */
    fun evaluate(script: String, onResult: (String?) -> Unit) {
        val view = owner.liveWebView
        if (view == null) onResult(null) else view.evaluateJavascript(script) { result -> onResult(result) }
    }

    /**
     * Creates a WebView through the factory, reads every §5.1 value that has a getter, and destroys it.
     * Geolocation and web-contents debugging have no getter; `SecurityDefaultsTest` covers them on the JVM.
     */
    // The file-URL getters are deprecated since API 30 but still report the value.
    @Suppress("DEPRECATION")
    fun readBackSecuritySettings(context: Context): SecurityReadback {
        val view = checkNotNull(factory.create(context, ReadbackClient())) { "no WebView package" }
        val settings = view.settings
        val readback = SecurityReadback(
            javaScriptEnabled = settings.javaScriptEnabled,
            allowFileAccess = settings.allowFileAccess,
            allowContentAccess = settings.allowContentAccess,
            allowFileAccessFromFileUrls = settings.allowFileAccessFromFileURLs,
            allowUniversalAccessFromFileUrls = settings.allowUniversalAccessFromFileURLs,
            mixedContentNeverAllow = settings.mixedContentMode == WebSettings.MIXED_CONTENT_NEVER_ALLOW,
            javaScriptCanOpenWindowsAutomatically = settings.javaScriptCanOpenWindowsAutomatically,
            supportMultipleWindows = settings.supportMultipleWindows(),
            mediaPlaybackRequiresUserGesture = settings.mediaPlaybackRequiresUserGesture,
            safeBrowsingEnabled = settings.safeBrowsingEnabled,
            acceptThirdPartyCookies = CookieManager.getInstance().acceptThirdPartyCookies(view),
        )
        view.stopLoading()
        view.destroy()
        return readback
    }
}

/**
 * The client of the readback WebView. It loads nothing, but if its renderer still goes away, it is destroyed
 * and the app stays alive (returning false would kill the app process).
 */
private class ReadbackClient : WebViewClient() {
    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        view.destroy()
        return true
    }
}
