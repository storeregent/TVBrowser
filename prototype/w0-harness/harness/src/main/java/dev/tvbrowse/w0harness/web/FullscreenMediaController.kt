package dev.tvbrowse.w0harness.web

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.webkit.WebView
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.util.FullscreenMediaLabel
import dev.tvbrowse.w0harness.util.FullscreenMediaKeys.Action
import dev.tvbrowse.w0harness.util.jsonObject
import org.json.JSONObject
import org.json.JSONTokener

/** Activity/fullscreen-session scoped. Serialize JS promises; never switch to a new tab's view. */
class FullscreenMediaController(
    private val owner: WebView,
    private val feedback: (String) -> Unit,
    private val fallback: (KeyEvent, KeyEvent) -> Unit,
    private val onResult: ((Int, String, Boolean?, String?) -> Unit)? = null,
) {
    companion object {
        // OFF until TV evidence shows a missing-JS label; fallback could double-act after a late callback.
        private const val FALLBACK_ON_MISSING_JS = false
    }
    private data class Request(val action: Action, val down: KeyEvent, val up: KeyEvent)
    private val queue = java.util.ArrayDeque<Request>()
    private val handler = Handler(Looper.getMainLooper())
    private val script = owner.context.assets.open("m29/fullscreen-media.js").bufferedReader().use { it.readText() }
    private var closed = false
    private var busy = false
    private var slot: String? = null

    fun submit(action: Action, down: KeyEvent, up: KeyEvent) {
        check(Looper.myLooper() == Looper.getMainLooper())
        if (closed) {
            SessionLog.log("FULLSCREEN_MEDIA", jsonObject("key" to KeyEvent.keyCodeToString(up.keyCode), "keyCode" to up.keyCode, "action" to action.js,
                "found" to null, "fallback" to false, "error" to "controller_closed",
                "pausedBefore" to null, "pausedAfter" to null, "tBefore" to null, "tAfter" to null, "readyState" to null))
            onResult?.invoke(up.keyCode, action.js, null, "controller_closed")
            feedback("No JS result: controller_closed")
            return
        }
        if (queue.size >= 16) {
            SessionLog.log("FULLSCREEN_MEDIA", jsonObject("key" to KeyEvent.keyCodeToString(up.keyCode),
                "keyCode" to up.keyCode, "action" to action.js, "found" to null, "fallback" to false, "error" to "queue_full",
                "pausedBefore" to null, "pausedAfter" to null, "tBefore" to null, "tAfter" to null, "readyState" to null))
            onResult?.invoke(up.keyCode, action.js, null, "queue_full")
            feedback("No JS result: queue_full")
            return
        }
        queue.add(Request(action, KeyEvent(down), KeyEvent(up)))
        next()
    }

    private fun evaluate(action: String, token: String, callback: (JSONObject?) -> Unit) {
        if (closed) return
        try {
            owner.evaluateJavascript("($script)(${JSONObject.quote(action)},${JSONObject.quote(token)})") { raw ->
                if (!closed) callback(runCatching {
                    when (val value = JSONTokener(raw ?: "null").nextValue()) {
                        is String -> JSONObject(value)
                        is JSONObject -> value
                        else -> null
                    }
                }.getOrNull())
            }
        } catch (_: Exception) { callback(null) }
    }

    private fun next() {
        if (closed || busy || queue.isEmpty()) return
        busy = true
        val request = queue.removeFirst()
        val token = "__tvbMedia_" + java.util.UUID.randomUUID().toString().replace("-", "")
        slot = token
        val deadline = SystemClock.uptimeMillis() + 2500
        var completed = false
        var watchdog: Runnable? = null
        fun result(data: JSONObject?) {
            if (closed || completed) return
            if (data?.optBoolean("pending", false) == true && SystemClock.uptimeMillis() < deadline) {
                handler.postDelayed({ evaluate("poll", token) { result(it) } }, 40)
                return
            }
            completed = true
            watchdog?.let { handler.removeCallbacks(it) }
            val timedOut = data?.optBoolean("pending", false) == true
            if (timedOut || data?.optString("error") == "js_timeout") evaluate("cancel", token) { }
            val found = if (data?.has("found") == true && !data.isNull("found")) data.optBoolean("found") else null
            val error = if (timedOut) "play_timeout" else data?.optString("error")?.takeUnless { it.isBlank() || it == "null" }
            val actualError = error ?: if (data == null) "js_result_unavailable" else null
            val useFallback = found == false || (FALLBACK_ON_MISSING_JS && actualError in listOf("js_timeout", "js_result_unavailable"))
            val fields = mutableListOf<Pair<String, Any?>>("key" to KeyEvent.keyCodeToString(request.up.keyCode),
                "keyCode" to request.up.keyCode, "action" to request.action.js, "found" to found,
                "fallback" to useFallback, "error" to actualError)
            for (name in listOf("pausedBefore", "pausedAfter", "tBefore", "tAfter", "readyState")) {
                fields.add(name to data?.opt(name)?.takeUnless { it == JSONObject.NULL })
            }
            SessionLog.log("FULLSCREEN_MEDIA", jsonObject(fields))
            onResult?.invoke(request.up.keyCode, request.action.js, found, actualError)
            fun number(name: String): Double? = if (data == null || data.isNull(name)) null else data.optDouble(name).takeIf { it.isFinite() }
            val paused = if (data == null || data.isNull("pausedAfter")) null else data.optBoolean("pausedAfter")
            feedback(FullscreenMediaLabel.text(request.action, found, paused, number("tBefore"), number("tAfter"), actualError))
            if (useFallback) fallback(request.down, request.up)
            slot = null
            busy = false
            next()
        }
        watchdog = Runnable { result(JSONObject().put("error", "js_timeout")) }
        handler.postDelayed(watchdog!!, 3000)
        evaluate(request.action.js, token) { result(it) }
    }

    fun close() {
        val token = slot
        if (token != null && !closed) evaluate("cancel", token) { }
        closed = true
        queue.clear()
        handler.removeCallbacksAndMessages(null)
    }
}
