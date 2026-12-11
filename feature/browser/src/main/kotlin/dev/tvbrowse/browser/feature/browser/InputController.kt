package dev.tvbrowse.browser.feature.browser

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.activity.OnBackPressedCallback
import androidx.activity.OnBackPressedDispatcher
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.LifecycleOwner
import dev.tvbrowse.browser.core.engine.CursorState
import dev.tvbrowse.browser.core.ui.EngineSurface

/**
 * Owns the Back callback stack on the OnBackPressedDispatcher (TECH_SPEC §3.4, §3.5, FD-7).
 * No other class registers Back callbacks. W1.1 has one callback, derived from [BackDecision]:
 * on Home it is disabled, so the system finishes the Activity.
 */
// The single input owner coordinates Back, page keys and the cursor's lifecycle.
@Suppress("TooManyFunctions")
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
    private val wakeKeys = mutableSetOf<Int>()
    private val idlePolicy = CursorIdlePolicy()
    private val hideCursor = Runnable {
        if (idlePolicy.isExpired(SystemClock.uptimeMillis()) && cursor.hasHeldKeys) {
            restartIdleTimer()
        } else if (idlePolicy.isExpired(SystemClock.uptimeMillis())) {
            cursor.hideForIdle()
            idlePolicy.deactivate()
        } else {
            scheduleCursorHide()
        }
    }
    private var cursorSurface: EngineSurface? = null
    var imeVisible by mutableStateOf(false)
        private set

    fun setImeVisible(visible: Boolean) {
        imeVisible = visible
    }
    private val cursor by lazy {
        CursorMotionSession(ChoreographerCursorScheduler(), onMove = { x, y -> cursorSurface?.cursorHover(x, y) })
    }

    internal val cursorVisible: Boolean get() = cursor.visible

    internal fun cursorOverlayPosition(): CursorState = cursor.overlayPosition()

    internal fun updateCursorPage(surface: EngineSurface, geometry: CursorPageGeometry?, active: Boolean) {
        val wasVisible = cursor.visible
        cursorSurface = surface
        cursor.layout(geometry)
        cursor.setActive(active)
        if (!wasVisible && cursor.visible) restartIdleTimer()
        if (!cursor.visible && wasVisible) cancelIdleTimer()
    }

    internal fun endCursorPage() {
        cursor.endPage()
        cancelIdleTimer()
        cursorSurface = null
    }

    private fun clickCursor(): Boolean {
        val page = cursorSurface ?: return false
        if (!page.hasPageFocus()) return false
        val point = cursor.localPosition() ?: return false
        onInput()
        page.cursorTap(point.first, point.second)
        return true
    }

    /** Waking consumes both halves of the first D-pad key, without moving or clicking. */
    fun handleCursorWake(event: KeyEvent, allowed: Boolean): Boolean {
        if (event.action == KeyEvent.ACTION_UP && wakeKeys.remove(event.keyCode)) return true
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (event.keyCode in wakeKeys) return true
        if (!allowed || event.repeatCount != 0 || event.keyCode !in DPAD_KEYS) return false
        if (!cursor.wake()) return false
        wakeKeys.add(event.keyCode)
        restartIdleTimer()
        return true
    }

    /** Only Activity-dispatched mouse events reach this method; synthetic events go directly to WebView. */
    fun onPointerEvent(event: MotionEvent) {
        onUserInput()
        if (event.isFromSource(InputDevice.SOURCE_MOUSE)) {
            cursor.hideForIdle()
            cancelIdleTimer()
        }
    }

    private fun restartIdleTimer() {
        idlePolicy.activate(SystemClock.uptimeMillis())
        scheduleCursorHide()
    }

    private fun scheduleCursorHide() {
        handler.removeCallbacks(hideCursor)
        idlePolicy.remaining(SystemClock.uptimeMillis())?.let { handler.postDelayed(hideCursor, it) }
    }

    private fun cancelIdleTimer() {
        idlePolicy.deactivate()
        handler.removeCallbacks(hideCursor)
    }

    /** Page-only directions are consumed; OS repeats do not alter the held-key set. */
    fun handleCursorKey(event: KeyEvent, allowed: Boolean): Boolean {
        val key = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> CursorKey.Up
            KeyEvent.KEYCODE_DPAD_DOWN -> CursorKey.Down
            KeyEvent.KEYCODE_DPAD_LEFT -> CursorKey.Left
            KeyEvent.KEYCODE_DPAD_RIGHT -> CursorKey.Right
            else -> return false
        }
        return when (event.action) {
            KeyEvent.ACTION_DOWN -> cursor.key(key, down = true, repeat = event.repeatCount > 0, allowed = allowed)
            KeyEvent.ACTION_UP -> cursor.key(key, down = false, repeat = false, allowed = allowed)
            else -> false
        }
    }

    /**
     * Defer OK on the page or HUD until key-up or the system deadline. A short press replays the original
     * native DOWN/UP pair to the HUD, or clicks at the cursor on a page; a long press never reaches either.
     * The IME and modal dialogs bypass this path. Copies preserve device, source, scan code and timing.
     */
    fun handlePageKey(
        event: KeyEvent,
        captureAllowed: () -> Boolean,
        cursorAllowed: () -> Boolean,
        replay: (KeyEvent) -> Unit,
    ): Boolean = when {
        event.keyCode == KeyEvent.KEYCODE_MENU -> handleMenuKey(event, captureAllowed())
        event.keyCode != KeyEvent.KEYCODE_DPAD_CENTER -> false
        event.action == KeyEvent.ACTION_DOWN && initialDown == null && captureAllowed() -> {
            initialDown = KeyEvent(event)
            okPress.down(SystemClock.uptimeMillis())
            scheduleDeadline(captureAllowed)
            true
        }
        initialDown == null -> false
        else -> handlePendingOk(event, captureAllowed, cursorAllowed, replay)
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

    private fun handlePendingOk(
        event: KeyEvent,
        captureAllowed: () -> Boolean,
        cursorAllowed: () -> Boolean,
        replay: (KeyEvent) -> Unit,
    ): Boolean = when (event.action) {
        KeyEvent.ACTION_DOWN -> {
            // A fresh down with a new downTime means the preceding up was lost.
            if (event.repeatCount == 0 && event.downTime != initialDown?.downTime) {
                clearPress()
                handlePageKey(event, captureAllowed, cursorAllowed, replay)
            } else {
                okPress.down(SystemClock.uptimeMillis())
                true
            }
        }
        KeyEvent.ACTION_UP -> finishOk(event, captureAllowed, cursorAllowed, replay)
        else -> false
    }

    private fun finishOk(
        event: KeyEvent,
        captureAllowed: () -> Boolean,
        cursorAllowed: () -> Boolean,
        replay: (KeyEvent) -> Unit,
    ): Boolean {
        val result = okPress.up(SystemClock.uptimeMillis())
        if (result == OkPressResult.OpenMenu && captureAllowed()) onMenu()
        if (result == OkPressResult.Replay && captureAllowed()) {
            if (cursorAllowed()) {
                clickCursor()
            } else {
                initialDown?.let(replay)
                replay(KeyEvent(event))
            }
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
    fun onUserInput() {
        onInput()
        if (cursor.visible) {
            idlePolicy.input(SystemClock.uptimeMillis())
            scheduleCursorHide()
        }
    }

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
        endCursorPage()
        if (initialDown != null) clearPress()
        menuCaptured = false
        wakeKeys.clear()
        backCallback.remove()
    }

    fun render(decision: BackDecision) {
        backCallback.isEnabled = decision == BackDecision.AppHandles
    }
    private companion object {
        val DPAD_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_CENTER,
        )
    }

}
