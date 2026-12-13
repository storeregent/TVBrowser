package dev.tvbrowse.browser.feature.browser

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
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
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.PageDirection
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.ui.EngineSurface
import dev.tvbrowse.browser.core.ui.PageFocusResult
import dev.tvbrowse.browser.core.ui.PageScrollUp

/** Page-mode callbacks keep the input owner decoupled from the ViewModel. */
data class PageModeCallbacks(
    val exitScroll: () -> Unit = {},
    val fallback: () -> Unit = {},
    val requestValid: (Long) -> Boolean = { true },
    val onInvalidBounds: () -> Unit = {},
)

internal data class PageTargetContext(val fullscreen: Boolean, val pageId: Long)

/**
 * Owns the Back callback stack on the OnBackPressedDispatcher (TECH_SPEC §3.4, §3.5, FD-7).
 * No other class registers Back callbacks. W1.1 has one callback, derived from [BackDecision]:
 * on Home it is disabled, so the system finishes the Activity.
 */
// The single input owner coordinates Back, page keys and the cursor's lifecycle.
@Suppress("TooManyFunctions", "LongParameterList")
class InputController(
    private val onBack: () -> Unit,
    private val onInput: () -> Unit = {},
    private val onMenu: () -> Unit = {},
    private val onFocusHud: () -> Unit = {},
    private val pageModeCallbacks: PageModeCallbacks = PageModeCallbacks(),
    private val onIdleTrace: (String, Long?, Boolean) -> Unit = { _, _, _ -> },
    private val horizontalWheelSign: () -> Int = { -1 },
    private val onTrace: ((String) -> Unit)? = null,
    private val onEdgeTrace: ((String) -> Unit)? = null,
) {
    internal fun trace(event: String) {
        onTrace?.invoke(event)
    }

    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private val longPressMillis by lazy { ViewConfiguration.getLongPressTimeout().toLong() }
    private val okPress by lazy { OkPressClassifier(longPressMillis) }
    private var initialDown: KeyEvent? = null
    private var deadline: Runnable? = null
    private var menuCaptured = false
    private val wakeKeys = mutableSetOf<Int>()
    private val scrollKeys = mutableSetOf<Int>()
    private var pageMode = PageInputMode.Cursor
    private var fullscreen = false
    private val idlePolicy = CursorIdlePolicy()
    private val hideCursor = Runnable {
        onIdleTrace("fired", idlePolicy.deadline(), false)
        if (idlePolicy.isExpired(SystemClock.uptimeMillis()) && cursor.hasHeldKeys) {
            restartIdleTimer("held")
        } else if (idlePolicy.isExpired(SystemClock.uptimeMillis())) {
            cursor.hideForIdle()
            idlePolicy.deactivate()
            onIdleTrace("hidden", null, false)
        } else {
            scheduleCursorHide("early-fire")
        }
    }
    private var cursorSurface: EngineSurface? = null
    private var focusPageId = 0L
    private var lastNativeDirection: Pair<PageDirection, Long>? = null
    internal var focusRect by mutableStateOf<PageFocusResult.Visible?>(null)
        private set
    private val focusQuery by lazy {
        FocusQueryCoordinator<PageFocusResult>(
            postFrame = { work -> Choreographer.getInstance().postFrameCallback { work() } },
            query = { callback ->
                val surface = cursorSurface
                if (surface == null) callback(PageFocusResult.Invalid) else surface.focusedElementBounds(callback)
            },
            onResult = ::onFocusBounds,
        )
    }
    private var topQueryGeneration = 0L
    private var topLastQuery = Long.MIN_VALUE
    private var topStopped = false
    private var freshTopPending = false
    var imeVisible by mutableStateOf(false)
        private set

    fun updateImeVisibility(visible: Boolean) {
        imeVisible = visible
    }
    private val wheelSign by lazy(horizontalWheelSign)
    private val cursor: CursorMotionSession by lazy {
        CursorMotionSession(
            ChoreographerCursorScheduler(),
            onMove = { x, y ->
                if (!cursor.atTopWall()) resetTopQuery()
                cursorSurface?.cursorHover(x, y)
            },
            onEdge = ::scrollAtEdge,
            horizontalSign = { wheelSign },
            onFreshTop = { x, y -> queryTop(x, y, fresh = true) },
        )
    }

    internal val cursorVisible: Boolean get() = cursor.visible

    internal fun cursorOverlayPosition(): CursorState = cursor.overlayPosition()

    internal fun updateCursorPage(
        surface: EngineSurface,
        geometry: CursorPageGeometry?,
        active: Boolean,
        mode: PageInputMode,
        target: PageTargetContext,
    ) {
        val fullscreen = target.fullscreen
        if (this.fullscreen != fullscreen) {
            this.fullscreen = fullscreen
            idlePolicy.setFullscreen(fullscreen)
            if (cursor.visible) scheduleCursorHide("fullscreen-change")
        }
        pageMode = mode
        val wasVisible = cursor.visible
        cursorSurface = surface
        if (focusPageId != target.pageId) lastNativeDirection = null
        focusPageId = target.pageId
        val focusActive = active && mode == PageInputMode.Focus && !fullscreen
        focusQuery.configure(focusActive, target.pageId)
        if (!focusActive) {
            focusRect = null
            lastNativeDirection = null
        }
        cursor.layout(geometry)
        cursor.setActive(active && mode == PageInputMode.Cursor)
        if (!wasVisible && cursor.visible) restartIdleTimer("visible")
        if (!cursor.visible && wasVisible) cancelIdleTimer()
    }

    internal fun endCursorPage() {
        focusQuery.configure(false, focusPageId)
        focusRect = null
        lastNativeDirection = null
        cursor.endPage()
        resetTopQuery()
        cancelIdleTimer()
        fullscreen = false
        idlePolicy.setFullscreen(false)
        cursorSurface = null
    }

    /** Schedule observation after native handling; an ordinary key alone cannot authorize fallback. */
    fun onNativePageKey(event: KeyEvent, allowed: Boolean) {
        val nativePage = allowed && pageKeyOwner(pageMode, PageKey.Direction) == PageKeyOwner.NativePage
        val direction = directionOf(event.keyCode)
        if (nativePage && event.action == KeyEvent.ACTION_DOWN && direction != null) {
            // Repeats share downTime with the original press: do not let a late callback for that press
            // authorize fallback after a later repeat has already been dispatched.
            lastNativeDirection = if (event.repeatCount == 0) direction to event.downTime else null
            focusQuery.invalidate(fromUnhandled = false, newKey = true)
        }
    }

    /** Only an unhandled callback for the latest native key and current page authorizes a fallback query. */
    internal fun onUnhandledDirection(event: EngineEvent.UnhandledDirection) {
        val matchesKey = lastNativeDirection == (event.direction to event.downTime)
        val currentKey = event.direction != PageDirection.Up && event.navigationId == focusPageId && matchesKey
        if (currentKey && pageModeCallbacks.requestValid(focusPageId)) {
            focusQuery.invalidate(fromUnhandled = true)
        }
    }

    private fun directionOf(keyCode: Int): PageDirection? = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP -> PageDirection.Up
        KeyEvent.KEYCODE_DPAD_DOWN -> PageDirection.Down
        KeyEvent.KEYCODE_DPAD_LEFT -> PageDirection.Left
        KeyEvent.KEYCODE_DPAD_RIGHT -> PageDirection.Right
        else -> null
    }

    internal fun onPageGeometryChanged() {
        focusQuery.invalidate(fromUnhandled = false)
    }

    private fun onFocusBounds(result: PageFocusResult, fromUnhandled: Boolean) {
        if (!pageModeCallbacks.requestValid(focusPageId)) return
        when (result) {
            is PageFocusResult.Visible -> focusRect = result
            PageFocusResult.None -> {
                focusRect = null
                if (shouldFallbackForFocus(fromUnhandled, result)) {
                    cursor.recenter()
                    pageModeCallbacks.fallback()
                }
            }
            PageFocusResult.Invalid -> {
                focusRect = null
                pageModeCallbacks.onInvalidBounds()
            }
        }
    }

    @Suppress("ReturnCount") // Each unavailable input prerequisite fails closed.
    private fun clickCursor(): Boolean {
        val page = cursorSurface ?: return false
        if (!page.hasPageFocus()) return false
        val point = cursor.localPosition() ?: return false
        onInput()
        page.cursorTap(point.first, point.second)
        return true
    }

    private fun scrollAtEdge(x: Float, y: Float, edge: CursorEdgeScroll) {
        val page = cursorSurface ?: return
        val verticalWheel = when {
            edge.vertical > 0 && !topStopped -> edge.vertical
            edge.vertical < 0 -> edge.vertical
            else -> 0
        }
        if (edge.vertical > 0) {
            if (verticalWheel > 0) page.cursorScroll(x, y, 0f, verticalWheel.toFloat())
            val queryDue = topQueryDue(topLastQuery, SystemClock.uptimeMillis())
            if (!freshTopPending && queryDue) queryTop(x, y, fresh = false)
        }
        dispatchEdgeWheels(page, x, y, edge, verticalWheel)
    }

    private fun dispatchEdgeWheels(
        page: EngineSurface,
        x: Float,
        y: Float,
        edge: CursorEdgeScroll,
        verticalWheel: Int,
    ) {
        val direction = horizontalCanScrollDirection(edge.horizontal, wheelSign)
        // Root canScroll cannot report nested carousels; an unconsumed wheel at a wall is a no-op.
        val rootCanScroll = if (onEdgeTrace != null && edge.horizontal != 0) page.canScroll(true, direction) else null
        val horizontal = edge.horizontal
        if (onEdgeTrace != null) {
            onEdgeTrace.invoke(
                "edge=$edge wheel=($horizontal,$verticalWheel) " +
                    "canScrollDir=$direction canScroll=${rootCanScroll ?: "not-queried"}",
            )
        }
        if (horizontal != 0 || edge.vertical < 0) {
            page.cursorScroll(x, y, horizontal.toFloat(), minOf(edge.vertical, 0).toFloat())
        }
    }

    private fun queryTop(x: Float, y: Float, fresh: Boolean) {
        val page = cursorSurface ?: return
        val generation = ++topQueryGeneration
        topLastQuery = SystemClock.uptimeMillis()
        freshTopPending = fresh
        val timeout = Runnable { finishTopQuery(page, generation, TopEdgeDecision.Timeout, fresh) }
        handler.postDelayed(timeout, TOP_QUERY_TIMEOUT_MS)
        page.canScrollUpAt(x, y) { answer ->
            handler.removeCallbacks(timeout)
            val decision = when (answer) {
                PageScrollUp.Yes -> TopEdgeDecision.CanScroll
                PageScrollUp.No -> TopEdgeDecision.AtTop
                PageScrollUp.Unknown -> TopEdgeDecision.Unknown
            }
            finishTopQuery(page, generation, decision, fresh)
        }
    }

    private fun finishTopQuery(page: EngineSurface, generation: Long, result: TopEdgeDecision, fresh: Boolean) {
        if (generation != topQueryGeneration || page !== cursorSurface) return
        topQueryGeneration += 1 // Ignore a late callback after the timeout.
        freshTopPending = false
        if (!cursor.atTopWall()) return
        val rootCanScroll = page.canScroll(horizontal = false, direction = -1)
        topStopped = shouldStopWheel(result, rootCanScroll)
        if (shouldRevealHud(result, rootCanScroll, fresh)) onFocusHud()
    }

    private fun resetTopQuery() {
        topQueryGeneration += 1
        topLastQuery = Long.MIN_VALUE
        topStopped = false
        freshTopPending = false
    }

    /** Waking consumes both halves of the first D-pad key, without moving or clicking. */
    @Suppress("ReturnCount") // Captured releases and the first waking down must be handled independently.
    fun handleCursorWake(event: KeyEvent, allowed: Boolean): Boolean {
        if (event.action == KeyEvent.ACTION_UP && wakeKeys.remove(event.keyCode)) return true
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (event.keyCode in wakeKeys) return true
        if (!allowed || pageMode != PageInputMode.Cursor) return false
        if (event.repeatCount != 0 || event.keyCode !in DPAD_KEYS) return false
        if (!cursor.wake()) return false
        wakeKeys.add(event.keyCode)
        restartIdleTimer("wake")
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

    private fun restartIdleTimer(reason: String) {
        idlePolicy.activate(SystemClock.uptimeMillis())
        scheduleCursorHide("restart:$reason")
    }

    private fun scheduleCursorHide(reason: String) {
        handler.removeCallbacks(hideCursor)
        val delay = idlePolicy.remaining(SystemClock.uptimeMillis())
        val posted = delay != null && handler.postDelayed(hideCursor, delay)
        onIdleTrace(reason, idlePolicy.deadline(), posted)
    }

    private fun cancelIdleTimer() {
        idlePolicy.deactivate()
        handler.removeCallbacks(hideCursor)
        onIdleTrace("cancel", null, false)
    }

    /** Scroll mode uses one viewport-relative step per fresh key press; repeat events never duplicate it. */
    @Suppress("ReturnCount") // Key-up and repeat paths must never produce an additional page scroll.
    fun handleScrollKey(event: KeyEvent, allowed: Boolean): Boolean {
        if (event.action == KeyEvent.ACTION_UP && scrollKeys.remove(event.keyCode)) return true
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (event.keyCode in scrollKeys) return true
        if (!allowed || pageKeyOwner(pageMode, PageKey.Direction) != PageKeyOwner.Scroll ||
            event.keyCode !in DIRECTION_KEYS
        ) {
            return false
        }
        if (event.repeatCount != 0) return true
        val horizontal = event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT || event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
        val direction = if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP || event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            -1
        } else {
            1
        }
        scrollKeys.add(event.keyCode)
        cursorSurface?.scrollPage(horizontal, direction)
        return true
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
        val handled = when (event.action) {
            KeyEvent.ACTION_DOWN -> cursor.key(
                key,
                down = true,
                repeat = event.repeatCount > 0,
                allowed = allowed && pageMode == PageInputMode.Cursor,
            )
            KeyEvent.ACTION_UP -> cursor.key(key, down = false, repeat = false, allowed = allowed)
            else -> false
        }
        return handled || (allowed && pageMode == PageInputMode.Cursor)
    }

    /**
     * Defer OK on the page or HUD until key-up or the system deadline. A short press replays the original
     * native DOWN/UP pair to the HUD, or clicks at the cursor on a page; a long press never reaches either.
     * The IME and modal dialogs bypass this path. Copies preserve device, source, scan code and timing.
     */
    fun handlePageKey(
        event: KeyEvent,
        captureAllowed: () -> Boolean,
        hudAllowed: () -> Boolean,
        cursorAllowed: () -> Boolean,
        replay: (KeyEvent) -> Unit,
    ): Boolean = when {
        event.keyCode == KeyEvent.KEYCODE_MENU -> handleMenuKey(event, hudAllowed())
        event.keyCode != KeyEvent.KEYCODE_DPAD_CENTER -> false
        event.action == KeyEvent.ACTION_DOWN && initialDown == null && captureAllowed() -> {
            initialDown = KeyEvent(event)
            okPress.down(SystemClock.uptimeMillis())
            scheduleDeadline(hudAllowed)
            true
        }
        initialDown == null -> false
        else -> handlePendingOk(event, captureAllowed, hudAllowed, cursorAllowed, replay)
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
        hudAllowed: () -> Boolean,
        cursorAllowed: () -> Boolean,
        replay: (KeyEvent) -> Unit,
    ): Boolean = when (event.action) {
        KeyEvent.ACTION_DOWN -> {
            // A fresh down with a new downTime means the preceding up was lost.
            if (event.repeatCount == 0 && event.downTime != initialDown?.downTime) {
                clearPress()
                handlePageKey(event, captureAllowed, hudAllowed, cursorAllowed, replay)
            } else {
                okPress.down(SystemClock.uptimeMillis())
                true
            }
        }
        KeyEvent.ACTION_UP -> finishOk(event, captureAllowed, hudAllowed, cursorAllowed, replay)
        else -> false
    }

    private fun finishOk(
        event: KeyEvent,
        captureAllowed: () -> Boolean,
        hudAllowed: () -> Boolean,
        cursorAllowed: () -> Boolean,
        replay: (KeyEvent) -> Unit,
    ): Boolean {
        val result = okPress.up(SystemClock.uptimeMillis())
        if (result == OkPressResult.OpenMenu && hudAllowed()) onMenu()
        if (result == OkPressResult.Replay && captureAllowed()) {
            when {
                cursorAllowed() && pageKeyOwner(pageMode, PageKey.ShortOk) == PageKeyOwner.Cursor -> clickCursor()
                cursorAllowed() && pageKeyOwner(pageMode, PageKey.ShortOk) == PageKeyOwner.CursorRestore ->
                    pageModeCallbacks.exitScroll()
                else -> {
                    initialDown?.let(replay)
                    replay(KeyEvent(event))
                }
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
            scheduleCursorHide("restart:input")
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
        scrollKeys.clear()
        backCallback.remove()
    }

    fun render(decision: BackDecision) {
        backCallback.isEnabled = decision == BackDecision.AppHandles
    }

    private companion object {
        const val TOP_QUERY_TIMEOUT_MS = 150L
        val DIRECTION_KEYS = setOf(
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT,
        )
        val DPAD_KEYS = DIRECTION_KEYS + KeyEvent.KEYCODE_DPAD_CENTER
    }
}
