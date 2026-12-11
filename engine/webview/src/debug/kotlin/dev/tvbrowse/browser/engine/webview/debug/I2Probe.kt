package dev.tvbrowse.browser.engine.webview.debug

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import dev.tvbrowse.browser.engine.webview.WebViewFactory
import dev.tvbrowse.browser.engine.webview.WebViewProcessOwner
import javax.inject.Inject

/** I-2 only. Runs on the UI thread; never shipped, never constructed alongside the owned WebView. */
@Suppress("TooManyFunctions") // One debug-only owner keeps all record-only input probes together.
class I2Probe @Inject constructor(
    private val factory: WebViewFactory,
    private val owner: WebViewProcessOwner,
) {
    private var view: WebView? = null

    data class Settings(val densityDpi: Int?, val wide: Boolean, val overview: Boolean, val scale: Int)

    /** Builds through the production factory; each trial destroys its predecessor. */
    fun open(activity: Activity, settings: Settings, url: String) {
        close()
        check(owner.liveWebView == null) { "I-2 must run before the app creates its WebView" }
        val context = if (settings.densityDpi == null) {
            activity
        } else {
            val config = Configuration(activity.resources.configuration)
            config.densityDpi = settings.densityDpi
            activity.createConfigurationContext(config)
        }
        val client = object : WebViewClient() {
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                close()
                return true
            }
        }
        val web = checkNotNull(factory.create(context, client) { it === view })
        web.settings.useWideViewPort = settings.wide
        web.settings.loadWithOverviewMode = settings.overview
        web.setInitialScale(settings.scale)
        view = web
        activity.addContentView(web, FrameLayout.LayoutParams(-1, -1))
        web.requestFocus()
        web.loadUrl(url)
    }

    fun close() {
        view?.let {
            (it.parent as? ViewGroup)?.removeView(it)
            it.stopLoading()
            it.destroy()
        }
        view = null
    }

    fun evaluate(script: String, callback: (String?) -> Unit) {
        val web = checkNotNull(view)
        web.evaluateJavascript(script) { result -> callback(result) }
    }

    fun focusState(request: Boolean): Pair<Boolean, Boolean> = checkNotNull(view).let {
        if (request) it.requestFocus()
        it.hasFocus() to it.hasWindowFocus()
    }

    fun boundsOnScreen(): Rect {
        val coords = IntArray(2)
        val web = checkNotNull(view)
        web.getLocationOnScreen(coords)
        return Rect(coords[0], coords[1], coords[0] + web.width, coords[1] + web.height)
    }

    /** A: hover only. The click candidates are separate experiments. */
    fun hover(x: Float, y: Float) {
        sendPointer(x to y, true, MotionEvent.ACTION_HOVER_MOVE, 0, SystemClock.uptimeMillis())
    }

    /** B: a touchscreen down/up tap; C combines [hover] with this tap. */
    fun touchTap(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        sendPointer(x to y, false, MotionEvent.ACTION_DOWN, 0, now)
        sendPointer(x to y, false, MotionEvent.ACTION_UP, 0, now)
    }

    /** Record-only drag step; the caller spaces moves over approximately 100 ms. */
    fun touchDragStep(x: Float, y: Float, action: Int, downTime: Long) {
        val event = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        try {
            checkNotNull(view).dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    /** A2: record-only public-API mouse sequence. actionButton cannot be set via public API. */
    fun mouseButtonClick(x: Float, y: Float): List<Int> {
        val now = SystemClock.uptimeMillis()
        return listOf(
            sendPointer(x to y, true, MotionEvent.ACTION_DOWN, MotionEvent.BUTTON_PRIMARY, now),
            sendPointer(x to y, true, MotionEvent.ACTION_BUTTON_PRESS, MotionEvent.BUTTON_PRIMARY, now),
            sendPointer(x to y, true, MotionEvent.ACTION_BUTTON_RELEASE, 0, now),
            sendPointer(x to y, true, MotionEvent.ACTION_UP, 0, now),
        )
    }

    private fun sendPointer(
        point: Pair<Float, Float>,
        mouse: Boolean,
        action: Int,
        buttons: Int,
        downTime: Long,
    ): Int {
        val properties = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = if (mouse) MotionEvent.TOOL_TYPE_MOUSE else MotionEvent.TOOL_TYPE_FINGER
        }
        val coords = MotionEvent.PointerCoords().apply {
            x = point.first
            y = point.second
            pressure = 1f
            size = 1f
        }
        val source = if (mouse) InputDevice.SOURCE_MOUSE else InputDevice.SOURCE_TOUCHSCREEN
        val event = MotionEvent.obtain(
            downTime, SystemClock.uptimeMillis(), action, 1, arrayOf(properties), arrayOf(coords),
            0, buttons, 1f, 1f, 0, 0, source, 0,
        )
        try {
            val actionButton = event.actionButton
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_UP) {
                checkNotNull(view).dispatchTouchEvent(event)
            } else {
                checkNotNull(view).dispatchGenericMotionEvent(event)
            }
            return actionButton
        } finally {
            event.recycle()
        }
    }

    /** The scroll location and axis are supplied in view pixels and wheel units. */
    fun scroll(x: Float, y: Float, vertical: Float, horizontal: Float) {
        val properties = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_MOUSE
        }
        val coords = MotionEvent.PointerCoords().apply {
            this.x = x
            this.y = y
            setAxisValue(MotionEvent.AXIS_VSCROLL, vertical)
            setAxisValue(MotionEvent.AXIS_HSCROLL, horizontal)
        }
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(
            now, now, MotionEvent.ACTION_SCROLL, 1, arrayOf(properties), arrayOf(coords),
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0,
        )
        try {
            checkNotNull(view).dispatchGenericMotionEvent(event)
        } finally {
            event.recycle()
        }
    }
}
