package dev.tvbrowse.w0harness.lab

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.view.Choreographer
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.webkit.WebView
import dev.tvbrowse.w0harness.app.SettingsStore
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.util.jsonObject

/** Imperative overlay: no Compose state writes/invalidation per movement frame. */
class CursorLab(context: Context, private val settings: SettingsStore, private val current: () -> WebView?) {
    var enabled = settings.cursorEnabled(); private set
    private var pageVisible = false
    val active get() = enabled && pageVisible
    var mode = settings.cursorInjectionMode(); private set
    private var point = CursorRules.Point(0f, 0f)
    private var untilNs = 0L
    private var previousNs = 0L
    private var scheduled = false
    private val frames = ArrayList<Double>()
    private val choreographer = Choreographer.getInstance()
    val overlay = object : View(context) {
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.YELLOW; strokeWidth = 3f; style = Paint.Style.STROKE }
        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) { center() }
        override fun onDraw(canvas: Canvas) {
            canvas.drawCircle(point.x, point.y, 10f, ink)
            canvas.drawLine(point.x - 16, point.y, point.x + 16, point.y, ink)
            canvas.drawLine(point.x, point.y - 16, point.x, point.y + 16, ink)
        }
    }.apply { isFocusable = false; isClickable = false; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO; visibility = View.GONE }

    private val callback = object : Choreographer.FrameCallback {
        override fun doFrame(time: Long) {
            scheduled = false
            if (previousNs != 0L && frames.size < 1200) frames.add((time - previousNs) / 1_000_000.0)
            previousNs = time
            if (active && time < untilNs) schedule() else finishFrames()
        }
    }
    private fun schedule() { if (!scheduled) { scheduled = true; choreographer.postFrameCallback(callback) } }
    private fun finishFrames() {
        if (previousNs != 0L) SessionLog.log("CURSOR_FRAME_STATS", jsonObject((CursorRules.distribution(frames) + mapOf("mode" to mode, "scope" to "moving_Choreographer_intervals_not_device_PASS")).map { it.key to it.value }))
        previousNs = 0L; frames.clear()
    }
    fun setPageVisible(visible: Boolean) {
        pageVisible = visible
        overlay.visibility = if (active) View.VISIBLE else View.GONE
        if (!active) { choreographer.removeFrameCallback(callback); scheduled = false; finishFrames() }
    }
    fun setEnabled(value: Boolean) {
        enabled = value
        settings.setCursorEnabled(value)
        setPageVisible(pageVisible)
        SessionLog.log("CURSOR_TOGGLED", jsonObject("enabled" to enabled, "active" to active, "mode" to mode))
    }
    fun setMode(value: String) {
        if (value !in listOf("synthetic_touch", "mouse_hover")) {
            SessionLog.log("ADB_HOOKS_IGNORED", jsonObject("reason" to "cursor_mode_needs_synthetic_touch_or_mouse_hover")); return
        }
        // A comparison must not label the previous model's pending samples as
        // the newly selected model. Finish that bounded moving window first.
        choreographer.removeFrameCallback(callback); scheduled = false; finishFrames()
        mode = value; settings.setCursorInjectionMode(value)
        SessionLog.log("CURSOR_MODE", jsonObject("mode" to mode))
    }
    fun center() {
        point = CursorRules.Point(overlay.width / 2f, overlay.height / 2f); overlay.invalidate()
        SessionLog.log("CURSOR_CENTER", jsonObject("x" to point.x, "y" to point.y, "width" to overlay.width, "height" to overlay.height))
        if (active && mode == "mouse_hover") hover()
    }
    fun move(key: Int, repeat: Int, source: String = "key") {
        if (!active || key !in 19..22) return
        point = CursorRules.move(point, key, repeat, overlay.width, overlay.height, 16f * overlay.resources.displayMetrics.density)
        overlay.invalidate()
        untilNs = System.nanoTime() + 150_000_000L; schedule()
        if (mode == "mouse_hover") hover()
        SessionLog.log("CURSOR_MOVE", jsonObject("x" to point.x, "y" to point.y, "repeat" to repeat,
            "stepPx" to CursorRules.step(repeat, 16f * overlay.resources.displayMetrics.density), "source" to source, "mode" to mode))
    }
    private fun event(action: Int, mouse: Boolean, down: Long): MotionEvent {
        val prop = MotionEvent.PointerProperties().apply { id = 0; toolType = if (mouse) MotionEvent.TOOL_TYPE_MOUSE else MotionEvent.TOOL_TYPE_FINGER }
        val coords = MotionEvent.PointerCoords().apply { x = point.x; y = point.y; pressure = if (action in listOf(MotionEvent.ACTION_UP, MotionEvent.ACTION_BUTTON_RELEASE)) 0f else 1f; size = 1f }
        return MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, 1, arrayOf(prop), arrayOf(coords), 0,
            if (mouse && action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_BUTTON_PRESS)) MotionEvent.BUTTON_PRIMARY else 0,
            1f, 1f, 0, 0, if (mouse) InputDevice.SOURCE_MOUSE else InputDevice.SOURCE_TOUCHSCREEN, 0)
    }
    private fun hover(): Boolean {
        val e = event(MotionEvent.ACTION_HOVER_MOVE, true, SystemClock.uptimeMillis())
        return try { current()?.dispatchGenericMotionEvent(e) ?: false } finally { e.recycle() }
    }
    /** Android exposes getActionButton but its setter is non-SDK. This W0
     * experiment probes availability without bypassing hidden-API enforcement.
     * Failure is explicit, non-crashing and NEVER a fallback touch/mouse PASS. */
    private fun setMouseActionButton(vararg events: MotionEvent): Boolean = runCatching {
        val setter = MotionEvent::class.java.getMethod("setActionButton", Int::class.javaPrimitiveType)
        for (event in events) {
            setter.invoke(event, MotionEvent.BUTTON_PRIMARY)
            check(event.actionButton == MotionEvent.BUTTON_PRIMARY)
        }
        true
    }.getOrElse {
        SessionLog.log("CURSOR_INJECTION_UNAVAILABLE", jsonObject("mode" to mode,
            "reason" to "non_SDK_setActionButton_unavailable", "error" to it.javaClass.simpleName))
        false
    }

    fun click(): Boolean {
        if (!active) return false
        val view = current() ?: return false
        val mouse = mode == "mouse_hover"
        val hoverAccepted = if (mouse) hover() else false
        val down = SystemClock.uptimeMillis()
        // Chromium consumes mouse DOWN/UP for stream bookkeeping, but DOM
        // mousedown/up use generic BUTTON_PRESS/RELEASE + changed actionButton.
        // See ui/base/EventForwarder and content/browser/ContentUiEventHandler.
        val downAction = if (mouse) MotionEvent.ACTION_BUTTON_PRESS else MotionEvent.ACTION_DOWN
        val upAction = if (mouse) MotionEvent.ACTION_BUTTON_RELEASE else MotionEvent.ACTION_UP
        val a = event(downAction, mouse, down)
        val b = event(upAction, mouse, down)
        if (mouse && !setMouseActionButton(a, b)) {
            a.recycle(); b.recycle()
            return true // Consume short OK; never silently fall back to touch/focus.
        }
        view.requestFocus()
        val acceptedDown: Boolean; val acceptedUp: Boolean
        try {
            acceptedDown = if (mouse) view.dispatchGenericMotionEvent(a) else view.dispatchTouchEvent(a)
            acceptedUp = if (mouse) view.dispatchGenericMotionEvent(b) else view.dispatchTouchEvent(b)
        }
        finally { a.recycle(); b.recycle() }
        SessionLog.log("CURSOR_INJECT", jsonObject("mode" to mode, "x" to point.x, "y" to point.y,
            "source" to (if (mouse) InputDevice.SOURCE_MOUSE else InputDevice.SOURCE_TOUCHSCREEN),
            "downAction" to downAction, "upAction" to upAction, "actionButton" to (if (mouse) MotionEvent.BUTTON_PRIMARY else 0),
            "hoverAccepted" to hoverAccepted, "downAccepted" to acceptedDown, "upAccepted" to acceptedUp))
        return true
    }
    fun shutdown() { setEnabled(false); setPageVisible(false) }
}
