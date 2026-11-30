package dev.tvbrowse.w0harness.web

import android.os.Looper
import android.webkit.WebView
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.util.jsonObject
import java.util.WeakHashMap

/** Application-owned, UI-thread-only native timer adapter. No Activity references.
 * pauseTimers/resumeTimers affect ALL WebViews, not an individual pool:
 * AOSP WebView.java android-14.0.0_r1 lines 1366–1383 (see README M2.7).
 */
class WebViewTimers {
    private val state = WebViewTimerState()
    private val views = WeakHashMap<WebView, Unit>()
    private val resumedActivities = mutableSetOf<Int>()

    fun created(view: WebView, via: String) {
        uiThread()
        views[view] = Unit
        state.created()?.let { apply(it, via, view) }
    }
    fun destroyed(view: WebView) { uiThread(); views.remove(view) }
    fun resume(activity: Int, via: String) {
        uiThread()
        resumedActivities.add(activity)
        val action = state.resume(views.size)
        if (action == null) log(WebViewTimerState.Action.RESUME, false, via)
        else apply(action, via)
    }
    fun notResumed(activity: Int) {
        uiThread()
        resumedActivities.remove(activity)
        if (resumedActivities.isEmpty()) state.notResumed()
    }
    fun pause(activity: Int, via: String) {
        uiThread()
        resumedActivities.remove(activity)
        // A new activity may already be resumed when the old one stops.
        if (resumedActivities.isNotEmpty()) {
            log(WebViewTimerState.Action.PAUSE, false, "$via:other_activity_resumed")
            return
        }
        val action = state.pause(views.size)
        if (action == null) log(WebViewTimerState.Action.PAUSE, false, via)
        else apply(action, via)
    }
    private fun apply(action: WebViewTimerState.Action, via: String, created: WebView? = null) {
        val view = created ?: views.keys.firstOrNull()
        var error: String? = null
        val applied = view != null && runCatching {
            when (action) {
                WebViewTimerState.Action.PAUSE -> view.pauseTimers()
                WebViewTimerState.Action.RESUME -> view.resumeTimers()
            }
            state.applied(action)
        }.onFailure { error = it.javaClass.simpleName }.isSuccess
        log(action, applied, via, error)
    }
    private fun log(action: WebViewTimerState.Action, applied: Boolean, via: String, error: String? = null) {
        SessionLog.log("WEBVIEW_TIMERS", jsonObject("action" to action.name.lowercase(),
            "applied" to applied, "via" to via, "liveInstances" to views.size,
            "paused" to state.paused, "error" to error))
    }
    private fun uiThread() { check(Looper.myLooper() == Looper.getMainLooper()) }
}
