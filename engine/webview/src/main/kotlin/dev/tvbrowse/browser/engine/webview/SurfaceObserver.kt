package dev.tvbrowse.browser.engine.webview

import android.view.View
import android.view.ViewTreeObserver

/** Tracks layout and native focus even when Compose itself has no reason to recompose. */
internal class SurfaceObserver(
    private val view: View,
    private val update: () -> Unit,
    private val onScroll: () -> Unit = {},
) :
    View.OnAttachStateChangeListener,
    ViewTreeObserver.OnPreDrawListener,
    ViewTreeObserver.OnGlobalFocusChangeListener,
    ViewTreeObserver.OnGlobalLayoutListener,
    ViewTreeObserver.OnScrollChangedListener {
    private var tree: ViewTreeObserver? = null

    fun start() {
        view.addOnAttachStateChangeListener(this)
        if (view.isAttachedToWindow) subscribe()
    }

    fun stop() {
        unsubscribe()
        view.removeOnAttachStateChangeListener(this)
    }

    override fun onViewAttachedToWindow(v: View) = subscribe()

    override fun onViewDetachedFromWindow(v: View) {
        unsubscribe()
        update()
    }

    override fun onPreDraw(): Boolean {
        update()
        return true
    }

    override fun onScrollChanged() = onScroll()

    override fun onGlobalLayout() = onScroll()

    override fun onGlobalFocusChanged(oldFocus: View?, newFocus: View?) = update()

    private fun subscribe() {
        unsubscribe()
        tree = view.viewTreeObserver.also {
            it.addOnPreDrawListener(this)
            it.addOnScrollChangedListener(this)
            it.addOnGlobalLayoutListener(this)
            it.addOnGlobalFocusChangeListener(this)
        }
        update()
    }

    private fun unsubscribe() {
        tree?.let {
            if (it.isAlive) {
                it.removeOnPreDrawListener(this)
                it.removeOnScrollChangedListener(this)
                it.removeOnGlobalLayoutListener(this)
                it.removeOnGlobalFocusChangeListener(this)
            }
        }
        tree = null
    }
}
