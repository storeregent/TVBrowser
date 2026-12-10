package dev.tvbrowse.browser.engine.webview.debug

import android.app.Activity
import android.content.res.Configuration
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

    fun size(): Pair<Int, Int> = checkNotNull(view).let { it.width to it.height }

    fun screenOrigin(): Pair<Int, Int> {
        val coords = IntArray(2)
        checkNotNull(view).getLocationOnScreen(coords)
        return coords[0] to coords[1]
    }

    /** A: hover and mouse button events; B: touchscreen down/up. Coordinates are local view pixels. */
    fun pointer(x: Float, y: Float, mouse: Boolean, click: Boolean) {
        val web = checkNotNull(view)
        val source = if (mouse) InputDevice.SOURCE_MOUSE else InputDevice.SOURCE_TOUCHSCREEN
        val tool = if (mouse) MotionEvent.TOOL_TYPE_MOUSE else MotionEvent.TOOL_TYPE_FINGER
        val now = SystemClock.uptimeMillis()
        fun send(action: Int, buttons: Int, generic: Boolean) {
            val properties = MotionEvent.PointerProperties().apply {
                id = 0
                toolType = tool
            }
            val coords = MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                pressure = 1f
                size = 1f
            }
            val event = MotionEvent.obtain(
                now, SystemClock.uptimeMillis(), action, 1, arrayOf(properties), arrayOf(coords),
                0, buttons, 1f, 1f, 0, 0, source, 0,
            )
            try {
                if (generic) web.dispatchGenericMotionEvent(event) else web.dispatchTouchEvent(event)
            } finally {
                event.recycle()
            }
        }
        if (mouse) send(MotionEvent.ACTION_HOVER_MOVE, 0, true)
        if (click) {
            val button = if (mouse) MotionEvent.BUTTON_PRIMARY else 0
            send(MotionEvent.ACTION_DOWN, button, false)
            send(MotionEvent.ACTION_UP, 0, false)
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
