package dev.tvbrowse.w0harness

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.hardware.input.InputManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.view.Gravity
import android.webkit.WebView
import dev.tvbrowse.w0harness.web.FullscreenMediaController
import dev.tvbrowse.w0harness.util.FullscreenKeyRouter
import dev.tvbrowse.w0harness.web.FullscreenOverlay
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.lifecycleScope
import dev.tvbrowse.w0harness.app.AdbAction
import dev.tvbrowse.w0harness.app.AdbExtras
import dev.tvbrowse.w0harness.app.AdbLaunchCommands
import dev.tvbrowse.w0harness.app.AppState
import dev.tvbrowse.w0harness.app.Screen
import dev.tvbrowse.w0harness.app.SettingsStore
import dev.tvbrowse.w0harness.info.DeviceInfoCollector
import dev.tvbrowse.w0harness.log.LogIo
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.p1.P1DebugHook
import dev.tvbrowse.w0harness.ui.HarnessRoot
import dev.tvbrowse.w0harness.util.LongOkPolicy
import dev.tvbrowse.w0harness.util.ConfigurationDiff
import dev.tvbrowse.w0harness.util.UrlNormalizer
import dev.tvbrowse.w0harness.util.jsonObject
import dev.tvbrowse.w0harness.web.StandbyMode
import dev.tvbrowse.w0harness.web.WebViewPool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Shared browser activity implementation (brief §3.2). The two concrete classes
 * differ only in their manifest `configChanges` attribute:
 *  - [BrowserActivityLocked] (default): FR-14 config-change list, no recreation;
 *  - [BrowserActivityUnlocked]: no configChanges, reproduces the A-01 failure mode.
 *
 * This activity also hosts the M1 lifecycle & key logger (§5.2) and the M1.1
 * additions: BACK_DISPATCH decision logging (D-7), adb hook application (D-5)
 * and the onStop log flush (D-4).
 */
abstract class BrowserActivityBase : ComponentActivity() {

    protected lateinit var pool: WebViewPool
        private set
    protected lateinit var settings: SettingsStore
        private set

    /** Set by [applyAdbLaunchCommands]; suppresses the session-restore offer (§5.5). */
    private var launchHadAdbHooks = false

    protected abstract val activityVariant: String

    private var lastConfigFields: Map<String, String> = emptyMap()
    private var inputManager: InputManager? = null
    private var displayManager: DisplayManager? = null
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    // ------------------------------------------------------------------ lifecycle

    private val activityInstance = java.util.UUID.randomUUID().toString()

    override fun onCreate(savedInstanceState: Bundle?) {
        SessionLog.log("WEBVIEW_PROCESS", jsonObject("pid" to android.os.Process.myPid(), "activityInstance" to activityInstance))
        SessionLog.log(
            "ACTIVITY_CREATE",
            jsonObject(
                "variant" to activityVariant,
                "class" to javaClass.simpleName,
                "hasSavedInstanceState" to (savedInstanceState != null),
            ),
        )
        super.onCreate(savedInstanceState)
        settings = SettingsStore(this)
        pool = WebViewPool(this, settings)
        lastConfigFields = configurationFields(resources.configuration)
        p1Session.onActivityCreated()
        p1Session.onCounterChanged = { armed, label -> updateP1Counter(armed, label) }
        p1DebugToken = P1DebugHook.register(this) { p1Session.arm(activityVariant, pool.cursorLab.enabled) }

        onBackPressedDispatcher.addCallback(this, backCallback)
        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event != Lifecycle.Event.ON_CREATE) {
                    SessionLog.log("LIFECYCLE", jsonObject("event" to event.name, "activity" to javaClass.simpleName))
                }
            },
        )
        registerInputAndDisplayListeners()
        setupContent()
        registerHookReceiver() // M2: in-process adb hook delivery (see hookReceiver)
        applyAdbLaunchCommands()
        offerRestoreIfAppropriate()
    }

    override fun onDestroy() {
        SessionLog.log(
            "ACTIVITY_DESTROY",
            jsonObject("variant" to activityVariant, "isFinishing" to isFinishing),
        )
        inputManager?.unregisterInputDeviceListener(inputListener)
        displayManager?.unregisterDisplayListener(displayListener)
        try {
            unregisterReceiver(hookReceiver)
        } catch (_: Exception) {
            // never registered / already unregistered
        }
        fullscreenMedia?.close()
        mainHandler.removeCallbacks(hideMediaFeedback)
        mainHandler.removeCallbacks(hideReadyBanner)
        mainHandler.removeCallbacks(p1CompleteAfterMedia)
        mainHandler.removeCallbacks(p1Watchdog)
        P1DebugHook.unregister(this, p1DebugToken)
        p1DebugToken = null
        p1Session.onCounterChanged = null
        pool.destroyAll("activity_destroyed")
        super.onDestroy()
    }

    override fun onPause() {
        pool.onActivityPaused()
        super.onPause()
    }

    /** D-4: flush the async log writer when the app goes to the background. */
    override fun onStop() {
        okPress = null
        pendingOkDown = null
        mediaDowns.clear()
        SessionLog.log("ACTIVITY_STOP", jsonObject("variant" to activityVariant))
        super.onStop()
        pool.onActivityStopped() // M2 §5.3: global pauseTimers + CookieManager.flush (C-15)
        LogIo.flushSync()
    }

    override fun onResume() {
        super.onResume()
        pool.onActivityResumed() // M2 §5.3: resumeTimers (global)
    }

    // ------------------------------------------------------------------ fullscreen container (§5.2/AA D-gap-09)

    private lateinit var fullscreenOverlay: FrameLayout
    private var fullscreenMedia: FullscreenMediaController? = null
    private val mediaDowns = HashMap<Int, KeyEvent>()
    private var fullscreenRouteState = FullscreenKeyRouter.State()
    private val loggedKeyEvents = java.util.ArrayDeque<FullscreenKeyRouter.Event>()
    private var readyBanner: TextView? = null
    private val hideReadyBanner = Runnable { readyBanner?.visibility = View.GONE }
    private var mediaFeedback: TextView? = null
    private val hideMediaFeedback = Runnable { mediaFeedback?.visibility = View.GONE }
    private var p1CounterView: TextView? = null
    private var p1DebugToken: Any? = null
    private val p1Session get() = (application as HarnessApplication).p1Session
    private val p1CompleteAfterMedia = Runnable { p1Session.completePending(isFullscreenShowing) }
    private val p1Watchdog = Runnable { p1Session.completePending(isFullscreenShowing) }
    private var fullscreenCallback: android.webkit.WebChromeClient.CustomViewCallback? = null

    private val isFullscreenShowing: Boolean
        get() = ::fullscreenOverlay.isInitialized && fullscreenOverlay.visibility == View.VISIBLE

    /**
     * The activity root is a plain FrameLayout: the ComposeView plus a
     * full-window overlay container for WebView custom views (video/element
     * fullscreen) OUTSIDE the Compose tree (AA D-gap-09).
     */
    private fun setupContent() {
        val root = FrameLayout(this)
        val compose = androidx.compose.ui.platform.ComposeView(this).apply {
            setContent { HarnessRoot(activity = this@BrowserActivityBase, pool = pool, settings = settings, onNavigateBack = ::navigateBack) }
        }
        root.addView(compose, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        fullscreenOverlay = FullscreenOverlay(this) { event ->
            if (settings.fullscreenPreIme()) routeFullscreenKey(event, "pre_ime") else false
        }.apply {
            visibility = View.GONE
            setBackgroundColor(android.graphics.Color.BLACK)
            isFocusable = false
            isFocusableInTouchMode = false
            descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        }
        root.addView(fullscreenOverlay, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        setContentView(root)
        pool.fullscreenHost = object : WebViewPool.FullscreenHost {
            override fun enterFullscreen(owner: WebView, view: View, callback: android.webkit.WebChromeClient.CustomViewCallback) {
                okPress = null
                pendingOkDown = null
                fullscreenCallback = callback
                fullscreenOverlay.addView(view, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
                fullscreenOverlay.visibility = View.VISIBLE
                mediaDowns.clear()
                fullscreenRouteState = FullscreenKeyRouter.State()
                mediaFeedback = TextView(this@BrowserActivityBase).apply {
                    textSize = 18f
                    setTextColor(android.graphics.Color.WHITE)
                    setBackgroundColor(0xCC202020.toInt())
                    val pad = (12 * resources.displayMetrics.density).toInt()
                    setPadding(pad, pad / 2, pad, pad / 2)
                    isFocusable = false
                    visibility = View.GONE
                }
                fullscreenOverlay.addView(mediaFeedback, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                    bottomMargin = (48 * resources.displayMetrics.density).toInt()
                })
                fullscreenMedia = FullscreenMediaController(owner, ::showMediaFeedback,
                    { down, up ->
                        if (isFullscreenShowing) {
                            dispatchContentKey(down, "short_replay".takeIf { LongOkPolicy.isOkKey(down.keyCode) } ?: "direct")
                            dispatchContentKey(up, "short_replay".takeIf { LongOkPolicy.isOkKey(up.keyCode) } ?: "direct")
                        }
                    },
                    { keyCode, actionJs, found, error ->
                        p1Session.onFullscreenMedia(keyCode, actionJs, found, error, isFullscreenShowing)
                        mainHandler.removeCallbacks(p1CompleteAfterMedia)
                        mainHandler.removeCallbacks(p1Watchdog)
                        mainHandler.postDelayed(p1CompleteAfterMedia, 150)
                    },
                )
                fun focusCustomView() {
                    fun descendant(node: View): View? {
                        if (node !== view && node.isFocusable && node.visibility == View.VISIBLE) return node
                        if (node is ViewGroup) for (i in 0 until node.childCount) {
                            val child = node.getChildAt(i)
                            val target = descendant(child)
                            if (target != null) return target
                        }
                        return null
                    }
                    val child = descendant(view)
                    val focusedChild = child?.requestFocus() == true
                    if (!focusedChild) {
                        view.isFocusable = true // Last resort only; fails strict descendant gate.
                        view.isFocusableInTouchMode = true
                        view.requestFocus()
                    }
                    val target = fullscreenOverlay.findFocus()
                    var depth = 0
                    var node = target
                    while (node != null && node !== view) { depth++; node = node.parent as? View }
                    SessionLog.log("FULLSCREEN_FOCUS", jsonObject("target" to target?.javaClass?.name,
                        "depth" to if (node === view) depth else -1, "wrapperFallback" to !focusedChild,
                        "hasFocus" to (target?.hasFocus() == true), "inCustom" to isInCustomHierarchy(target)))
                }
                focusCustomView()
                view.post { if (isFullscreenShowing) focusCustomView() }
                val mode = settings.fullscreenKeyEntry()
                readyBanner = TextView(this@BrowserActivityBase).apply {
                    text = "Keys ready · ${BuildConfig.VERSION_NAME} · ${BuildConfig.GIT_SHA} · ${BuildConfig.FLAVOR} · entry=$mode"
                    textSize = 18f
                    setTextColor(android.graphics.Color.WHITE)
                    setBackgroundColor(0xDD202020.toInt())
                    setPadding(16, 12, 16, 12)
                    isFocusable = false
                }
                fullscreenOverlay.addView(readyBanner, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
                mainHandler.postDelayed(hideReadyBanner, 4000)
                p1CounterView = TextView(this@BrowserActivityBase).apply {
                    text = p1Session.counterLabel()
                    textSize = 18f
                    setTextColor(android.graphics.Color.WHITE)
                    setBackgroundColor(0xCC202020.toInt())
                    val pad = (12 * resources.displayMetrics.density).toInt()
                    setPadding(pad, pad / 2, pad, pad / 2)
                    isFocusable = false
                    isFocusableInTouchMode = false
                    visibility = if (p1Session.isArmed) View.VISIBLE else View.GONE
                }
                fullscreenOverlay.addView(p1CounterView, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
                    val margin = (12 * resources.displayMetrics.density).toInt()
                    topMargin = margin
                    marginEnd = margin
                })
                if (p1Session.isArmed) {
                    SessionLog.log("P1_COUNTER", jsonObject("text" to p1CounterView?.text?.toString(),
                        "visible" to (p1CounterView?.visibility == View.VISIBLE), "focusable" to (p1CounterView?.isFocusable == true)))
                }
                SessionLog.log("FULLSCREEN_READY", jsonObject("version" to BuildConfig.VERSION_NAME,
                    "sha" to BuildConfig.GIT_SHA, "flavor" to BuildConfig.FLAVOR, "entry" to mode, "hudVisible" to AppState.hudVisible))
            }

            override fun exitFullscreen(): Boolean {
                if (!isFullscreenShowing) return false
                fullscreenMedia?.close()
                fullscreenMedia = null
                mediaDowns.clear()
                fullscreenRouteState = FullscreenKeyRouter.State()
                mainHandler.removeCallbacks(hideMediaFeedback)
                mediaFeedback = null
                mainHandler.removeCallbacks(hideReadyBanner)
                readyBanner = null
                p1CounterView = null
                val callback = fullscreenCallback
                fullscreenCallback = null
                okPress = null
                pendingOkDown = null
                fullscreenOverlay.removeAllViews()
                fullscreenOverlay.visibility = View.GONE
                runCatching { callback?.onCustomViewHidden() }
                fullscreenOverlay.post {
                    pool.focusPage()
                    SessionLog.log("FULLSCREEN_RETURN_FOCUS", jsonObject("target" to "WebView", "hasFocus" to (pool.currentWebView?.hasFocus() == true)))
                }
                return true
            }
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val newFields = configurationFields(newConfig)
        val changed = ConfigurationDiff.changedFields(lastConfigFields, newFields)
        SessionLog.log(
            "CONFIGURATION_CHANGED",
            jsonObject(
                "variant" to activityVariant,
                "changed" to jsonObject(changed.map { (k, v) -> k to jsonObject("from" to v.first, "to" to v.second) }),
            ),
        )
        p1Session.onConfigurationChanged(changed)
        lastConfigFields = newFields
    }

    /**
     * D-5: the browser activity is `singleTask`, so an `am start` on the launcher
     * while the app is alive arrives here as `onNewIntent` (forwarded by
     * EntryActivity). Re-apply the adb launch hooks against the new extras.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        SessionLog.log("ACTIVITY_NEW_INTENT", jsonObject("variant" to activityVariant))
        applyAdbLaunchCommands()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        SessionLog.log("WINDOW_FOCUS_CHANGED", jsonObject("hasFocus" to hasFocus))
        super.onWindowFocusChanged(hasFocus)
    }

    // ------------------------------------------------------------------ back key (D-7)

    private val backCallback = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            AppState.backCallbackInvocations++
            val canGoBack = pool.currentWebView?.canGoBack()
            when {
                isFullscreenShowing -> {
                    // §5.2 M2: Back exits fullscreen video first (D-gap-09).
                    logBackDispatch(canGoBack, "fullscreen_exit")
                    pool.fullscreenHost?.exitFullscreen()
                }
                pool.swProbe.active -> {
                    pool.swProbe.stop()
                    logBackDispatch(canGoBack, "sw_probe_cleanup")
                }
                pool.popupLab.closeWindow(null) -> {
                    logBackDispatch(canGoBack, "popup_close")
                }
                AppState.screen == Screen.Browser && canGoBack == true -> {
                    logBackDispatch(canGoBack, "webview_history")
                    pool.handleBack()
                }
                AppState.screen != Screen.Home -> {
                    logBackDispatch(canGoBack, "screen_navigation")
                    AppState.screen = Screen.Home
                }
                else -> {
                    // Platform default (HARNESS_BRIEF does not override it): Back at
                    // Home with no web history and no open dialog finishes the activity.
                    logBackDispatch(canGoBack, "activity_finish")
                    finish()
                }
            }
        }
    }

    private fun logBackDispatch(canGoBack: Boolean?, handledBy: String) {
        SessionLog.log(
            "BACK_DISPATCH",
            jsonObject(
                "screen" to AppState.screen.name,
                "canGoBack" to canGoBack,
                "handledBy" to handledBy,
                "variant" to activityVariant,
                "callbackInvocations" to AppState.backCallbackInvocations,
            ),
        )
    }

    /** Shared back semantics kept for the HUD Back button. */
    private fun navigateBack() {
        when {
            isFullscreenShowing -> pool.fullscreenHost?.exitFullscreen()
            AppState.screen == Screen.Browser && pool.handleBack() -> Unit
            AppState.screen != Screen.Home -> AppState.screen = Screen.Home
            else -> finish() // clean exit clears the session_open marker
        }
    }

    // ------------------------------------------------------------------ adb launch hooks (D-5)

    private fun applyAdbLaunchCommands() {
        launchHadAdbHooks = false
        val adb = AdbExtras.parse(adbExtrasMap(intent))
        if (!adb.hasAny) return
        launchHadAdbHooks = true
        dispatchAdbLaunchCommands(adb, stage = "browser")
    }

    /**
     * M2: in-process adb hook delivery. Warm `am start` on the live singleTask
     * task is routed to the running task WITHOUT invoking onNewIntent (the
     * system reports "intent has been delivered to currently running top-most
     * instance" and the app never sees it — verified on the API 34 TV emulator).
     * Trigger chains that must hit the SAME live process (crash-loop guard
     * window, switch latency) therefore arrive via `am broadcast` to this
     * exported dynamic receiver; it dispatches the exact same extras surface as
     * the launch hooks (`w0h.action` / `w0h.url` / `w0h.value` / ...).
     */
    /** Permission a sender must hold to fire the M2 hook receiver (F3). */
    private val hookReceiverPermission = "android.permission.DUMP"

    private val hookReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val adb = AdbExtras.parse(adbExtrasMap(intent))
            if (!adb.hasAny) return
            SessionLog.log(
                "ADB_BROADCAST",
                jsonObject("action" to adb.action?.name, "url" to adb.url, "value" to adb.value),
            )
            dispatchAdbLaunchCommands(adb, stage = "broadcast")
        }
    }

    private fun registerHookReceiver() {
        val filter = IntentFilter(AdbExtras.BROADCAST_ACTION)
        // The permission + flags overload exists since API 26 (our minSdk).
        // Never omit DUMP: shell may trigger hooks, ordinary apps may not.
        // Explicit export state is required on newer targets/platforms.
        val flags = if (Build.VERSION.SDK_INT >= 33) Context.RECEIVER_EXPORTED else 0
        registerReceiver(hookReceiver, filter, hookReceiverPermission, null, flags)
    }

    private fun adbExtrasMap(intent: Intent): Map<String, String?> = mapOf(
        AdbExtras.KEY_URL to intent.getStringExtra(AdbExtras.KEY_URL),
        AdbExtras.KEY_SCREEN to intent.getStringExtra(AdbExtras.KEY_SCREEN),
        AdbExtras.KEY_ACTION to intent.getStringExtra(AdbExtras.KEY_ACTION),
        AdbExtras.KEY_LABEL to intent.getStringExtra(AdbExtras.KEY_LABEL),
        AdbExtras.KEY_VALUE to intent.getStringExtra(AdbExtras.KEY_VALUE),
        AdbExtras.KEY_LOCKED to (intent.getStringExtra(AdbExtras.KEY_LOCKED)
            ?: intent.extras?.get(AdbExtras.KEY_LOCKED)?.toString()),
    )

    private fun dispatchAdbLaunchCommands(adb: AdbLaunchCommands, stage: String) {
        SessionLog.log(
            "ADB_HOOKS",
            jsonObject(
                "url" to adb.url,
                "screen" to adb.screen?.name,
                "action" to adb.action?.name,
                "label" to adb.label,
                "ignored" to adb.ignored,
                "stage" to stage,
            ),
        )

        adb.screen?.let { screen ->
            AppState.screen = screen
            SessionLog.log("ADB_SCREEN_OPENED", jsonObject("screen" to screen.name))
        }

        adb.url?.let { raw ->
            val normalized = UrlNormalizer.normalize(raw)
            if (normalized == null) {
                SessionLog.log(
                    "NAV_REQUEST_IGNORED",
                    jsonObject("source" to "adb", "input" to raw, "reason" to "does not parse as a URL"),
                )
            } else {
                SessionLog.log(
                    "NAV_REQUEST",
                    jsonObject("source" to "adb", "requested" to raw, "normalized" to normalized),
                )
                AppState.pendingHomeRoot = false
                AppState.pendingUrl = normalized
                AppState.screen = Screen.Browser
            }
        }

        adb.action?.let { action ->
            when (action) {
                AdbAction.MARK_STEP -> {
                    val label = adb.label ?: "(adb mark)"
                    SessionLog.mark(label)
                    AppState.actionResult = "Marked step (adb): $label"
                    if (AppState.screen == Screen.Browser) AppState.screen = Screen.Home
                }
                AdbAction.EXPORT_DEVICEINFO -> {
                    AppState.screen = Screen.DeviceInfo
                    performExportDeviceinfo()
                }
                AdbAction.EXPORT_ALL -> {
                    AppState.screen = Screen.Logs
                    performExportAll()
                }
                // ---------------------------------------------------------------- M2 triggers (§5.3/§5.4)
                // Same queue as Home typed/test-list selection; ordinary adb URL,
                // tabs/restore and labs deliberately do NOT request a fresh root.
                AdbAction.HOME_URL -> {
                    val url = adb.value?.let { UrlNormalizer.normalize(it) }
                    if (AppState.screen == Screen.Home && url != null) AppState.openFromHome(url)
                    else SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("reason" to "home_url_needs_Home_and_valid_URL_value"))
                }
                AdbAction.OPEN_TAB -> {
                    val normalized = adb.url?.let { UrlNormalizer.normalize(it) }
                    if (adb.url != null && normalized == null) {
                        SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("key" to AdbExtras.KEY_URL, "reason" to "does not parse as a URL"))
                    }
                    pool.openTab(normalized)
                    AppState.screen = Screen.Browser
                    SessionLog.log("ADB_ACTION_RESULT", jsonObject("action" to "open_tab", "tabs" to pool.manager.tabCount))
                }
                AdbAction.SWITCH_TAB -> {
                    val id = adb.value?.toIntOrNull()
                    if (id != null && pool.switchTo(id, trigger = "adb")) {
                        AppState.screen = Screen.Browser
                        SessionLog.log("ADB_ACTION_RESULT", jsonObject("action" to "switch_tab", "tabId" to id))
                    } else {
                        SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("key" to AdbExtras.KEY_VALUE, "reason" to "switch_tab needs a valid tab id"))
                    }
                }
                AdbAction.CRASH_ACTIVE -> {
                    AppState.screen = Screen.Browser
                    pool.triggerCrashInActive()
                    SessionLog.log("ADB_ACTION_RESULT", jsonObject("action" to "crash_active"))
                }
                AdbAction.TERMINATE_RENDERER -> {
                    AppState.screen = Screen.Browser
                    pool.terminateActiveRenderer()
                    SessionLog.log("ADB_ACTION_RESULT", jsonObject("action" to "terminate_renderer"))
                }
                AdbAction.RESTORE_SESSION, AdbAction.START_FRESH -> {
                    // Same paths as the dialog buttons; never apply a hidden/stale offer.
                    if (AppState.restoreOffer == null) {
                        SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("reason" to "no_restore_offer"))
                    } else if (action == AdbAction.RESTORE_SESSION) {
                        pool.restoreSession()
                    } else {
                        pool.discardPersistedSession()
                    }
                }
                AdbAction.POPUP_SCENARIO -> pool.openPopupScenario(adb.value ?: "")
                AdbAction.SET_POPUP_POLICY -> pool.setPopupPolicy(adb.value?.toIntOrNull() ?: -1)
                AdbAction.POPUP_CONFIRM -> when (adb.value) {
                    "allow" -> pool.popupLab.confirm(true)
                    "block" -> pool.popupLab.confirm(false)
                    else -> SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("reason" to "popup_confirm_needs_allow_block"))
                }
                AdbAction.POPUP_CLOSE -> pool.popupLab.closeWindow(null)
                AdbAction.AIRPLANE_TEST -> pool.airplaneTest()
                AdbAction.NETWORK_SNAPSHOT -> pool.networkSnapshot()
                AdbAction.SET_SAFE_BROWSING -> when (adb.value) {
                    "true" -> pool.setSafeBrowsing(true)
                    "false" -> pool.setSafeBrowsing(false)
                    else -> SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("reason" to "safe_browsing_needs_boolean"))
                }
                AdbAction.SET_TEST_BLOCKLIST -> when (adb.value) {
                    "true" -> pool.setTestBlocklist(true)
                    "false" -> pool.setTestBlocklist(false)
                    else -> SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("reason" to "blocklist_needs_boolean"))
                }
                AdbAction.BLOCKLIST_SNAPSHOT -> pool.blocklistSnapshot()
                AdbAction.SW_PROBE -> pool.swProbe.start()
                AdbAction.SW_RUN -> when (adb.value) {
                    "client" -> pool.swProbe.run(true)
                    "no_client" -> pool.swProbe.run(false)
                    else -> SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("reason" to "sw_run_needs_client_or_no_client"))
                }
                AdbAction.SW_STOP -> pool.swProbe.stop()
                AdbAction.CURSOR_PAGE -> pool.openCursorLab()
                AdbAction.SET_CURSOR -> when (adb.value) {
                    "true" -> pool.cursorLab.setEnabled(true)
                    "false" -> pool.cursorLab.setEnabled(false)
                    else -> SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("reason" to "cursor_needs_boolean"))
                }
                AdbAction.CURSOR_MODE -> pool.cursorLab.setMode(adb.value ?: "")
                AdbAction.CURSOR_CENTER -> pool.cursorLab.center()
                AdbAction.CURSOR_MOVE -> {
                    val parts = adb.value?.split(":") ?: emptyList()
                    val key = parts.getOrNull(0)?.toIntOrNull()
                    val repeat = parts.getOrNull(1)?.toIntOrNull()
                    if (key in 19..22 && repeat != null && repeat in 0..100) pool.cursorLab.move(key!!, repeat, "adb")
                    else SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("reason" to "cursor_move_needs_key19to22_colon_repeat0to100"))
                }
                AdbAction.SET_STANDBY -> {
                    val mode = StandbyMode.fromId(adb.value)
                    if (mode != null) {
                        pool.setStandbyMode(mode, trigger = "adb")
                        SessionLog.log("ADB_ACTION_RESULT", jsonObject("action" to "set_standby", "mode" to mode.id))
                    } else {
                        SessionLog.log(
                            "ADB_HOOKS_IGNORED",
                            jsonObject("key" to AdbExtras.KEY_VALUE, "reason" to "set_standby needs prewarm|mru|none"),
                        )
                    }
                }
            }
        }
    }

    /**
     * §5.5: on a cold start with persisted tab state (and an unclean previous
     * exit, and no adb hooks that steer this launch), offer "Restore session".
     */
    private fun offerRestoreIfAppropriate() {
        pool.offerRestoreAsync { !launchHadAdbHooks && AppState.previousSessionDied }
    }

    private fun performExportDeviceinfo() {
        val activity = this
        lifecycleScope.launch(Dispatchers.IO) {
            val file = SessionLog.exportDeviceInfo(DeviceInfoCollector.collect(activity))
            SessionLog.log("ADB_ACTION_RESULT", jsonObject("action" to "export_deviceinfo", "path" to file.absolutePath))
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                AppState.actionResult = "Exported: ${file.absolutePath}"
            }
        }
    }

    private fun performExportAll() {
        lifecycleScope.launch(Dispatchers.IO) {
            val zip = SessionLog.exportAll()
            SessionLog.log("ADB_ACTION_RESULT", jsonObject("action" to "export_all", "path" to zip.absolutePath))
            kotlinx.coroutines.withContext(Dispatchers.Main) {
                AppState.actionResult = "Exported: ${zip.absolutePath}"
            }
        }
    }

    // ------------------------------------------------------------------ key events (§5.2, T-07)

    private var okPress: LongOkPolicy.Press? = null
    private var pendingOkDown: KeyEvent? = null

    private fun showMediaFeedback(message: String) {
        mediaFeedback?.text = message
        mediaFeedback?.visibility = View.VISIBLE
        mainHandler.removeCallbacks(hideMediaFeedback)
        mainHandler.postDelayed(hideMediaFeedback, 3000)
    }

    private fun updateP1Counter(armed: Boolean, labelText: String) {
        val counter = p1CounterView ?: return
        counter.text = labelText
        counter.visibility = if (armed) View.VISIBLE else View.GONE
        SessionLog.log("P1_COUNTER", jsonObject("text" to labelText,
            "visible" to (counter.visibility == View.VISIBLE), "focusable" to counter.isFocusable))
    }

    private fun routeFullscreenBack(event: KeyEvent): Boolean {
        if (!isFullscreenShowing || event.keyCode != KeyEvent.KEYCODE_BACK) return false
        if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBackPressedDispatcher.onBackPressed()
        return true
    }

    private fun routeFullscreenKey(event: KeyEvent, stage: String): Boolean {
        // Back is host-owned even before IME: never let Chromium bypass our callback/log.
        if (stage == "pre_ime" && isFullscreenShowing && event.keyCode == KeyEvent.KEYCODE_BACK) logKeyEvent(event, stage)
        if (routeFullscreenBack(event)) return true
        val input = FullscreenKeyRouter.Event(event.keyCode, event.action, event.repeatCount,
            event.downTime, event.eventTime, event.source, event.deviceId, event.isCanceled, event.isLongPress)
        val result = FullscreenKeyRouter.reduce(fullscreenRouteState, input, isFullscreenShowing, fullscreenMedia != null)
        fullscreenRouteState = result.state
        if (!result.handled || result.duplicate) return result.handled
        if (stage == "pre_ime") logKeyEvent(event, stage)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) mediaDowns[event.keyCode] = KeyEvent(event)
        if (result.record) {
            SessionLog.log("FULLSCREEN_ROUTE", jsonObject("keyCode" to event.keyCode, "stage" to stage,
                "action" to result.submit?.js, "drop" to result.drop, "heldMs" to result.heldMs,
                "source" to event.source, "deviceId" to event.deviceId, "repeat" to event.repeatCount))
            p1Session.onFullscreenRoute(event.keyCode, result.submit?.js, result.drop, isFullscreenShowing)
            val down = mediaDowns.remove(event.keyCode)
            if (result.drop == "long_ok") SessionLog.log("FULLSCREEN_LONG_OK", jsonObject("policy" to "consume_no_hud_toggle"))
            else if (result.drop != null) showMediaFeedback("Key ${event.keyCode} ignored: ${result.drop}")
            if (result.submit != null && down != null) fullscreenMedia?.submit(result.submit, down, event)
        }
        return true
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handled = dispatchKeyEventCore(event)
        if (event.action == KeyEvent.ACTION_UP) {
            p1Session.onUnhandledKeyRelease(event.keyCode, isFullscreenShowing)
        }
        return handled
    }

    private fun dispatchKeyEventCore(event: KeyEvent): Boolean {
        logKeyEvent(event)
        if (routeFullscreenKey(event, "activity")) return true
        if (routeFullscreenBack(event)) return true
        if (!isFullscreenShowing && AppState.screen == Screen.Browser && event.keyCode == KeyEvent.KEYCODE_PROG_BLUE) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) pool.cursorLab.setEnabled(!pool.cursorLab.enabled)
            return true
        }
        if (!isFullscreenShowing && AppState.screen == Screen.Browser && !AppState.hudVisible && pool.cursorLab.active && event.keyCode in 19..22) {
            if (event.action == KeyEvent.ACTION_DOWN) pool.cursorLab.move(event.keyCode, event.repeatCount)
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0 && LongOkPolicy.isOkKey(event.keyCode)) {
            pendingOkDown = null
            pool.popupLab.lastOkMs = android.os.SystemClock.elapsedRealtime()
        }
        val ok = LongOkPolicy.reduce(okPress, event.keyCode, event.action, event.repeatCount,
            event.downTime, event.eventTime, AppState.screen == Screen.Browser, event.isCanceled, event.isLongPress)
        okPress = ok.press
        when (ok.action) {
            LongOkPolicy.Action.BUFFER_DOWN -> {
                // WebView HTML buttons can click on Enter DOWN, before a hold is
                // known. Only replay the original DOWN if this becomes a short press.
                pendingOkDown = KeyEvent(event)
                return true
            }
            LongOkPolicy.Action.REPLAY_SHORT_PRESS -> {
                val down = pendingOkDown
                pendingOkDown = null
                if (!isFullscreenShowing && pool.cursorLab.active && !AppState.hudVisible && AppState.screen == Screen.Browser && pool.cursorLab.click()) return true
                if (down != null) dispatchContentKey(down, "short_replay")
                return dispatchContentKey(event, "short_replay")
            }
            LongOkPolicy.Action.CONSUME_REPEAT -> return true
            LongOkPolicy.Action.CONSUME_UP -> {
                pendingOkDown = null
                return true
            }
            LongOkPolicy.Action.TOGGLE_HUD -> {
                pendingOkDown = null
                SessionLog.log("LONG_OK_DETECTED", jsonObject("durationMs" to ok.durationMs, "keyCode" to event.keyCode, "phase" to "held"))
                if (!isFullscreenShowing) toggleHud("long_ok")
                else SessionLog.log("FULLSCREEN_LONG_OK", jsonObject("policy" to "consume_no_hud_toggle"))
                return true // Held DOWN toggled; remaining repeats and UP cannot click/replay.
            }
            LongOkPolicy.Action.PASS -> Unit
        }

        // HUD toggle: dedicated Menu key (§4.2).
        if (!isFullscreenShowing && event.action == KeyEvent.ACTION_DOWN && event.keyCode == KeyEvent.KEYCODE_MENU) {
            toggleHud("menu_key")
            return true
        }

        return dispatchContentKey(event, "direct")
    }

    private fun isInCustomHierarchy(target: View?): Boolean {
        var node = target
        val custom = if (::fullscreenOverlay.isInitialized && fullscreenOverlay.childCount > 0) fullscreenOverlay.getChildAt(0) else null
        if (target === custom) return false
        while (node != null) {
            if (node === custom) return true
            node = node.parent as? View
        }
        return false
    }

    private fun dispatchContentKey(event: KeyEvent, via: String): Boolean {
        if (!isFullscreenShowing || event.keyCode == KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(event)
        val focused = fullscreenOverlay.findFocus()
        val custom = fullscreenOverlay.getChildAt(0)
        // Dispatch into Chromium's custom hierarchy, never the host FrameLayout.
        val handled = custom?.dispatchKeyEvent(event) ?: false
        SessionLog.log("FULLSCREEN_KEY", jsonObject("keyCode" to event.keyCode, "action" to actionName(event.action),
            "via" to via, "target" to focused?.javaClass?.name, "inCustom" to isInCustomHierarchy(focused),
            "delivered" to (custom != null), "handled" to handled))
        return handled
    }

    private fun logKeyEvent(event: KeyEvent, stage: String = "activity") {
        val identity = FullscreenKeyRouter.Event(event.keyCode, event.action, event.repeatCount,
            event.downTime, event.eventTime, event.source, event.deviceId, event.isCanceled, event.isLongPress)
        // Pre-IME handled events normally stop before Activity; also dedupe a re-offered event.
        if (loggedKeyEvents.contains(identity)) return
        loggedKeyEvents.addLast(identity)
        if (loggedKeyEvents.size > 64) loggedKeyEvents.removeFirst()
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            AppState.backKeyEventsSeen++
        }
        val focusedView = currentFocus
        SessionLog.log(
            "KEY_EVENT",
            jsonObject(
                "stage" to stage,
                "code" to KeyEvent.keyCodeToString(event.keyCode),
                "keyCode" to event.keyCode,
                "action" to actionName(event.action),
                "repeat" to event.repeatCount,
                "deviceId" to event.deviceId,
                "source" to event.source,
                "longPress" to ((event.flags and KeyEvent.FLAG_LONG_PRESS) != 0),
                "focus" to focusedView?.javaClass?.name,
                "focusIsWebView" to (focusedView != null && focusedView === pool.currentWebView),
            ),
        )
        if (p1Session.onKeyEvent(
                keyCode = event.keyCode,
                action = event.action,
                repeat = event.repeatCount,
                source = event.source,
                deviceId = event.deviceId,
                variant = activityVariant,
                cursorOn = pool.cursorLab.enabled,
                fullscreen = isFullscreenShowing,
            )
        ) {
            mainHandler.removeCallbacks(p1Watchdog)
            mainHandler.postDelayed(p1Watchdog, 3500)
        }
    }

    private fun actionName(action: Int): String = when (action) {
        KeyEvent.ACTION_DOWN -> "DOWN"
        KeyEvent.ACTION_UP -> "UP"
        KeyEvent.ACTION_MULTIPLE -> "MULTIPLE"
        else -> action.toString()
    }

    private fun toggleHud(trigger: String) {
        AppState.hudVisible = !AppState.hudVisible
        pool.cursorLab.setPageVisible(AppState.screen == Screen.Browser && !AppState.hudVisible)
        AppState.hudToggles++
        SessionLog.log(
            "HUD_TOGGLED",
            jsonObject("visible" to AppState.hudVisible, "trigger" to trigger, "count" to AppState.hudToggles),
        )
    }

    // ------------------------------------------------------------------ input / display listeners (§5.2)

    private val inputListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) {
            SessionLog.log("INPUT_DEVICE_ADDED", jsonObject("deviceId" to deviceId, "device" to describeDevice(deviceId)))
        }

        override fun onInputDeviceRemoved(deviceId: Int) {
            SessionLog.log("INPUT_DEVICE_REMOVED", jsonObject("deviceId" to deviceId))
        }

        override fun onInputDeviceChanged(deviceId: Int) {
            SessionLog.log("INPUT_DEVICE_CHANGED", jsonObject("deviceId" to deviceId, "device" to describeDevice(deviceId)))
        }
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            SessionLog.log("DISPLAY_ADDED", jsonObject("displayId" to displayId))
        }

        override fun onDisplayRemoved(displayId: Int) {
            SessionLog.log("DISPLAY_REMOVED", jsonObject("displayId" to displayId))
        }

        override fun onDisplayChanged(displayId: Int) {
            SessionLog.log("DISPLAY_CHANGED", jsonObject("displayId" to displayId))
        }
    }

    private fun registerInputAndDisplayListeners() {
        inputManager = (getSystemService(Context.INPUT_SERVICE) as InputManager).also {
            it.registerInputDeviceListener(inputListener, mainHandler)
        }
        displayManager = (getSystemService(Context.DISPLAY_SERVICE) as DisplayManager).also {
            it.registerDisplayListener(displayListener, mainHandler)
        }
    }

    private fun describeDevice(deviceId: Int): Map<String, Any?> {
        val device: InputDevice? = InputDevice.getDevice(deviceId)
        if (device == null) return mapOf<String, Any?>("name" to null)
        return mapOf(
            "name" to device.name,
            "sources" to describeSources(device.sources),
            "vendorId" to device.vendorId,
            "productId" to device.productId,
            "isExternal" to if (Build.VERSION.SDK_INT >= 29) device.isExternal else null,
        )
    }

    private fun describeSources(sources: Int): List<String> {
        val names = mutableListOf<String>()
        var remaining = sources
        var bit = 1
        while (remaining != 0 && bit <= (1 shl 26)) {
            if (remaining and bit != 0) names.add("0x%x".format(bit))
            remaining = remaining and bit.inv()
            bit = bit shl 1
        }
        return names
    }

    companion object {
        /** Extracts the Configuration fields we diff in CONFIGURATION_CHANGED (§5.2). */
        fun configurationFields(c: Configuration): Map<String, String> = sortedMapOf(
            "fontScale" to c.fontScale.toString(),
            "hardKeyboardHidden" to c.hardKeyboardHidden.toString(),
            "keyboard" to c.keyboard.toString(),
            "keyboardHidden" to c.keyboardHidden.toString(),
            "navigation" to c.navigation.toString(),
            "navigationHidden" to c.navigationHidden.toString(),
            "orientation" to c.orientation.toString(),
            "screenLayout" to c.screenLayout.toString(),
            "smallestScreenWidthDp" to c.smallestScreenWidthDp.toString(),
            "screenWidthDp" to c.screenWidthDp.toString(),
            "screenHeightDp" to c.screenHeightDp.toString(),
            "densityDpi" to c.densityDpi.toString(),
            "touchscreen" to c.touchscreen.toString(),
            "uiMode" to c.uiMode.toString(),
        )
    }
}
