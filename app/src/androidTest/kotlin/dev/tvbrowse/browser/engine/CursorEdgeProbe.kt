package dev.tvbrowse.browser.engine

import android.app.Instrumentation
import android.os.Bundle
import android.view.KeyEvent
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.debug.BrowserInputDiagnostics
import dev.tvbrowse.browser.debug.DebugHooks

/** Captures the unchanged wide-page regression, including unsuccessful or unreached phases. */
internal class CursorEdgeProbe(
    activity: MainActivity,
    private val hooks: DebugHooks,
    private val instrumentation: Instrumentation,
    private val snapshot: () -> BrowserInputDiagnostics?,
) {
    private val phases = linkedMapOf(
        KeyEvent.KEYCODE_DPAD_RIGHT to Phase("RIGHT"),
        KeyEvent.KEYCODE_DPAD_LEFT to Phase("LEFT"),
        KeyEvent.KEYCODE_DPAD_DOWN to Phase("DOWN"),
        KeyEvent.KEYCODE_DPAD_UP to Phase("UP"),
    )
    private var pending = 0
    private var stopped = false
    private var emitted = false

    init {
        activity.lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    stopped = true
                    if (pending == 0) emit()
                }
                if (event == Lifecycle.Event.ON_DESTROY) emit()
            },
        )
    }

    fun onKey(event: KeyEvent) {
        val phase = phases[event.keyCode] ?: return
        if (event.repeatCount != 0) return
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                hooks.diagnostics().resetEdgeTrace()
                phase.beforeCursor = cursorSummary()
                phase.beforePage = "PENDING"
                readPage { phase.beforePage = it }
            }
            KeyEvent.ACTION_UP -> {
                phase.afterCursor = cursorSummary()
                phase.edge = hooks.diagnostics().edgeTrace
                phase.afterPage = "PENDING"
                readPage { phase.afterPage = it }
            }
        }
    }

    private fun cursorSummary(): String {
        val cursor = snapshot()?.cursor
        val walls = cursor?.walls
        return when {
            cursor == null -> "unavailable"
            walls == null -> "xy=(${cursor.x.toInt()},${cursor.y.toInt()}) wall=unavailable"
            else -> "xy=(${cursor.x.toInt()},${cursor.y.toInt()}) " +
                "wall=(${walls.left.toInt()},${walls.top.toInt()},${walls.right.toInt()},${walls.bottom.toInt()})"
        }
    }

    private fun readPage(receive: (String) -> Unit) {
        pending++
        hooks.webViewTestHooks().evaluate(PAGE_STATE) { value ->
            receive(value ?: "unavailable")
            pending--
            if (stopped && pending == 0) emit()
        }
    }

    private fun emit() {
        if (emitted) return
        emitted = true
        val rows = phases.values.joinToString(" | ") { phase ->
            "${phase.name} cursor=${phase.beforeCursor}->${phase.afterCursor} ${phase.edge} " +
                "page=${phase.beforePage}->${phase.afterPage}"
        }
        val status = Bundle().apply { putString("cursor_result", "F-10 phases: $rows") }
        val report = Thread({ instrumentation.sendStatus(0, status) }, "cursor-edge-report")
        synchronized(reports) { reports.add(report) }
        report.start()
    }

    private class Phase(val name: String) {
        var beforeCursor = "NOT REACHED"
        var afterCursor = "NOT REACHED"
        var beforePage = "NOT REACHED"
        var afterPage = "NOT REACHED"
        var edge = "edge=none wheel=none canScroll=not-queried"
    }

    companion object {
        private val reports = mutableListOf<Thread>()

        /** Called on the test thread after the scenario closes, before instrumentation finishes the test. */
        fun awaitReports() {
            val pendingReports = synchronized(reports) { reports.toList().also { reports.clear() } }
            pendingReports.forEach { it.join() }
        }

        private const val PAGE_STATE = "JSON.stringify({scrollX:scrollX,scrollY:scrollY," +
            "scrollWidth:document.scrollingElement.scrollWidth,innerWidth:innerWidth})"
    }
}
