package dev.tvbrowse.w0harness.web

import android.annotation.SuppressLint
import android.app.Activity
import android.os.BadParcelableException
import android.os.Bundle
import android.os.Message
import android.os.Parcel
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.SslErrorHandler
import android.net.http.SslError
import android.widget.FrameLayout
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger
import dev.tvbrowse.w0harness.lab.CursorLab
import dev.tvbrowse.w0harness.lab.TestBlocklist
import dev.tvbrowse.w0harness.lab.ServiceWorkerProbe
import dev.tvbrowse.w0harness.BuildConfig
import dev.tvbrowse.w0harness.app.AppState
import dev.tvbrowse.w0harness.app.Screen
import dev.tvbrowse.w0harness.app.SettingsStore
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.util.jsonObject

/**
 * Imperative WebView host (brief §3 / AA §1.2) and the M2 tab pool (§5.3).
 *
 * The Compose tree sees exactly one plain [FrameLayout] (via a single
 * AndroidView). WebViews are created, attached, detached and destroyed here —
 * never inside a composable factory.
 *
 * M2: at most 2 live WebViews (active + standby per the T-05 standby mode),
 * up to 10 tabs whose stored state is the app-owned URL stack ([TabManager]).
 * Stored tabs are rebuilt on switch; the evicted live instance follows the
 * AA §6.3 destroy sequence. Renderer exits are recovered from stored state
 * under a crash-loop guard (§5.4). Fullscreen views go to a host-provided
 * container OUTSIDE the Compose tree (AA D-gap-09). A local asset origin
 * (appassets.androidplatform.net) serves the bundled M2 test pages — no
 * network (brief §1.5).
 */
class WebViewPool(private val activity: Activity, private val settings: SettingsStore) {
    private val timers = (activity.application as dev.tvbrowse.w0harness.HarnessApplication).webViewTimers
    private val p1Session = (activity.application as dev.tvbrowse.w0harness.HarnessApplication).p1Session
    private val timerActivity = System.identityHashCode(activity)


    /** The single container exposed to Compose. Outlives screen navigation. */
    val hostContainer: FrameLayout = FrameLayout(activity)

    /** Fullscreen (custom view) host, implemented by the activity (§5.2 M2 part). */
    interface FullscreenHost {
        /** Attaches the custom view to the full-window overlay container. */
        fun enterFullscreen(owner: WebView, view: View, callback: WebChromeClient.CustomViewCallback)

        /** Hides the overlay when it is showing; returns whether it was. */
        fun exitFullscreen(): Boolean
    }

    var fullscreenHost: FullscreenHost? = null
    var restoreHudFocus: (() -> Unit)? = null

    val manager: TabManager = TabManager().apply {
        standbyMode = StandbyMode.fromId(settings.standbyMode()) ?: StandbyMode.PREWARM
    }

    private val persistence = TabPersistence(activity)
    private val crashGuard = CrashLoopGuard(windowMs = settings.crashGuardWindowSeconds() * 1000L)

    /** tabId -> live WebView. Insertion-order map; only the active one is attached. */
    private val live = LinkedHashMap<Int, WebView>()

    /** In-memory saveState Bundles of evicted tabs (brief §5.3 "if needed"). */
    private val savedBundles = HashMap<Int, Bundle>()
    private val pendingHomeRoots = HashMap<WebView, String>()

    /** Maps live instances to their tab id (renderer callbacks only see the view). */
    private val viewToTab = HashMap<WebView, Int>()

    /** Blank prewarm WebView (standby mode a); not attached, not a tab. */
    private var prewarm: WebView? = null

    /** Switch-latency measurement (§5.3): request -> first visual state / page finished. */
    private var switchStartedElapsedMs: Long? = null
    private var switchPendingTabId: Int? = null
    private var switchRestoredVia: String? = null

    private val assetLoader: WebViewAssetLoader = WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(activity))
        .build()

    private val secondAssetLoader = WebViewAssetLoader.Builder()
        .setDomain(PopupRules.SECONDARY)
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(activity)).build()
    val blocklist = TestBlocklist(activity.assets.open("test-blocklist.txt").bufferedReader().use { it.readText() }).apply {
        enabled = settings.testBlocklistEnabled()
    }
    val swProbe: ServiceWorkerProbe = ServiceWorkerProbe(blocklist, assetLoader) { url -> openM3bPage(url); activeWebView }
    val loadDiagnostics: LoadDiagnostics = LoadDiagnostics { activeWebView }
    val cursorLab = CursorLab(activity, settings) { currentWebView }
    val browserContainer = FrameLayout(activity).apply {
        addView(hostContainer, FrameLayout.LayoutParams(-1, -1))
        addView(cursorLab.overlay, FrameLayout.LayoutParams(-1, -1))
    }

    fun setTestBlocklist(value: Boolean) {
        blocklist.enabled = value; settings.setTestBlocklistEnabled(value)
        SessionLog.log("TEST_BLOCKLIST_SET", jsonObject("enabled" to value, "hosts" to blocklist.hosts.toList(), "count" to blocklist.hosts.size))
    }
    fun blocklistSnapshot() {
        SessionLog.log("TEST_BLOCKLIST_STATE", jsonObject("enabled" to blocklist.enabled, "count" to blocklist.hosts.size,
            "hosts" to blocklist.hosts.toList(), "mainBlocked" to swProbe.mainBlocked.get(),
            "cursorEnabled" to cursorLab.enabled, "cursorMode" to cursorLab.mode, "swApiTouched" to swProbe.apiTouched))
    }
    fun openM3bPage(url: String) {
        if (!PopupRules.isLocal(url) || swProbe.deferNavigation()) return
        popupLab.end(); offlineLab = true
        AppState.pendingUrl = null
        if (activeWebView == null) {
            if (openTab(url) == null) return
        } else {
            activeWebView?.settings?.blockNetworkLoads = true
            loadUrl(url)
        }
        AppState.screen = Screen.Browser; AppState.hudVisible = false
    }
    fun openCursorLab() {
        if (swProbe.deferNavigation()) return
        openM3bPage(LOCAL_ASSET_BASE + "m3b/cursor.html")
        cursorLab.setEnabled(true)
        cursorLab.setPageVisible(true)
        cursorLab.overlay.post { cursorLab.center() }
    }

    val popupLab = PopupLab(this, settings)
    @Volatile private var offlineLab = false
    private val nonLocalRequests = AtomicInteger(0)
    private val totalNonLocalRequests = AtomicInteger(0)

    internal fun labLiveCount(): Int = live.size + (if (prewarm != null) 1 else 0) + popupLab.extraCount
    internal fun labCreateView(): WebView = WebView(activity).also {
        timers.created(it, "labCreateView")
        configure(it)
        it.settings.setSupportMultipleWindows(true)
    }
    internal fun labDestroyView(view: WebView) {
        detach(view)
        view.stopLoading()
        runCatching { view.clearHistory() }
        timers.destroyed(view)
        view.destroy()
    }
    internal fun labShow(view: WebView) {
        hostContainer.removeAllViews()
        attach(view)
        AppState.liveWebViewCount = labLiveCount()
    }
    internal fun labMakeRoom() {
        destroyPrewarm("popup_policy")
        live.keys.filter { it != manager.activeTabId }.toList().forEach {
            destroyTabInstance(it, "popup_policy", true)
        }
    }

    fun openPopupScenario(name: String) {
        if (swProbe.deferNavigation()) return
        if (name !in PopupRules.scenarios) {
            SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("reason" to "unknown_popup_scenario", "value" to name))
            return
        }
        popupLab.end()
        offlineLab = true
        if (activeWebView == null) {
            // A local-only tab, never restore an old external URL for the lab.
            openTab(PopupRules.BASE + "$name.html")
        }
        activeWebView?.settings?.blockNetworkLoads = true
        popupLab.begin(name)
        AppState.pendingUrl = null
        AppState.screen = Screen.Browser
        AppState.hudVisible = false
        loadUrl(PopupRules.BASE + "$name.html")
    }

    fun setPopupPolicy(policy: Int) {
        if (policy !in 1..3) {
            SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("reason" to "popup_policy_needs_1_2_3"))
            return
        }
        popupLab.closeWindow(null)
        settings.setPopupPolicy(policy)
        SessionLog.log("POPUP_POLICY_SET", jsonObject("policy" to policy))
    }

    fun setSafeBrowsing(enabled: Boolean) {
        val before = settings.safeBrowsingEnabled()
        settings.setSafeBrowsingEnabled(enabled)
        val views = live.values.toList() + listOfNotNull(prewarm, popupLab.extraView)
        views.forEach { applySafeBrowsing(it) }
        SessionLog.log("SAFE_BROWSING_TOGGLED", jsonObject("before" to before, "requested" to enabled,
            "appliedViews" to views.size, "flavor" to BuildConfig.FLAVOR))
    }

    fun airplaneTest() {
        if (swProbe.deferNavigation()) return
        popupLab.end()
        destroyAllLive("airplane_test")
        offlineLab = true
        nonLocalRequests.set(0)
        AppState.pendingUrl = null
        openTab(PopupRules.BASE + "airplane.html")
        AppState.screen = Screen.Browser
        AppState.hudVisible = false
    }

    fun networkSnapshot() {
        val count = nonLocalRequests.get()
        SessionLog.log("NETWORK_SNAPSHOT", jsonObject("nonLocalRequests" to count,
            "totalNonLocalRequests" to totalNonLocalRequests.get(), "offlineLab" to offlineLab,
            "flavor" to BuildConfig.FLAVOR, "scope" to "WebView_shouldInterceptRequest_not_OS_traffic"))
        AppState.actionResult = "WebView non-local requests: $count (not an OS packet capture)"
    }

    val activeWebView: WebView?
        get() = manager.activeTabId?.let { live[it] }

    val currentWebView: WebView?
        get() = popupLab.displayed ?: activeWebView

    // ---------------------------------------------------------------- creation

    /**
     * Makes sure the active tab has a live WebView and is attached (T-17 guard
     * kept from M1). Returns false when the WebView provider is unavailable.
     */
    fun ensureCreated(): Boolean {
        AppState.webViewError = null
        if (manager.activeTab() == null) manager.openTab(null)
        val tabId = manager.activeTabId ?: return false
        val created = rebuildTab(tabId, reason = "ensure_created") != null
        ensurePrewarm()
        updateHudCounts()
        return created
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(tabId: Int): WebView? {
        val provider = runCatching { WebViewCompat.getCurrentWebViewPackage(activity) }.getOrNull()
        if (provider == null) {
            SessionLog.log("WEBVIEW_PROVIDER_NULL", jsonObject("hint" to "getCurrentWebViewPackage returned null"))
        }
        val start = SystemClock.uptimeMillis()
        val created: WebView = try {
            WebView(activity)
        } catch (t: Throwable) {
            val msg = "WebView unavailable: ${t.javaClass.simpleName}: ${t.message ?: ""}"
            AppState.webViewError = msg
            SessionLog.log(
                "WEBVIEW_UNAVAILABLE",
                jsonObject(
                    "errorClass" to t.javaClass.name,
                    "message" to (t.message ?: ""),
                    "providerPackage" to provider?.packageName,
                ),
            )
            return null
        }
        val durationMs = SystemClock.uptimeMillis() - start
        val isFirst = AppState.firstWebViewConstructorMs == null
        if (isFirst) AppState.firstWebViewConstructorMs = durationMs
        timers.created(created, "createWebView")
        configure(created)
        popupLab.registerNewTab(created)
        live[tabId] = created
        viewToTab[created] = tabId
        SessionLog.log(
            "WEBVIEW_CREATED",
            jsonObject(
                "tabId" to tabId,
                "constructorDurationMs" to durationMs,
                "isFirstConstructor" to isFirst,
                "providerPackage" to provider?.packageName,
                "providerVersion" to provider?.versionName,
                "liveInstances" to live.size,
            ),
        )
        return created
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure(wv: WebView) {
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        // Preserve pre-M3a same-view target=_blank/window.open outside the lab.
        wv.settings.setSupportMultipleWindows(false)
        wv.settings.blockNetworkLoads = offlineLab
        if (settings.desktopUserAgent()) {
            wv.settings.userAgentString = DESKTOP_USER_AGENT
        }
        applySafeBrowsing(wv)
        wv.setOnFocusChangeListener { _, hasFocus ->
            SessionLog.log(
                "WEBVIEW_FOCUS",
                jsonObject(
                    "state" to if (hasFocus) "gained" else "lost",
                    "hasFocus" to hasFocus,
                    "tabId" to viewToTab[wv],
                ),
            )
        }
        wv.webViewClient = HarnessWebViewClient()
        wv.webChromeClient = HarnessChromeClient(wv)
    }

    /** Blank, detached, warm WebView for standby mode (a); never attached. */
    private fun ensurePrewarm() {
        if (popupLab.extraCount > 0) return
        if (manager.standbyMode != StandbyMode.PREWARM || prewarm != null) return
        if (live.size >= TabManager.MAX_LIVE) return
        val start = SystemClock.uptimeMillis()
        val wv = runCatching {
            @SuppressLint("SetJavaScriptEnabled")
            WebView(activity).apply {
                timers.created(this, "ensurePrewarm")
                configure(this)
            }
        }.getOrNull() ?: return
        prewarm = wv
        SessionLog.log(
            "WEBVIEW_PREWARM_CREATED",
            jsonObject(
                "constructorDurationMs" to (SystemClock.uptimeMillis() - start),
                "standbyMode" to manager.standbyMode.id,
                "liveInstancesIncludingPrewarm" to (live.size + 1),
            ),
        )
        updateHudCounts()
    }

    private fun destroyPrewarm(reason: String) {
        prewarm?.let { wv ->
            SessionLog.log("WEBVIEW_PREWARM_DESTROY", jsonObject("reason" to reason))
            timers.destroyed(wv)
            runCatching { wv.destroy() }
        }
        prewarm = null
        updateHudCounts()
    }

    /**
     * Per-WebView Safe Browsing (§3.1): default off, runtime toggle. Always logs
     * state before and after; in the `alt` flavor the readback shows whether
     * runtime enabling took effect at all (manifest opt-out, T-15).
     */
    fun applySafeBrowsing(wv: WebView) {
        val requested = settings.safeBrowsingEnabled()
        val featureSupported = WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)
        val before = runCatching { WebSettingsCompat.getSafeBrowsingEnabled(wv.settings) }.getOrNull()
        var readback: Boolean? = null
        if (featureSupported) {
            runCatching {
                WebSettingsCompat.setSafeBrowsingEnabled(wv.settings, requested)
                readback = WebSettingsCompat.getSafeBrowsingEnabled(wv.settings)
            }
        }
        SessionLog.log(
            "SAFE_BROWSING_APPLIED",
            jsonObject(
                "requested" to requested,
                "before" to before,
                "afterReadback" to readback,
                "featureSupported" to featureSupported,
                "runtimeEnableEffective" to (if (requested) readback else null),
                "flavor" to BuildConfig.FLAVOR,
            ),
        )
    }

    // ---------------------------------------------------------------- attach / evict / destroy

    private fun attach(wv: WebView) {
        if (wv.parent == null) {
            hostContainer.addView(
                wv,
                FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT),
            )
        }
        if (!AppState.hudVisible) {
            wv.requestFocus()
        }
    }

    private fun detach(wv: WebView) {
        (wv.parent as? ViewGroup)?.removeView(wv)
    }

    /**
     * Records scroll + (optionally) a saveState Bundle, then destroys a live
     * instance with the AA §6.3 sequence: remove from parent -> stopLoading ->
     * saveState -> clearHistory -> destroy.
     */
    private fun destroyTabInstance(tabId: Int, reason: String, keepRestoreBundle: Boolean) {
        val wv = live.remove(tabId) ?: return
        loadDiagnostics.destroyed(wv)
        pendingHomeRoots.remove(wv)
        swProbe.onViewDestroyed(wv)
        viewToTab.remove(wv)
        manager.updateTab(tabId) { it.copy(scrollY = wv.scrollY) }
        detach(wv)
        wv.stopLoading()
        if (keepRestoreBundle) {
            runCatching {
                val bundle = Bundle()
                if (wv.saveState(bundle) != null) savedBundles[tabId] = bundle
            }.onFailure { t ->
                SessionLog.log(
                    "SAVE_STATE_FAILED",
                    jsonObject("tabId" to tabId, "errorClass" to t.javaClass.name, "message" to (t.message ?: "")),
                )
            }
            savedBundles[tabId]?.let { bundle ->
                // N2 (T-24): the Parcel.marshall size probe can itself hit the
                // binder limit (TransactionTooLargeException) on a huge
                // saveState bundle — that is logged, never fatal. An uncaught
                // TTLE elsewhere would surface as PREVIOUS_SESSION_DIED on the
                // next launch (see README §6).
                runCatching {
                    SessionLog.log("SAVE_STATE_STORED", jsonObject("tabId" to tabId, "approxBytes" to bundleApproxBytes(bundle)))
                }.onFailure { t ->
                    SessionLog.log(
                        "SAVE_STATE_FAILED",
                        jsonObject("tabId" to tabId, "errorClass" to t.javaClass.name, "stage" to "size_logging"),
                    )
                }
            }
        }
        runCatching { wv.clearHistory() }
        timers.destroyed(wv)
        runCatching { wv.destroy() }
        SessionLog.log(
            "WEBVIEW_DESTROY",
            jsonObject("tabId" to tabId, "reason" to reason, "liveInstances" to live.size),
        )
        updateHudCounts()
    }

    /**
     * Destroys every live instance (activity teardown, renderer recovery). With
     * [keepRestoreBundle] the instances are still usable for a later rebuild.
     */
    fun destroyAllLive(reason: String, keepRestoreBundle: Boolean = false) {
        swProbe.abandon()
        cursorLab.setPageVisible(false)
        popupLab.end()
        for (tabId in live.keys.toList()) destroyTabInstance(tabId, reason, keepRestoreBundle)
        if (!keepRestoreBundle) destroyPrewarm(reason)
    }

    /** Kept for the activity teardown path (M1 name). */
    fun destroyAll(reason: String) {
        loadDiagnostics.shutdown()
        destroyAllLive(reason, keepRestoreBundle = false)
    }

    /** Enforces the live set: evicts live tabs the standby mode does not allow. */
    private fun evictToLiveSet(reason: String) {
        val allowed = manager.liveTabIds()
        for (tabId in manager.evictionCandidates(live.keys)) {
            if (tabId !in allowed) destroyTabInstance(tabId, reason, keepRestoreBundle = true)
        }
        if (manager.standbyMode == StandbyMode.PREWARM) ensurePrewarm() else destroyPrewarm(reason)
    }

    // ---------------------------------------------------------------- tabs (§5.3)

    /**
     * Creates/attaches the live WebView of [tabId]: reuse the live instance,
     * else restore a saveState Bundle, else load the stored URL. Returns the
     * live WebView or null when creation failed (T-17).
     */
    private fun rebuildTab(tabId: Int, reason: String): WebView? {
        val tab = manager.tab(tabId) ?: return null
        AppState.currentUrl = tab.currentUrl
        AppState.requestedUrl = tab.currentUrl
        // A normal tab action may leave the lab without calling loadUrl (e.g.
        // new tab or restoring another tab). Do not leak its network lockout.
        if (!popupLab.active && tab.currentUrl != null && !PopupRules.isLocal(tab.currentUrl)) leaveOfflineLab()
        if (live.containsKey(tabId)) {
            val wv = live[tabId]!!
            attach(wv)
            AppState.requestedUrl = null // already-live tab: its actual current URL is known
            AppState.currentUrl = wv.url ?: tab.currentUrl
            SessionLog.log("TAB_ATTACHED", jsonObject("tabId" to tabId, "via" to "already_live", "reason" to reason))
            return wv
        }
        val wv = createWebView(tabId) ?: return null
        var restoredVia = "url_stack"
        val bundle = savedBundles.remove(tabId)
        if (bundle != null && runCatching { wv.restoreState(bundle) }.getOrNull() != null) {
            restoredVia = "savestate_bundle"
        }
        attach(wv)
        val target = tab.currentUrl
        if (restoredVia == "url_stack" && target != null) wv.loadUrl(target)
        else if (restoredVia == "savestate_bundle") {
            AppState.currentUrl = wv.url ?: target
            AppState.requestedUrl = null
        }
        SessionLog.log(
            "TAB_RESTORED",
            jsonObject(
                "tabId" to tabId,
                "via" to restoredVia,
                "url" to target,
                "scrollY" to tab.scrollY,
                "reason" to reason,
                "liveInstances" to live.size,
            ),
        )
        updateHudCounts()
        return wv
    }

    /** Opens a new tab (optionally with a first URL) and switches to it. */
    fun openTab(url: String?): TabState? {
        if (swProbe.deferNavigation()) return null
        popupLab.beforeTabChange()
        val tab = manager.openTab(url)
        if (tab == null) {
            SessionLog.log("TAB_OPEN_DENIED", jsonObject("reason" to "tab cap reached", "tabs" to manager.tabCount))
            return null
        }
        SessionLog.log("TAB_OPENED", jsonObject("tabId" to tab.id, "url" to url, "tabs" to manager.tabCount))
        evictToLiveSet("tab_opened")
        detachInactive()
        switchPendingTabId = tab.id
        switchRestoredVia = null
        switchStartedElapsedMs = SystemClock.elapsedRealtime()
        rebuildTab(tab.id, reason = "tab_opened")
        persistTabState("tab_opened")
        return tab
    }

    fun closeActiveTab() {
        if (swProbe.deferNavigation()) return
        if (popupLab.beforeTabClose()) return
        val id = manager.activeTabId ?: return
        destroyTabInstance(id, reason = "tab_closed", keepRestoreBundle = false)
        savedBundles.remove(id)
        manager.closeTab(id)
        SessionLog.log("TAB_CLOSED", jsonObject("tabId" to id, "tabs" to manager.tabCount))
        manager.activeTabId?.let { rebuildTab(it, reason = "after_close") } ?: run {
            AppState.requestedUrl = null
            AppState.currentUrl = null
        }
        persistTabState("tab_closed")
    }

    /**
     * Switches the active tab (P3/T-05): records the switch request, evicts per
     * the standby mode, rebuilds the target and logs the switch latency once
     * the first visual state callback or page finish arrives.
     */
    fun switchTo(tabId: Int, trigger: String): Boolean {
        if (swProbe.deferNavigation()) return false
        loadDiagnostics.clearUi("tab_switch")
        popupLab.beforeTabChange()
        if (!manager.switchTo(tabId)) return false
        SessionLog.log(
            "TAB_SWITCH",
            jsonObject("tabId" to tabId, "trigger" to trigger, "standbyMode" to manager.standbyMode.id, "tabs" to manager.tabCount),
        )
        detachInactive()
        evictToLiveSet("tab_switch")
        switchPendingTabId = tabId
        switchRestoredVia = null
        switchStartedElapsedMs = SystemClock.elapsedRealtime()
        val wv = rebuildTab(tabId, reason = "tab_switch") ?: return true
        if (switchRestoredVia == null) switchRestoredVia = "existing_instance"
        if (switchStartedElapsedMs == null) switchStartedElapsedMs = SystemClock.elapsedRealtime()
        // Live instance: the visual state callback completes the latency measurement.
        runCatching {
            wv.postVisualStateCallback(
                0,
                object : WebView.VisualStateCallback() {
                    override fun onComplete(requestId: Long) {
                        completeSwitchLatency(tabId, via = "visual_state")
                        wv.post { wv.scrollTo(0, manager.tab(tabId)?.scrollY ?: 0) }
                    }
                },
            )
        }
        // Some pages never produce a new frame (already at rest): bounded fallback.
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (switchPendingTabId == tabId) completeSwitchLatency(tabId, via = "timeout_fallback")
        }, 3000)
        persistTabState("tab_switch")
        return true
    }

    private fun detachInactive() {
        val activeId = manager.activeTabId
        for ((tabId, wv) in live) {
            if (tabId != activeId && wv.parent != null) {
                manager.updateTab(tabId) { it.copy(scrollY = wv.scrollY) }
                detach(wv)
                SessionLog.log("TAB_DETACHED_TO_STANDBY", jsonObject("tabId" to tabId))
            }
        }
    }

    private fun completeSwitchLatency(tabId: Int, via: String) {
        if (switchPendingTabId != tabId) return
        val started = switchStartedElapsedMs
        switchPendingTabId = null
        switchStartedElapsedMs = null
        SessionLog.log(
            "TAB_SWITCH_COMPLETE",
            jsonObject(
                "tabId" to tabId,
                "latencyMs" to (started?.let { SystemClock.elapsedRealtime() - it } ?: -1L),
                "completedBy" to via,
                "restoredVia" to (switchRestoredVia ?: "unknown"),
            ),
        )
        switchRestoredVia = null
    }

    private fun updateHudCounts() {
        AppState.tabCount = manager.tabCount
        AppState.liveWebViewCount = labLiveCount()
    }

    /** Applies a new standby mode (T-05); evicts/prewarms accordingly. */
    fun setStandbyMode(mode: StandbyMode, trigger: String) {
        manager.standbyMode = mode
        SessionLog.log("STANDBY_MODE_SET", jsonObject("mode" to mode.id, "trigger" to trigger))
        evictToLiveSet("standby_mode_${mode.id}")
        updateHudCounts()
        persistTabState("standby_mode")
    }

    // ---------------------------------------------------------------- navigation

    private fun leaveOfflineLab() {
        if (!offlineLab) return
        offlineLab = false
        live.values.forEach { it.settings.blockNetworkLoads = false }
        prewarm?.settings?.blockNetworkLoads = false
    }

    fun loadUrl(url: String, fromHome: Boolean = false) {
        if (swProbe.deferNavigation()) return
        if (!PopupRules.isLocal(url) && offlineLab) {
            popupLab.end()
            leaveOfflineLab()
        }
        val wv = activeWebView ?: run {
            SessionLog.log("LOAD_URL_SKIPPED", jsonObject("url" to url, "reason" to "no live WebView"))
            return
        }
        if (fromHome) {
            loadDiagnostics.homeRequested(wv, url)
            wv.stopLoading()
            pendingHomeRoots[wv] = url
        } else {
            loadDiagnostics.clearUi("navigation")
            pendingHomeRoots.remove(wv)
        }
        AppState.requestedUrl = url
        SessionLog.log("LOAD_URL", jsonObject("url" to url, "fromHome" to fromHome))
        wv.loadUrl(url)
    }

    fun retryPageError() {
        val error = AppState.pageError ?: return
        loadUrl(error.url, fromHome = error.fromHome)
    }
    fun errorHome() {
        loadDiagnostics.clearUi("home_button")
        AppState.screen = Screen.Home
    }
    fun openP1Video(local: Boolean = false) {
        if (swProbe.deferNavigation()) return
        loadDiagnostics.clearUi("video_lab")
        popupLab.end()
        if (!local) leaveOfflineLab() // network wrapper fetches only on Play.
        ensureCreated()
        AppState.pendingUrl = null
        loadUrl(LOCAL_ASSET_BASE + if (local) "m27/video-local.html" else "m2-video.html")
        AppState.screen = Screen.Browser
    }

    fun openP1SleepWakeTrials(variant: String) {
        if (swProbe.deferNavigation()) return
        AppState.hudVisible = true
        p1Session.arm(variant = variant, cursorOn = cursorLab.enabled)
        openP1Video(local = true)
    }

    /** Reset only the explicitly requested Home load, never a restore/tab/lab
     * navigation. originalUrl follows server redirects; current url rejects stale
     * finish callbacks. Commit-visible handles links clicked before page finish. */
    private fun commitHomeRoot(view: WebView, url: String) {
        val requested = pendingHomeRoots[view] ?: return
        if (!HomeNavigationRules.sameLoad(requested, view.originalUrl ?: url) || view.url != url) return
        val tabId = viewToTab[view] ?: return
        pendingHomeRoots.remove(view)
        view.clearHistory()
        savedBundles.remove(tabId)
        manager.updateTab(tabId) { it.homeRoot(url) }
        SessionLog.log("HOME_NAV_ROOT", jsonObject("tabId" to tabId, "url" to url,
            "stackSize" to manager.tab(tabId)?.urlStack?.size, "index" to manager.tab(tabId)?.index))
        persistTabState("home_nav_root")
    }

    /** HUD Forward: app-owned stack first (§5.5), WebView history as transport. */
    fun goForward() {
        if (swProbe.deferNavigation()) return
        val tabId = manager.activeTabId ?: return
        val expected = manager.forward(tabId)?.currentUrl
        val wv = live[tabId] ?: return
        loadDiagnostics.clearUi("forward")
        pendingHomeRoots.remove(wv)
        if (expected != null) {
            AppState.requestedUrl = expected
            logStackNav(tabId, expected, wv)
            if (wv.canGoForward()) wv.goForward() else wv.loadUrl(expected)
        } else if (wv.canGoForward()) {
            SessionLog.log("WEB_GO_FORWARD", jsonObject("tabId" to tabId, "stack" to "exhausted"))
            AppState.requestedUrl = wv.copyBackForwardList().let { it.getItemAtIndex(it.currentIndex + 1)?.url }
            wv.goForward()
        }
    }

    fun reload() {
        if (swProbe.deferNavigation()) return
        val wv = activeWebView ?: return
        loadDiagnostics.clearUi("reload")
        pendingHomeRoots.remove(wv)
        SessionLog.log("WEB_RELOAD", jsonObject("url" to (AppState.currentUrl ?: "")))
        AppState.requestedUrl = wv.url ?: AppState.currentUrl
        wv.reload()
    }

    /** HUD Back button: same app-owned walk as the Back key. */
    fun goBack() {
        handleBack(trigger = "hud_button")
    }

    /**
     * System/HUD back inside the browser. Walks the app-owned URL stack (§5.5)
     * and logs where the WebView's own history diverges from it. Returns true
     * when the WebView consumed the step.
     */
    fun handleBack(trigger: String = "back_key"): Boolean {
        if (swProbe.deferNavigation()) return true
        if (popupLab.closeWindow(null)) return true
        val tabId = manager.activeTabId ?: return false
        val wv = live[tabId] ?: return false
        loadDiagnostics.clearUi("back")
        pendingHomeRoots.remove(wv)
        val expected = manager.back(tabId)?.currentUrl
        if (expected != null) {
            AppState.requestedUrl = expected
            logStackNav(tabId, expected, wv)
            if (wv.canGoBack()) {
                wv.goBack()
            } else {
                // WebView history is empty (restored tab): load the stack target directly.
                wv.loadUrl(expected)
            }
            return true
        }
        // Stack exhausted: fall back to the WebView's own history if it still has entries
        // (e.g. redirects pushed web history the stack collapsed).
        if (wv.canGoBack()) {
            AppState.requestedUrl = wv.copyBackForwardList().let { it.getItemAtIndex(it.currentIndex - 1)?.url }
            SessionLog.log("WEB_GO_BACK", jsonObject("tabId" to tabId, "trigger" to trigger, "stack" to "exhausted"))
            wv.goBack()
            return true
        }
        return false
    }

    private fun logStackNav(tabId: Int, expected: String, wv: WebView) {
        val webCurrent = runCatching { wv.copyBackForwardList().currentItem?.url }.getOrNull()
        SessionLog.log(
            "STACK_NAV",
            jsonObject(
                "tabId" to tabId,
                "expected" to expected,
                "webViewCurrent" to webCurrent,
                "diverges" to (webCurrent != null && webCurrent != expected),
                "webViewCanGoBack" to wv.canGoBack(),
            ),
        )
    }

    fun focusPage() {
        currentWebView?.requestFocus()
    }

    // ---------------------------------------------------------------- M2 triggers (§5.4)

    /** Trigger 1: load chrome://crash in the active tab (didCrash()==true path). */
    fun triggerCrashInActive() {
        val wv = activeWebView ?: run {
            SessionLog.log("CRASH_TRIGGER_SKIPPED", jsonObject("reason" to "no live WebView"))
            return
        }
        SessionLog.log("CRASH_TRIGGER", jsonObject("method" to "chrome_crash", "tabId" to manager.activeTabId))
        AppState.requestedUrl = "chrome://crash"
        wv.loadUrl("chrome://crash")
    }

    /**
     * Trigger 2: WebViewRenderProcess.terminate() (didCrash()==false path),
     * guarded by WEB_VIEW_RENDERER_TERMINATE.
     */
    fun terminateActiveRenderer() {
        val wv = activeWebView ?: run {
            SessionLog.log("RENDERER_TERMINATE_SKIPPED", jsonObject("reason" to "no live WebView"))
            return
        }
        val supported = WebViewFeature.isFeatureSupported(WebViewFeature.WEB_VIEW_RENDERER_TERMINATE)
        val renderer = if (supported) runCatching { WebViewCompat.getWebViewRenderProcess(wv) }.getOrNull() else null
        if (renderer != null) {
            SessionLog.log("RENDERER_TERMINATE_REQUESTED", jsonObject("tabId" to manager.activeTabId))
            runCatching { renderer.terminate() }
        } else {
            SessionLog.log(
                "RENDERER_TERMINATE_UNAVAILABLE",
                jsonObject("featureSupported" to supported, "renderer" to null),
            )
        }
    }

    /** Resets the crash guard after the tester dismisses the tripped error page. */
    fun resetCrashGuard() {
        crashGuard.reset()
        AppState.crashGuardTripped = false
        AppState.crashGuardDetail = null
        SessionLog.log("CRASH_GUARD_RESET", jsonObject())
    }

    /**
     * Renderer-exit handling (§5.4): log didCrash()/rendererPriorityAtExit(),
     * destroy ALL affected instances, recreate active (+standby) from stored
     * tab state — unless the crash-loop guard trips, which shows the
     * D-pad-dismissible error page instead.
     */
    private fun onRenderProcessGoneInternal(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
        fullscreenHost?.exitFullscreen()
        swProbe.onViewDestroyed(view)
        val tabId = viewToTab[view]
        SessionLog.log(
            "RENDER_PROCESS_GONE",
            jsonObject(
                "tabId" to tabId,
                "didCrash" to detail.didCrash(),
                "rendererPriorityAtExit" to detail.rendererPriorityAtExit(),
                "liveInstances" to live.size,
            ),
        )
        activity.runOnUiThread {
            // The renderer may have hosted more than one instance: drop them all.
            destroyAllLive(reason = "renderer_gone", keepRestoreBundle = false)
            savedBundles.clear()
            val decision = crashGuard.recordAndDecide()
            if (decision == CrashLoopGuard.Decision.RECOVER) {
                SessionLog.log(
                    "RENDERER_RECOVERY_START",
                    jsonObject("tabId" to tabId, "crashesInWindow" to crashGuard.crashesInWindow()),
                )
                manager.activeTabId?.let { rebuildTab(it, reason = "renderer_recovery") }
                ensurePrewarm()
                evictToLiveSet("renderer_recovery")
                updateHudCounts()
                SessionLog.log(
                    "RECOVERY_COMPLETE",
                    jsonObject(
                        "recreatedTabId" to manager.activeTabId,
                        "liveInstances" to live.size,
                        "crashesInWindow" to crashGuard.crashesInWindow(),
                    ),
                )
            } else {
                AppState.crashGuardTripped = true
                AppState.crashGuardDetail =
                    "The WebView renderer exited ${crashGuard.crashesInWindow()} times within " +
                        "${crashGuard.windowSeconds}s. Recovery is paused; use OK to dismiss."
                SessionLog.log(
                    "CRASH_GUARD_TRIPPED",
                    jsonObject(
                        "tabId" to tabId,
                        "crashesInWindow" to crashGuard.crashesInWindow(),
                        "windowSeconds" to crashGuard.windowSeconds,
                    ),
                )
            }
        }
        return true
    }

    // ---------------------------------------------------------------- session restore (§5.5)

    /**
     * Offers a stored session on Home (§5.5) when [allowOffer] holds (unclean
     * previous exit, no adb hooks steering this launch) AND the saved state
     * comes from a DIFFERENT process (a same-process state is not a "session
     * restore"). The file read runs on the LogIo thread (D-4).
     */
    fun offerRestoreAsync(allowOffer: () -> Boolean) {
        dev.tvbrowse.w0harness.log.LogIo.execute {
            val loaded = persistence.load()
            activity.runOnUiThread {
                if (loaded == null) return@runOnUiThread
                if (!allowOffer()) {
                    SessionLog.log("RESTORE_OFFER_SUPPRESSED", jsonObject("reason" to "launch gate"))
                    return@runOnUiThread
                }
                if (loaded.savedPid == android.os.Process.myPid()) {
                    SessionLog.log("RESTORE_OFFER_SUPPRESSED", jsonObject("reason" to "saved by this process"))
                    return@runOnUiThread
                }
                AppState.restoreOffer = AppState.RestoreOffer(
                    tabCount = loaded.tabCount,
                    activeUrl = loaded.activeUrl,
                    savedAtMs = loaded.savedAtMs,
                )
                SessionLog.log(
                    "RESTORE_OFFERED",
                    jsonObject(
                        "tabCount" to loaded.tabCount,
                        "activeUrl" to loaded.activeUrl,
                        "savedAtMs" to loaded.savedAtMs,
                        "savedPid" to loaded.savedPid,
                    ),
                )
            }
        }
    }

    /** Restores the persisted tab state and opens the active tab. */
    fun restoreSession() {
        val loaded = persistence.load() ?: run {
            SessionLog.log("RESTORE_FAILED", jsonObject("reason" to "no persisted state"))
            return
        }
        if (!manager.restoreFromJson(loaded.payload)) {
            SessionLog.log("RESTORE_FAILED", jsonObject("reason" to "payload unusable"))
            return
        }
        SessionLog.log(
            "RESTORE_APPLIED",
            jsonObject(
                "tabs" to manager.tabCount,
                "activeTabId" to manager.activeTabId,
                "url" to loaded.activeUrl,
                "savedPid" to loaded.savedPid,
            ),
        )
        AppState.restoreOffer = null
        manager.activeTabId?.let { rebuildTab(it, reason = "session_restore") }
        updateHudCounts()
        AppState.screen = Screen.Browser
    }

    fun discardPersistedSession() {
        persistence.clear()
        AppState.restoreOffer = null
        SessionLog.log("RESTORE_DISCARDED", jsonObject())
    }

    /** Persists the app-owned tab state (async, D-4 thread) on every change. */
    fun persistTabState(trigger: String) {
        persistence.saveAsync(manager, trigger)
    }

    // ---------------------------------------------------------------- activity timers (§5.3, C-15)

    fun onActivityPaused() { timers.notResumed(timerActivity) }

    /** Timer intent survives this pool and all of its WebView handles. */
    fun onActivityStopped() {
        cursorLab.setPageVisible(false)
        timers.pause(timerActivity, "activity_stopped")
        runCatching { CookieManager.getInstance().flush() }
        persistTabState("activity_stopped")
    }

    fun onActivityResumed() {
        cursorLab.setPageVisible(AppState.screen == Screen.Browser && !AppState.hudVisible)
        timers.resume(timerActivity, "activity_resumed")
    }

    // ---------------------------------------------------------------- clients

    private inner class HarnessWebViewClient : WebViewClient() {

        override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
            loadDiagnostics.started(view, url)
            if (view === currentWebView) {
                AppState.currentUrl = url
                AppState.requestedUrl = null
                p1Session.onPassiveMediaState(false)
            }
            SessionLog.log("PAGE_STARTED", jsonObject("url" to url, "tabId" to viewToTab[view]))
            super.onPageStarted(view, url, favicon)
        }

        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
            // Top-level navigation bookkeeping (§5.5): push distinct URLs onto the
            // app-owned stack and persist (a redirect chain lands once it settles).
            val tabId = viewToTab[view]
            if (!isReload && url != null && tabId != null) {
                manager.updateTab(tabId) { it.pushUrl(url) }
                persistTabState("visited_history")
            }
            super.doUpdateVisitedHistory(view, url, isReload)
        }

        override fun onPageCommitVisible(view: WebView, url: String) {
            if (view === currentWebView && view.url == url) {
                AppState.currentUrl = url
                AppState.requestedUrl = null
            }
            loadDiagnostics.committed(view, url)
            commitHomeRoot(view, url)
            super.onPageCommitVisible(view, url)
        }

        override fun onPageFinished(view: WebView, url: String) {
            loadDiagnostics.finished(view, url)
            commitHomeRoot(view, url)
            popupLab.pageFinished(view, url)
            swProbe.pageFinished(view, url)
            if (url == LOCAL_ASSET_BASE + "m3b/cursor.html") SessionLog.log("CURSOR_PAGE_READY")
            if (url == PopupRules.BASE + "airplane.html") {
                SessionLog.log("AIRPLANE_TEST", jsonObject("nonLocalRequests" to nonLocalRequests.get(), "offlineLab" to offlineLab))
                networkSnapshot()
            }
            val tabId = viewToTab[view]
            SessionLog.log("PAGE_FINISHED", jsonObject("url" to url, "tabId" to tabId,
                "viewId" to System.identityHashCode(view),
                "multipleWindows" to view.settings.supportMultipleWindows(), "popupLabActive" to popupLab.active))
            if (tabId != null) {
                completeSwitchLatency(tabId, via = "page_finished")
                if (view === activeWebView) persistTabState("page_finished")
            }
            super.onPageFinished(view, url)
        }

        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: WebResourceError,
        ) {
            if (PageLoadRules.networkError(request.isForMainFrame)) {
                loadDiagnostics.error(view, request.url.toString(), "NET_${error.errorCode}")
                SessionLog.log(
                    "RECEIVED_ERROR",
                    jsonObject(
                        "url" to request.url.toString(),
                        "errorCode" to error.errorCode,
                        "description" to (error.description?.toString() ?: ""),
                        "tabId" to viewToTab[view],
                    ),
                )
            }
            super.onReceivedError(view, request, error)
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
            if (request.isForMainFrame) {
                SessionLog.log("MAIN_FRAME_HTTP_ERROR", jsonObject("url" to request.url.toString(), "status" to response.statusCode))
                if (PageLoadRules.httpError(true, response.statusCode)) loadDiagnostics.error(view, request.url.toString(), "HTTP_${response.statusCode}")
            }
            super.onReceivedHttpError(view, request, response)
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            SessionLog.log("SSL_ERROR", jsonObject("url" to error.url, "code" to error.primaryError, "action" to "cancel"))
            handler.cancel() // Never proceed/bypass certificate failures.
            if (view.url == error.url) loadDiagnostics.error(view, error.url, "SSL_${error.primaryError}")
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val blocked = request.isForMainFrame && (swProbe.deferNavigation() || popupLab.guard(view, request.url.toString()))
            if (!blocked && request.isForMainFrame && view === currentWebView) AppState.requestedUrl = request.url.toString()
            return blocked
        }

        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
            val url = request.url.toString()
            // M28_SLOW_FIXTURE_BEGIN: background intercept only, exact local path.
            if (url == LOCAL_ASSET_BASE + "m28/slow.html") {
                SessionLog.log("M28_SLOW", jsonObject("phase" to "begin"))
                Thread.sleep(8000)
                SessionLog.log("M28_SLOW", jsonObject("phase" to "end"))
            }
            // M28_SLOW_FIXTURE_END
            if (url == LOCAL_ASSET_BASE + "m26/missing.html") return WebResourceResponse("text/html", "UTF-8", 404, "Not Found",
                mapOf("Cache-Control" to "no-store"), ByteArrayInputStream(
                    ("<!doctype html><html><head><meta http-equiv=\"Content-Security-Policy\" " +
                        "content=\"default-src 'none'; img-src data:\"><link rel=\"icon\" href=\"data:,\">" +
                        "<title>Local 404</title></head><body><h1>Local 404 content</h1></body></html>").toByteArray()))
            if (blocklist.matches(url)) {
                val count = swProbe.mainBlocked.incrementAndGet()
                SessionLog.log("WEBVIEW_TEST_BLOCKED", jsonObject("url" to url, "count" to count))
                return ServiceWorkerProbe.response(403, "Test blocklist")
            }
            val local = PopupRules.isLocal(url)
            if (!local) {
                val count = nonLocalRequests.incrementAndGet()
                totalNonLocalRequests.incrementAndGet()
                SessionLog.log("NON_LOCAL_REQUEST", jsonObject("url" to url, "count" to count, "blocked" to offlineLab))
                if (offlineLab) return emptyResponse("Blocked non-local lab request")
            }
            if (request.isForMainFrame && popupLab.guard(view, url)) return emptyResponse("Awaiting popup consent")
            val host = request.url.host?.lowercase()
            if (host in listOf(PopupRules.PRIMARY, PopupRules.SECONDARY)) {
                if (!local) return emptyResponse("Local origin path not served")
                LocalMediaServer.intercept(activity.assets, request)?.let { return it }
                return (if (host == PopupRules.SECONDARY) secondAssetLoader else assetLoader)
                    .shouldInterceptRequest(request.url) ?: emptyResponse("Missing local asset")
            }
            return super.shouldInterceptRequest(view, request)
        }

        override fun onRenderProcessGone(view: WebView, detail: android.webkit.RenderProcessGoneDetail): Boolean {
            return this@WebViewPool.onRenderProcessGoneInternal(view, detail)
        }
    }

    private fun emptyResponse(message: String) = WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(message.toByteArray()))

    private inner class HarnessChromeClient(private val owner: WebView) : WebChromeClient() {
        override fun onCreateWindow(view: WebView, isDialog: Boolean, isUserGesture: Boolean, resultMsg: Message): Boolean =
            popupLab.createWindow(view, isUserGesture, resultMsg)

        override fun onCloseWindow(window: WebView) { popupLab.closeWindow(window) }

        override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
            val msg = consoleMessage.message() ?: ""
            popupLab.console(consoleMessage.sourceId() ?: "", msg)
            swProbe.console(consoleMessage.sourceId() ?: "", msg)
            if (msg.startsWith("M29_STATE ")) {
                runCatching {
                    val obj = org.json.JSONObject(msg.removePrefix("M29_STATE "))
                    if (obj.has("paused")) {
                        p1Session.onPassiveMediaState(!obj.optBoolean("paused", true))
                    }
                }
            } else if (msg.startsWith("M27_VIDEO ")) {
                runCatching {
                    val ev = org.json.JSONObject(msg.removePrefix("M27_VIDEO ")).optString("event")
                    if (ev == "playing") p1Session.onPassiveMediaState(true)
                    else if (ev == "error") p1Session.onPassiveMediaState(false)
                }
            }
            SessionLog.log(
                "CONSOLE",
                jsonObject(
                    "level" to consoleMessage.messageLevel()?.name,
                    "source" to consoleMessage.sourceId(),
                    "line" to consoleMessage.lineNumber(),
                    "message" to consoleMessage.message(),
                ),
            )
            return super.onConsoleMessage(consoleMessage)
        }

        /** Fullscreen (video or element) attaches OUTSIDE the Compose tree (D-gap-09). */
        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            SessionLog.log(
                "FULLSCREEN_SHOW",
                jsonObject(
                    "viewClass" to view.javaClass.name,
                    "widthPx" to view.layoutParams?.width,
                    "requestedFrom" to (AppState.currentUrl ?: ""),
                ),
            )
            fullscreenHost?.enterFullscreen(owner, view, callback)
                ?: run {
                    SessionLog.log("FULLSCREEN_HOST_MISSING", jsonObject())
                    runCatching { callback.onCustomViewHidden() }
                }
        }

        override fun onHideCustomView() {
            val hidden = fullscreenHost?.exitFullscreen() ?: false
            p1Session.onFullscreenHidden()
            SessionLog.log("FULLSCREEN_HIDE", jsonObject("overlayWasShowing" to hidden))
            super.onHideCustomView()
        }
    }

    private fun bundleApproxBytes(bundle: Bundle): Int {
        val parcel = Parcel.obtain()
        return try {
            parcel.writeBundle(bundle)
            parcel.dataSize()
        } catch (t: BadParcelableException) {
            -1
        } finally {
            parcel.recycle()
        }
    }

    companion object {
        const val DESKTOP_USER_AGENT: String =
            "Mozilla/5.0 (X11; Linux x86_64; rv:128.0) Gecko/20100101 Firefox/128.0"

        /** Origin that serves the bundled M2 pages through [WebViewAssetLoader]. */
        const val LOCAL_ASSET_BASE = "https://appassets.androidplatform.net/assets/"
    }
}
