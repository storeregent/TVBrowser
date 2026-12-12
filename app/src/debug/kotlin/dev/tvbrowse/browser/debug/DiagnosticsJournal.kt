package dev.tvbrowse.browser.debug

import android.os.Process
import android.os.SystemClock
import dev.tvbrowse.browser.core.engine.EngineEvent
import org.json.JSONObject
import java.io.File

/**
 * The debug JSONL journal in app-private storage (`files/diagnostics/`, M-8). It is the only log that may
 * contain URLs (P-7). Not thread-safe: [DebugDiagnostics] calls it from one background thread only.
 * CI pulls it with `adb exec-out run-as dev.tvbrowse.browser cat files/diagnostics/events.jsonl`.
 */
internal class DiagnosticsJournal(private val directory: File) {
    private val events = File(directory, "events.jsonl")
    private val appStarts = File(directory, "app_starts.txt")

    /** Records one app process start; returns the number of earlier starts ("App restarts"). */
    fun recordAppStart(): Int {
        directory.mkdirs()
        val earlier = if (appStarts.exists()) appStarts.readText().trim().toIntOrNull() ?: 0 else 0
        appStarts.writeText((earlier + 1).toString())
        return earlier
    }

    fun append(name: String, fields: Map<String, Any?> = emptyMap()) {
        val line = JSONObject()
            .put("elapsed_ms", SystemClock.elapsedRealtime())
            .put("wall_ms", System.currentTimeMillis())
            .put("pid", Process.myPid())
            .put("event", name)
        fields.forEach { (key, value) -> line.put(key, value ?: JSONObject.NULL) }
        directory.mkdirs()
        events.appendText(line.toString() + "\n")
    }

    fun append(event: EngineEvent) {
        val fields: Map<String, Any?> = when (event) {
            is EngineEvent.PageStarted -> mapOf("url" to event.url, "navigation_id" to event.navigationId)
            is EngineEvent.PageFinished -> mapOf("url" to event.url, "navigation_id" to event.navigationId)
            is EngineEvent.PageVisualCommit -> mapOf("url" to event.url, "navigation_id" to event.navigationId)
            is EngineEvent.NavigationError -> mapOf("navigation_id" to event.navigationId)
            is EngineEvent.SslFailure -> mapOf("navigation_id" to event.navigationId)
            is EngineEvent.NavigationCancelled -> mapOf("navigation_id" to event.navigationId)
            is EngineEvent.HistoryChanged -> mapOf(
                "can_go_back" to event.canGoBack,
                "can_go_forward" to event.canGoForward,
                "url" to event.currentUrl,
                "history_index" to event.currentIndex,
                "history_size" to event.historySize,
            )
            is EngineEvent.RendererRecovered -> mapOf("count" to event.count, "reloading" to event.reloading)
            is EngineEvent.EngineUnavailable -> mapOf("reason" to event.reason.name)
            is EngineEvent.ExternalNavigationRequested -> emptyMap()
            is EngineEvent.UnhandledDirection -> mapOf("direction" to event.direction.name)
            EngineEvent.NoExternalApp,
            is EngineEvent.LocationUnsupported,
            EngineEvent.MediaPermissionUnsupported,
            EngineEvent.UnhandledUp,
            EngineEvent.SignInBlocked,
            EngineEvent.BackLandingReturnCancelled,
            EngineEvent.RecoveryLimitReached,
            EngineEvent.NonWebSchemeBlocked,
            EngineEvent.SslErrorCancelled,
            -> emptyMap()
        }
        append(event::class.java.simpleName, fields)
    }
}
