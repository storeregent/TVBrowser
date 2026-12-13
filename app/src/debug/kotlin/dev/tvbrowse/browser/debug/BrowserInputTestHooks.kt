package dev.tvbrowse.browser.debug

import android.view.KeyEvent
import android.view.Window
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.feature.browser.debug.CursorDiagnostics

/** Installed explicitly by the instrumentation robot, never by an intent or by release builds. Main thread only. */
class BrowserInputTestHooks(
    private val activity: MainActivity,
    private val readSnapshot: (String, Boolean) -> BrowserInputDiagnostics,
    private val onKey: (KeyEvent) -> Unit = {},
) {
    private var lastKey = "none"
    private var consumed = false

    init {
        val original = activity.window.callback
        activity.window.callback = object : Window.Callback by original {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                val handled = original.dispatchKeyEvent(event)
                lastKey = "${KeyEvent.keyCodeToString(event.keyCode)}:${event.action}"
                consumed = handled
                onKey(event)
                return handled
            }
        }
    }

    fun snapshot(): BrowserInputDiagnostics = readSnapshot(lastKey, consumed)

    /** The browser owns the Activity's only Back callback, so dispatcher state reads that callback directly. */
    fun backCallbackEnabled(): Boolean = activity.onBackPressedDispatcher.hasEnabledCallbacks()
}

/** Main-thread input snapshot for instrumented failure reports. */
data class BrowserInputDiagnostics(
    val cursor: CursorDiagnostics,
    val hud: HudDiagnostics,
    val page: PageDiagnostics,
    val key: KeyDiagnostics,
    val activation: ActivationDiagnostics,
    val idle: CursorIdleTrace,
) {
    val hudFocused: Boolean get() = hud.focused
}

data class HudDiagnostics(val focused: Boolean, val visible: Boolean, val menuOpen: Boolean, val loading: Boolean)
data class PageDiagnostics(val focused: Boolean, val fullscreen: Boolean)
data class KeyDiagnostics(val lastKey: String, val consumed: Boolean)

data class ActivationDiagnostics(
    val loading: Boolean,
    val hudFocused: Boolean,
    val modal: Boolean,
    val observedPageFocused: Boolean,
    val observedFullscreen: Boolean,
    val imeVisible: Boolean,
)
