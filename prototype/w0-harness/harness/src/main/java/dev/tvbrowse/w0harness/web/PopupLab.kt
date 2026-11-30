package dev.tvbrowse.w0harness.web

import android.os.Message
import android.os.SystemClock
import android.webkit.JavascriptInterface
import android.webkit.WebView
import dev.tvbrowse.w0harness.app.AppState
import dev.tvbrowse.w0harness.app.SettingsStore
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.util.jsonObject
import java.util.concurrent.ConcurrentHashMap

/** One popup at a time, imperative pool-owned views; no renderer/JS gesture trust. */
class PopupLab(private val pool: WebViewPool, private val settings: SettingsStore) {
    @Volatile var active = false
        private set
    var scenario = ""
        private set
    private var changingTabs = false
    /** A normal tab operation exits the lab before it can destroy its opener. */
    fun beforeTabChange() { if (active && !changingTabs) end() }
    fun beforeTabClose(): Boolean {
        val closesPopupTab = active && !changingTabs && popupTab != null
        beforeTabChange()
        return closesPopupTab
    }

    private fun <T> tabOperation(block: () -> T): T {
        val previous = changingTabs
        changingTabs = true
        return try { block() } finally { changingTabs = previous }
    }

    private var opener: WebView? = null
    private var extra: WebView? = null
    private var popupTab: Int? = null
    private var openerTab: Int? = null
    private var previousStandby: StandbyMode? = null
    private var pending: ((Boolean) -> Unit)? = null
    private var pendingTabContext: Context? = null
    @Volatile private var nextTarget: String? = null
    @Volatile var lastOkMs: Long = -1L
    private val contexts = ConcurrentHashMap<WebView, Context>()
    val extraCount: Int get() = if (extra == null) 0 else 1
    val extraView: WebView? get() = extra
    val displayed: WebView? get() = extra

    private class Context(val source: String, val age: Long) {
        val origins: MutableSet<String> = ConcurrentHashMap.newKeySet<String>().apply { PopupRules.origin(source)?.let { add(it) } }
        val seen: MutableSet<String> = ConcurrentHashMap.newKeySet()
        @Volatile var firstUrl: String? = null
    }

    /** Synchronous, data-only bridge for the seven bundled pages. It cannot open
     * a window or manufacture a native OK timestamp. Only local targets accepted.
     * Necessary because onCreateWindow supplies NO URL (policy 3 uses no transport).
     */
    inner class TargetBridge {
        @JavascriptInterface fun prepare(url: String): Boolean {
            if (!active || !PopupRules.isLocal(url)) return false
            nextTarget = url
            return true
        }
    }

    fun begin(name: String) {
        require(name in PopupRules.scenarios)
        end()
        active = true
        scenario = name
        opener = pool.currentWebView
        openerTab = pool.manager.activeTabId
        previousStandby = pool.manager.standbyMode
        opener?.apply {
            this.settings.setSupportMultipleWindows(true)
            this.settings.blockNetworkLoads = true
            this.settings.javaScriptCanOpenWindowsAutomatically = true
            addJavascriptInterface(TargetBridge(), "W0Lab")
        }
        lastOkMs = -1L
    }

    fun registerNewTab(view: WebView) {
        pendingTabContext?.let {
            view.settings.setSupportMultipleWindows(true)
            contexts[view] = it
        }
    }

    fun createWindow(view: WebView, userGesture: Boolean, message: Message): Boolean {
        val target = nextTarget
        nextTarget = null
        val age = if (lastOkMs < 0) -1L else SystemClock.elapsedRealtime() - lastOkMs
        val source = view.url
        var decision = PopupRules.decision(source, target, age)
        val policy = settings.popupPolicy()
        if (!active || view !== opener || extra != null || popupTab != null) decision = "block_nested_or_busy"
        log("POPUP_DECISION", target, age, decision, "webGesture" to userGesture)
        if (decision.startsWith("block")) return false
        val context = Context(source!!, age)
        if (policy == 3) {
            // No WebViewTransport and no throwaway URL-capture WebView.
            val open: (Boolean) -> Unit = { allow ->
                if (allow) {
                    context.origins.add(PopupRules.origin(target)!!)
                    pool.labMakeRoom()
                    pool.manager.standbyMode = StandbyMode.MRU
                    pendingTabContext = context
                    val tab = tabOperation { pool.openTab(target) }
                    pendingTabContext = null
                    popupTab = tab?.id
                    if (tab != null) log("POPUP_NEW_TAB", target, age, "transport_free", "tabId" to tab.id)
                }
            }
            if (decision == "confirm") prompt(target!!, open) else view.post { open(true) }
            return false
        }
        if (policy == 2) pool.labMakeRoom()
        if (pool.labLiveCount() >= PopupRules.cap(policy)) {
            log("POPUP_DECISION", target, age, "block_capacity")
            return false
        }
        val popup = pool.labCreateView()
        extra = popup
        contexts[popup] = context
        pool.labShow(popup)
        log("POPUP_WEBVIEW_CREATED", target, age, "transport", "cap" to PopupRules.cap(policy))
        val transport = message.obj as? WebView.WebViewTransport ?: run { closeWindow(popup); return false }
        transport.webView = popup
        message.sendToTarget()
        return true
    }

    /** Also called by interception: initial popup loads need not call shouldOverride. */
    fun guard(view: WebView, url: String): Boolean {
        val context = contexts[view] ?: return false
        if (url == "about:blank") return false
        synchronized(context) {
            if (context.firstUrl == null) {
                context.firstUrl = url
                log("POPUP_FIRST_URL", url, context.age, "observed")
            }
        }
        if (!PopupRules.isLocal(url)) {
            log("POPUP_NAVIGATION", url, context.age, "block_nonlocal")
            return true
        }
        val origin = PopupRules.origin(url)!!
        if (origin !in context.origins) {
            if (context.seen.add(url)) {
                log("POPUP_NAVIGATION", url, context.age, "confirm_cross_origin")
                view.post {
                    prompt(url) { allow ->
                        if (allow && contexts.containsKey(view)) {
                            context.origins.add(origin)
                            AppState.requestedUrl = url
                            view.loadUrl(url)
                        } else if (!allow) closeWindow(view)
                    }
                }
            }
            return true
        }
        return false
    }

    private fun prompt(url: String, action: (Boolean) -> Unit) {
        if (!active || pending != null) return
        pending = action
        AppState.popupPrompt = url
        log("POPUP_CONFIRM_OFFERED", url, -1, "confirm")
    }

    fun confirm(allow: Boolean) {
        val action = pending ?: return
        val url = AppState.popupPrompt
        pending = null
        AppState.popupPrompt = null
        log("POPUP_CONFIRM_RESULT", url, -1, if (allow) "allow" else "block")
        action(allow)
    }

    fun pageFinished(view: WebView, url: String) {
        if (!active) return
        if (view === opener && url == PopupRules.BASE + "$scenario.html") {
            view.requestFocus()
            view.evaluateJavascript("document.getElementById('go').focus()", null)
            log("LAB_PAGE_READY", url, -1, "ready")
        }
        contexts[view]?.let { context ->
            if (PopupRules.origin(url) in context.origins && PopupRules.isLocal(url)) {
                log("POPUP_PAGE_FINISHED", url, context.age, "loaded")
            }
        }
    }

    fun console(source: String, message: String) {
        if (!active || !PopupRules.isLocal(source)) return
        if (message in listOf("W0_OPENER_ROUNDTRIP", "W0_CHILD_OPENER_ABSENT")) {
            log(if (message == "W0_OPENER_ROUNDTRIP") "POPUP_OPENER_ROUNDTRIP" else "POPUP_OPENER_UNAVAILABLE",
                source, -1, "observed_in_page")
        }
    }

    fun closeWindow(view: WebView?): Boolean {
        if (view != null && view !== extra && !contexts.containsKey(view)) return false
        if (extra == null && popupTab == null && pending == null) return false
        pending = null
        AppState.popupPrompt = null
        extra?.let {
            contexts.remove(it)
            pool.labDestroyView(it)
        }
        extra = null
        val closingTab = popupTab
        popupTab = null
        if (closingTab != null) tabOperation {
            pool.closeActiveTab()
            contexts.clear()
            openerTab?.let { pool.switchTo(it, "popup_close") }
        }
        opener?.let { pool.labShow(it) }
        log("POPUP_CLOSED", null, -1, "closed")
        return true
    }

    fun end() {
        closeWindow(null)
        contexts.clear()
        opener?.removeJavascriptInterface("W0Lab")
        opener?.settings?.javaScriptCanOpenWindowsAutomatically = false
        opener?.settings?.setSupportMultipleWindows(false)
        previousStandby?.let { pool.manager.standbyMode = it }
        active = false
        opener = null
        nextTarget = null
        pendingTabContext = null
        previousStandby = null
        AppState.popupPrompt = null
    }

    private fun log(event: String, url: String?, age: Long, decision: String, vararg more: Pair<String, Any?>) {
        SessionLog.log(event, jsonObject(listOf(
            "scenario" to scenario, "policy" to settings.popupPolicy(), "liveInstances" to pool.labLiveCount(),
            "url" to url,
            "firstUrl" to contexts.values.firstOrNull()?.firstUrl,
            "gestureAgeMs" to (if (age >= 0 || lastOkMs < 0) age else SystemClock.elapsedRealtime() - lastOkMs),
            "decision" to decision,
        ) + more))
    }
}
