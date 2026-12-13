package dev.tvbrowse.browser.debug

import android.view.KeyEvent
import android.view.Window
import androidx.activity.OnBackPressedCallback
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
                if (event.keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_CENTER ||
                    event.keyCode == KeyEvent.KEYCODE_MENU || event.keyCode == KeyEvent.KEYCODE_BACK
                ) {
                    lastKey = "${KeyEvent.keyCodeToString(event.keyCode)}:${event.action}"
                    consumed = handled
                }
                onKey(event)
                return handled
            }
        }
    }

    fun snapshot(): BrowserInputDiagnostics = readSnapshot(lastKey, consumed)

    /** Reads the single production callback's enabled state without installing another Back callback. */
    fun backCallbackEnabled(): Boolean {
        val accessor = activity.javaClass.getDeclaredMethod("getInputController").apply { isAccessible = true }
        val controller = accessor.invoke(activity)
        val field = controller.javaClass.getDeclaredField("backCallback").apply { isAccessible = true }
        return (field.get(controller) as OnBackPressedCallback).isEnabled
    }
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
