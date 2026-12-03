package dev.tvbrowse.w0harness.web

import android.content.Context
import android.view.KeyEvent
import android.widget.FrameLayout

/** ViewRootImpl calls this before IME dispatch; Activity is the post-IME fallback. */
class FullscreenOverlay(context: Context, private val route: (KeyEvent) -> Boolean) : FrameLayout(context) {
    override fun dispatchKeyEventPreIme(event: KeyEvent): Boolean =
        route(event) || super.dispatchKeyEventPreIme(event)
}
