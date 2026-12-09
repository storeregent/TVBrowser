package dev.tvbrowse.browser.feature.browser

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import android.view.ViewConfiguration
import androidx.activity.OnBackPressedCallback
import androidx.activity.OnBackPressedDispatcher
import androidx.annotation.VisibleForTesting
import androidx.lifecycle.LifecycleOwner

/**
 * Owns the Back callback stack on the OnBackPressedDispatcher (TECH_SPEC §3.4, §3.5, FD-7).
 * No other class registers Back callbacks. W1.1 has one callback, derived from [BackDecision]:
 * on Home it is disabled, so the system finishes the Activity.
 */
class InputController(
    private val onBack: () -> Unit,
    private val onInput: () -> Unit = {},
    private val onMenu: () -> Unit = {},
) {
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val longPressMillis by lazy { ViewConfiguration.getLongPressTimeout().toLong() }
    private val okPress by lazy { OkPressClassifier(longPressMillis) }
    private var initialDown: KeyEvent? = null
    private var deadline: Runnable? = null
    private var menuCaptured = false

    /**
     * Defer OK on the page or HUD until key-up or the system deadline. A short press replays the original
     * native DOWN/UP pair to the original dispatcher; a long press never reaches the focused button or page.
     * The IME and modal dialogs bypass this path. Copies preserve device, source, scan code and timing.
     */
    fun handlePageKey(event: KeyEvent, captureAllowed: () -> Boolean, replay: (KeyEvent) -> Unit): Boolean = when {
        event.keyCode == KeyEvent.KEYCODE_MENU -> handleMenuKey(event, captureAllowed())
        event.keyCode != KeyEvent.KEYCODE_DPAD_CENTER -> false
        event.action == KeyEvent.ACTION_DOWN && initialDown == null && captureAllowed() -> {
            initialDown = KeyEvent(event)
            okPress.down(SystemClock.uptimeMillis())
            scheduleDeadline(captureAllowed)
            true
        }
        initialDown == null -> false
        else -> handlePendingOk(event, captureAllowed, replay)
    }

    private fun handleMenuKey(event: KeyEvent, captureAllowed: Boolean): Boolean = when {
        event.action == KeyEvent.ACTION_DOWN && captureAllowed -> {
            if (!menuCaptured && event.repeatCount == 0) onMenu()
            menuCaptured = true
            true
        }
        event.action == KeyEvent.ACTION_UP && menuCaptured -> {
            menuCaptured = false
            true
        }
        else -> false
    }

    private fun handlePendingOk(event: KeyEvent, captureAllowed: () -> Boolean, replay: (KeyEvent) -> Unit): Boolean =
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                // A fresh down with a new downTime means the preceding up was lost.
                if (event.repeatCount == 0 && event.downTime != initialDown?.downTime) {
                    clearPress()
                    handlePageKey(event, captureAllowed, replay)
                } else {
                    okPress.down(SystemClock.uptimeMillis())
                    true
                }
            }
            KeyEvent.ACTION_UP -> finishOk(event, captureAllowed, replay)
            else -> false
        }

    private fun finishOk(event: KeyEvent, captureAllowed: () -> Boolean, replay: (KeyEvent) -> Unit): Boolean {
        val result = okPress.up(SystemClock.uptimeMillis())
        if (result == OkPressResult.OpenMenu && captureAllowed()) onMenu()
        if (result == OkPressResult.Replay && captureAllowed()) {
            initialDown?.let(replay)
            replay(KeyEvent(event))
        }
        clearPress()
        return true
    }

    private fun scheduleDeadline(captureAllowed: () -> Boolean) {
        val action = Runnable {
            if (captureAllowed() && okPress.timeout(SystemClock.uptimeMillis()) == OkPressResult.OpenMenu) onMenu()
        }
        deadline = action
        handler.postDelayed(action, longPressMillis)
    }

    private fun clearPress() {
        deadline?.let(handler::removeCallbacks)
        deadline = null
        initialDown = null
        okPress.cancel()
    }

    /** Observe user input without consuming it or registering an additional Back callback. */
    fun onUserInput() = onInput()

    @VisibleForTesting
    internal val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            onBack()
        }
    }

    fun attach(dispatcher: OnBackPressedDispatcher, owner: LifecycleOwner) {
        dispatcher.addCallback(owner, backCallback)
    }

    fun detach() {
        if (initialDown != null) clearPress()
        menuCaptured = false
        backCallback.remove()
    }

    fun render(decision: BackDecision) {
        backCallback.isEnabled = decision == BackDecision.AppHandles
    }
}
