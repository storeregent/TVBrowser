package dev.tvbrowse.browser.engine.webview

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.webkit.WebView

/** Candidate C from I-2: direct mouse hover and a touchscreen tap; never re-enters Activity dispatch. */
internal object WebViewCursorInput {
    fun hover(view: WebView, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        dispatch(view, x to y, MotionEvent.ACTION_HOVER_MOVE, now, mouse = true)
    }

    fun tap(view: WebView, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        view.requestFocus()
        dispatch(view, x to y, MotionEvent.ACTION_DOWN, now, mouse = false)
        dispatch(view, x to y, MotionEvent.ACTION_UP, now, mouse = false)
    }

    fun scroll(view: WebView, x: Float, y: Float, horizontal: Float, vertical: Float) {
        val properties = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        }
        val coordinates = MotionEvent.PointerCoords().apply {
            this.x = x
            this.y = y
            setAxisValue(MotionEvent.AXIS_HSCROLL, horizontal)
            setAxisValue(MotionEvent.AXIS_VSCROLL, vertical)
        }
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(
            now,
            now,
            MotionEvent.ACTION_SCROLL,
            1,
            arrayOf(properties),
            arrayOf(coordinates),
            0,
            0,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_MOUSE,
            0,
        )
        try {
            view.dispatchGenericMotionEvent(event)
        } finally {
            event.recycle()
        }
    }

    private fun dispatch(view: WebView, point: Pair<Float, Float>, action: Int, downTime: Long, mouse: Boolean) {
        val properties = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = if (mouse) MotionEvent.TOOL_TYPE_MOUSE else MotionEvent.TOOL_TYPE_FINGER
        }
        val coordinates = MotionEvent.PointerCoords().apply {
            x = point.first
            y = point.second
            pressure = 1f
            size = 1f
        }
        val source = if (mouse) InputDevice.SOURCE_MOUSE else InputDevice.SOURCE_TOUCHSCREEN
        val event = MotionEvent.obtain(
            downTime,
            SystemClock.uptimeMillis(),
            action,
            1,
            arrayOf(properties),
            arrayOf(coordinates),
            0,
            0,
            1f,
            1f,
            0,
            0,
            source,
            0,
        )
        try {
            if (mouse) view.dispatchGenericMotionEvent(event) else view.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }
}
