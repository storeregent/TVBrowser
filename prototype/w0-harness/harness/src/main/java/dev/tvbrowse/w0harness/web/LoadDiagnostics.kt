package dev.tvbrowse.w0harness.web

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.WebView
import dev.tvbrowse.w0harness.app.AppState
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.util.jsonObject

/** UI-thread, per-WebView main-frame diagnostics. No network/provider changes. */
class LoadDiagnostics(private val current: () -> WebView?) {
    private data class Timing(val id: Long, val url: String, val start: Long,
        var commit: Long? = null, var finish: Long? = null, var failed: Boolean = false)
    private val timings = HashMap<WebView, Timing>()
    private val handler = Handler(Looper.getMainLooper())
    private var timeout: Runnable? = null
    private var serial = 0L
    private var homeView: WebView? = null

    fun homeRequested(view: WebView, url: String) {
        dismiss("superseded")
        homeView = view
        // Also hide synchronously for adb requests while Browser is composed;
        // Compose will draw the themed cover before making the page visible again.
        view.visibility = android.view.View.INVISIBLE
        val overlay = PageLoadRules.Overlay(url, SystemClock.elapsedRealtime(), ++serial)
        AppState.homeLoadOverlay = overlay
        AppState.pageError = null
        SessionLog.log("HOME_LOAD_OVERLAY", jsonObject("state" to "shown", "reason" to "home_navigation", "ms" to 0, "url" to url, "token" to overlay.token))
        timeout = Runnable {
            if (AppState.homeLoadOverlay?.token == overlay.token && overlay.expired(SystemClock.elapsedRealtime())) {
                dismiss("timeout")
                AppState.pageError = PageLoadRules.PageError(url, "TIMEOUT_20000", true)
            }
        }.also { handler.postDelayed(it, PageLoadRules.TIMEOUT_MS) }
    }
    fun started(view: WebView, url: String) {
        timings[view] = Timing(++serial, url, SystemClock.elapsedRealtime())
        if (view === current()) AppState.pageError = null
        emit(view, "started")
    }
    fun committed(view: WebView, url: String) {
        val timing = timings[view]
        if (view.url != url) return
        timing?.commit = SystemClock.elapsedRealtime()
        emit(view, "commit")
        if (view === current()) {
            if (timing?.failed != true) AppState.pageError = null
            val overlay = AppState.homeLoadOverlay
            if (homeView === view && overlay != null && HomeNavigationRules.sameLoad(overlay.url, view.originalUrl ?: url)) dismiss("commit_visible")
        }
    }
    fun finished(view: WebView, url: String) {
        if (view.url != url) return
        timings[view]?.finish = SystemClock.elapsedRealtime()
        emit(view, "finished")
    }
    fun error(view: WebView, url: String, code: String) {
        timings[view]?.failed = true
        if (view !== current()) return
        val fromHome = homeView === view && AppState.homeLoadOverlay != null
        dismiss("main_frame_error")
        AppState.pageError = PageLoadRules.PageError(url, code, fromHome)
        SessionLog.log("MAIN_FRAME_ERROR_PANEL", jsonObject("url" to url, "code" to code))
        emit(view, "error")
    }
    private fun emit(view: WebView, phase: String) {
        timings[view]?.let {
            SessionLog.log("LOAD_TIMING", jsonObject("url" to it.url, "loadId" to it.id,
                "startedMs" to it.start, "commitMs" to it.commit, "finishedMs" to it.finish, "phase" to phase))
        }
    }
    fun dismiss(reason: String) {
        timeout?.let { handler.removeCallbacks(it) }; timeout = null
        AppState.homeLoadOverlay?.let {
            SessionLog.log("HOME_LOAD_OVERLAY", jsonObject("state" to "hidden", "reason" to reason,
                "ms" to it.elapsed(SystemClock.elapsedRealtime()), "url" to it.url, "token" to it.token))
        }
        AppState.homeLoadOverlay = null
        homeView?.visibility = android.view.View.VISIBLE
        homeView = null
    }
    fun clearUi(reason: String) { dismiss(reason); AppState.pageError = null }
    fun destroyed(view: WebView) {
        timings.remove(view)
        if (homeView === view) clearUi("view_destroyed")
    }
    fun shutdown() { clearUi("activity_destroyed"); timings.clear() }
}
