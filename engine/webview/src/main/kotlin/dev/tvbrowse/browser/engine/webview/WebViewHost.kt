package dev.tvbrowse.browser.engine.webview

import android.app.Activity
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Where the one live WebView sits (X-2). The WebView's only parent is [container], created once per host
 * Activity. Compose shows the container, never the WebView itself, so a recomposition or a configuration change
 * never recreates or reparents the WebView (P-4). Main thread only; [WebViewProcessOwner] drives it.
 */
@Singleton
class WebViewHost @Inject constructor() {
    private var activity: Activity? = null
    private var container: FrameLayout? = null
    private var fullscreenView: View? = null
    private var fullscreenCallback: WebChromeClient.CustomViewCallback? = null
    internal var onTargetChanged: (() -> Unit)? = null

    val isFullscreen: Boolean get() = fullscreenView != null
    val pageHasFocus: Boolean get() = inputTargetView?.hasFocus() == true

    /** The custom view owns Chromium input while fullscreen; otherwise input belongs to the WebView. */
    val inputTargetView: View? get() = fullscreenView ?: webView

    /** The live WebView, or null before the first navigation, after a teardown or after the recovery limit. */
    var webView: WebView? = null
        private set

    /** The Activity context new WebViews are created with (never the application context, §3.4). */
    val context: Context? get() = activity

    fun attach(host: Activity) {
        activity = host
        container = FrameLayout(host)
    }

    fun isAttachedTo(host: Activity): Boolean = activity === host

    /** The Activity is gone: the WebView never outlives it (brief §4.1). */
    fun detach() {
        hideFullscreen(restoreFocus = false)
        webView?.let(::discard)
        container = null
        activity = null
    }

    /** The container for `AndroidView`. It leaves its previous Compose holder first, if it still has one. */
    fun container(): View {
        val view = checkNotNull(container) { "attach() must run in Activity.onCreate before the surface" }
        (view.parent as? ViewGroup)?.removeView(view)
        return view
    }

    fun install(view: WebView) {
        val fill = ViewGroup.LayoutParams.MATCH_PARENT
        checkNotNull(container) { "no host Activity" }.addView(view, FrameLayout.LayoutParams(fill, fill))
        webView = view
    }

    /** Teardown in the documented order: remove the view, stop loading, then destroy. */
    fun discard(view: WebView) {
        if (view === webView) {
            hideFullscreen(restoreFocus = false)
            webView = null
        }
        (view.parent as? ViewGroup)?.removeView(view)
        view.stopLoading()
        view.destroy()
    }

    /** The fullscreen view belongs to the same surface and remains below the browser's Compose layers. */
    fun showFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) {
        val parent = container
        if (parent == null) {
            callback.onCustomViewHidden()
            return
        }
        hideFullscreen(restoreFocus = false)
        (view.parent as? ViewGroup)?.removeView(view)
        fullscreenView = view
        fullscreenCallback = callback
        val fill = ViewGroup.LayoutParams.MATCH_PARENT
        parent.addView(view, FrameLayout.LayoutParams(fill, fill))
        view.isFocusableInTouchMode = true
        view.requestFocus()
        onTargetChanged?.invoke()
    }

    fun hideFullscreen(restoreFocus: Boolean = true) {
        val view = fullscreenView ?: return
        val callback = fullscreenCallback
        fullscreenView = null
        fullscreenCallback = null
        (view.parent as? ViewGroup)?.removeView(view)
        callback?.onCustomViewHidden()
        if (restoreFocus) webView?.let { focus(it) }
        onTargetChanged?.invoke()
    }

    fun focusFullscreen(): Boolean {
        val view = fullscreenView ?: return false
        view.requestFocus()
        return true
    }

    /** D-pad focus goes to the page once the container is laid out (posted, never a sleep). */
    fun focus(view: WebView, stillAllowed: () -> Boolean = { true }) {
        view.post {
            if (view === webView && view.isFocusable && stillAllowed()) view.requestFocus()
        }
    }
}
