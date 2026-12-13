package dev.tvbrowse.browser.engine.webview.debug

import android.content.Context
import android.graphics.Rect
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.net.toUri
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.engine.webview.EngineEventBus
import dev.tvbrowse.browser.engine.webview.SurfaceObserver
import dev.tvbrowse.browser.engine.webview.WebViewFactory
import dev.tvbrowse.browser.engine.webview.WebViewProcessOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What T-6 reads back from a WebView that [WebViewFactory] created (brief §4.4). */
data class SecurityReadback(
    val javaScriptEnabled: Boolean,
    val domStorageEnabled: Boolean,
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

/** Layout settings read from a factory-created WebView (not a viewport override). */
data class DesktopSettingsReadback(
    val defaultUserAgent: String,
    val appliedUserAgent: String,
    val wideViewport: Boolean,
    val overviewMode: Boolean,
    val textZoom: Int,
)

/** Feature-gated UA metadata from the actual factory-created WebView. */
data class UserAgentMetadataReadback(
    val mobile: Boolean,
    val platform: String?,
    val model: String?,
    val platformVersion: String?,
    val architecture: String?,
    val bitness: Int,
)

/** Snapshot for I-1 observations. This is diagnostic only and never drives production navigation. */
data class TestHistorySnapshot(
    val url: String?,
    val currentIndex: Int,
    val historySize: Int,
    val canGoBack: Boolean,
    val progress: Int,
    val entryUrls: List<String>,
)

/** Synthetic callback probe results; real requests are covered separately by LocationRequestTest. */
data class LocationCallbackProbe(
    val origin: String?,
    val allow: Boolean?,
    val retain: Boolean?,
    val calls: Int,
    val events: Int,
)

data class MediaCallbackProbe(val denied: Boolean, val granted: Boolean, val events: Int)

data class PermissionCallbackProbe(val location: LocationCallbackProbe, val media: MediaCallbackProbe)

/**
 * WebView test hooks for the instrumented tests in `:app` (debug source set only; the P-10 check proves this
 * package is absent from `releaseLike`). The tests reach them through `DebugHooks`, never through an intent
 * (M-1). They exist so that no test code outside `:engine:webview` touches `android.webkit` (§3.3 rule 1).
 * Every function runs on the main thread.
 */
// The debug entry point groups the probes that must never be exposed by production builds.
@Suppress("TooManyFunctions")
class WebViewTestHooks @Inject constructor(
    private val owner: WebViewProcessOwner,
    private val factory: WebViewFactory,
    private val trace: NavigationTrace,
    private val bus: EngineEventBus,
    private val constructionCounter: WebViewConstructionCounter,
) {
    /** A fresh crash-loop window and recovery counter (T-3, T-4). */
    fun resetRecoveryState() = owner.resetRecoveryState()

    /** Clear and read I-1 callback diagnostics. Both run on the main thread. */
    fun clearNavigationTrace() = trace.clear()

    fun navigationTrace(): List<NavigationTraceEvent> = trace.snapshot()

    /** Number of WebViews constructed since this process started (never reset). */
    fun constructionCount(): Int = constructionCounter.count

    /** The identity of the live WebView (T-7: the same instance after a configuration change), or null. */
    fun liveWebViewId(): Int? = owner.liveWebView?.let(System::identityHashCode)

    /** Screen coordinates of the live page, for cursor-driven instrumented regression tests. */
    fun livePageBounds(): Rect? = owner.inputTargetView?.let { view ->
        if (!view.isAttachedToWindow || view.width <= 0 || view.height <= 0) return@let null
        val origin = IntArray(2)
        view.getLocationOnScreen(origin)
        Rect(origin[0], origin[1], origin[0] + view.width, origin[1] + view.height)
    }

    /** Probe-only focus ownership snapshot for fullscreen custom-view Back observations. */
    fun inputFocusState(): String {
        val target = owner.inputTargetView
        val webView = owner.liveWebView
        return "fullscreen=${owner.isFullscreen},target=${target?.javaClass?.name}," +
            "targetHasFocus=${target?.hasFocus()},webViewHasFocus=${webView?.hasFocus()}," +
            "pageHasFocus=${owner.pageHasFocus}"
    }

    private var testFullscreenHiddenCount = 0

    /** Debug-only custom-view exercise; the production browser still owns the display and Back path. */
    fun showTestFullscreenView() {
        val view = checkNotNull(owner.liveWebView)
        val chrome = checkNotNull(view.webChromeClient)
        chrome.onShowCustomView(
            View(view.context),
            object : WebChromeClient.CustomViewCallback {
                override fun onCustomViewHidden() {
                    testFullscreenHiddenCount += 1
                }
            },
        )
    }

    fun testFullscreenActive(): Boolean = owner.isFullscreen

    fun testFullscreenHiddenCallbacks(): Int = testFullscreenHiddenCount

    /** Transfer focus twice on one main-thread turn; no pre-draw can occur during this probe. */
    fun focusObserverSeesReturnWithoutDraw(): Boolean {
        val target = owner.inputTargetView
        val root = target?.parent as? ViewGroup
        return if (target == null || root == null) false else probeFocusObserver(target, root)
    }

    private fun probeFocusObserver(target: View, root: ViewGroup): Boolean {
        val other = View(target.context).apply { isFocusableInTouchMode = true }
        root.addView(other, ViewGroup.LayoutParams(1, 1))
        var updates = 0
        var observedTarget = false
        val observer = SurfaceObserver(target, update = {
            updates += 1
            observedTarget = target.hasFocus()
        })
        observer.start()
        return try {
            other.requestFocus()
            val afterLoss = updates
            target.requestFocus()
            val afterReturn = updates
            val notified = afterReturn > afterLoss && observedTarget && target.hasFocus()
            observer.stop()
            other.requestFocus()
            notified && updates == afterReturn
        } finally {
            observer.stop()
            root.removeView(other)
            target.requestFocus()
        }
    }

    /** Null means this WebView does not support the metadata override. */
    fun userAgentMetadata(): UserAgentMetadataReadback? =
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
            null
        } else {
            owner.liveWebView?.settings?.let { settings ->
                val metadata = WebSettingsCompat.getUserAgentMetadata(settings)
                UserAgentMetadataReadback(
                    metadata.isMobile,
                    metadata.platform,
                    metadata.model,
                    metadata.platformVersion,
                    metadata.architecture,
                    metadata.bitness,
                )
            }
        }

    /** The live view's actual Safe Browsing setting, or null if no WebView exists. */
    fun liveSafeBrowsingEnabled(): Boolean? = owner.liveWebView?.settings?.safeBrowsingEnabled

    /** The live WebView's `canGoBack()`, the value the app's Back uses (TECH_SPEC §3.5), or null without one. */
    fun canGoBack(): Boolean? = owner.liveWebView?.canGoBack()

    /** Main-thread snapshot of a pending load and its back-forward list (I-1). */
    fun historySnapshot(): TestHistorySnapshot? = owner.liveWebView?.let { view ->
        val history = view.copyBackForwardList()
        val entries = (0 until history.size).map { index -> history.getItemAtIndex(index).url }
        TestHistorySnapshot(view.url, history.currentIndex, history.size, view.canGoBack(), view.progress, entries)
    }

    /** Runs [script] in the live page; [onResult] gets the JSON result, or null without a live WebView. */
    fun evaluate(script: String, onResult: (String?) -> Unit) {
        val view = owner.liveWebView
        if (view == null) onResult(null) else view.evaluateJavascript(script) { result -> onResult(result) }
    }

    /** Invoke the installed clients and observe both denial flags and whether a stale view emits events. */
    fun probePermissionCallbacks(context: Context, useLive: Boolean): PermissionCallbackProbe {
        val view = if (useLive) {
            checkNotNull(owner.liveWebView)
        } else {
            checkNotNull(factory.create(context, ReadbackClient()) { it === owner.liveWebView })
        }
        val seen = mutableListOf<EngineEvent>()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        scope.launch(start = CoroutineStart.UNDISPATCHED) { bus.events.collect { seen.add(it) } }
        var origin: String? = null
        var allowed: Boolean? = null
        var retained: Boolean? = null
        var calls = 0
        val request = ProbePermissionRequest()
        view.webChromeClient!!.onGeolocationPermissionsShowPrompt("https://probe.example") { result, allow, retain ->
            origin = result
            allowed = allow
            retained = retain
            calls++
        }
        view.webChromeClient!!.onPermissionRequest(request)
        scope.cancel()
        if (!useLive) view.destroy()
        return PermissionCallbackProbe(
            location = LocationCallbackProbe(
                origin,
                allowed,
                retained,
                calls,
                seen.count { it is EngineEvent.LocationUnsupported },
            ),
            media = MediaCallbackProbe(
                request.denied,
                request.granted,
                seen.count { it == EngineEvent.MediaPermissionUnsupported },
            ),
        )
    }

    /** Read the layout defaults without using the owned WebView. */
    fun readDesktopSettings(context: Context): DesktopSettingsReadback {
        val view = checkNotNull(factory.create(context, ReadbackClient()) { it === owner.liveWebView })
        val settings = view.settings
        val result = DesktopSettingsReadback(
            defaultUserAgent = WebSettings.getDefaultUserAgent(context),
            appliedUserAgent = settings.userAgentString,
            wideViewport = settings.useWideViewPort,
            overviewMode = settings.loadWithOverviewMode,
            textZoom = settings.textZoom,
        )
        view.destroy()
        return result
    }

    /**
     * Creates a WebView through the factory, reads every §5.1 value that has a getter, and destroys it.
     * Geolocation and web-contents debugging have no getter; `SecurityDefaultsTest` covers them on the JVM.
     */
    // The file-URL getters are deprecated since API 30 but still report the value.
    @Suppress("DEPRECATION")
    fun readBackSecuritySettings(context: Context): SecurityReadback {
        val view = checkNotNull(factory.create(context, ReadbackClient()) { it === owner.liveWebView }) {
            "no WebView package"
        }
        val settings = view.settings
        val readback = SecurityReadback(
            javaScriptEnabled = settings.javaScriptEnabled,
            domStorageEnabled = settings.domStorageEnabled,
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

private class ProbePermissionRequest : PermissionRequest() {
    var denied = false
    var granted = false

    override fun getOrigin(): Uri = "https://probe.example".toUri()

    override fun getResources(): Array<String> = arrayOf(RESOURCE_VIDEO_CAPTURE)

    override fun grant(resources: Array<out String>?) {
        granted = true
    }

    override fun deny() {
        denied = true
    }
}
