package dev.tvbrowse.browser.feature.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.tvbrowse.browser.core.engine.CursorDirection
import dev.tvbrowse.browser.core.engine.CursorPhysics
import dev.tvbrowse.browser.core.engine.CursorState

/** Private movement machinery owned by InputController. All methods run on the UI thread. */
// A session owns key state, geometry, movement, frame scheduling and cursor visibility together.
@Suppress("TooManyFunctions")
internal class CursorMotionSession(
    scheduler: CursorFrameScheduler,
    private val onMove: (Float, Float) -> Unit = { _, _ -> },
    private val onEdge: (Float, Float, CursorEdgeScroll) -> Unit = { _, _, _ -> },
    private val horizontalSign: () -> Int = { -1 },
    private val onFreshTop: (Float, Float) -> Unit = { _, _ -> },
    private val nowNanos: () -> Long = System::nanoTime,
) {
    var position by mutableStateOf(CursorState(0.0, 0.0))
        private set
    var visible by mutableStateOf(false)
        private set
    private var geometry: CursorPageGeometry? = null
    var active = false
        private set
    private var initialized = false
    private var userHidden = false
    private var lastEdgeNanos: Long? = null
    private val keys = CursorHeldKeys()
    private val captured = mutableSetOf<CursorKey>()
    private val frames = CursorFrameDriver(scheduler) { nanos ->
        if (!active || geometry == null || !position.needsFrame) {
            false
        } else {
            update(nanos)
            scrollAtEdge(nanos)
            position.needsFrame
        }
    }

    fun layout(next: CursorPageGeometry?) {
        if (next == null) {
            geometry = null
            hide()
            return
        }
        if (geometry == next) return
        geometry = next
        val bounds = next.safeBounds()
        position = if (!initialized) {
            initialized = true
            next.center()
        } else {
            position.copy(
                x = position.x.coerceIn(bounds.left, bounds.right),
                y = position.y.coerceIn(bounds.top, bounds.bottom),
            )
        }
        visible = active && !userHidden
        if (visible) notifyPosition()
    }

    fun setActive(enabled: Boolean) {
        if (active == enabled) return
        active = enabled
        if (enabled) {
            visible = geometry != null && !userHidden
            if (visible) notifyPosition()
        } else {
            hide()
        }
    }

    fun recenter() {
        val current = geometry ?: return
        userHidden = false
        position = current.center()
        if (active) {
            visible = true
            notifyPosition()
        }
    }

    fun endPage() {
        active = false
        hide()
        geometry = null
        initialized = false
        userHidden = false
    }

    val hasHeldKeys: Boolean get() = keys.anyPressed

    fun hideForIdle() {
        if (!active || geometry == null) return
        userHidden = true
        hide()
    }

    /** The waking key is consumed by the owner and must not move the cursor or reach the page. */
    fun wake(): Boolean {
        if (!active || geometry == null || !userHidden) return false
        userHidden = false
        visible = true
        notifyPosition()
        return true
    }

    /** Consume a captured up even if a dialog or another screen appeared while the key was held. */
    @Suppress("ReturnCount") // Captured releases and invalid input must each leave without changing the held set.
    fun key(key: CursorKey, down: Boolean, repeat: Boolean, allowed: Boolean): Boolean {
        if (!down) {
            if (!captured.remove(key)) return false
            if (keys.up(key) && active && geometry != null) advance(nowNanos())
            return true
        }
        if (key in captured) return true
        if (!allowed || !active) return false
        if (!visible || geometry == null) return false
        if (repeat) return true
        captured.add(key)
        notifyFreshTop(key)
        if (keys.down(key, repeat = false)) advance(nowNanos())
        return true
    }

    private fun notifyFreshTop(key: CursorKey) {
        if (key == CursorKey.Up && atTopWall()) localPosition()?.let { onFreshTop(it.first, it.second) }
    }

    @Suppress("ReturnCount") // Inactive, hidden, or unlaid-out surfaces cannot be injection targets.
    fun localPosition(): Pair<Float, Float>? {
        if (!active || !visible) return null
        val page = geometry ?: return null
        return page.localX(position.x).toFloat() to page.localY(position.y).toFloat()
    }

    fun atTopWall(): Boolean = active && visible && geometry?.let { position.y <= it.safeBounds().top } == true

    fun overlayPosition(): CursorState {
        val screen = position
        val current = geometry ?: return screen
        return screen.copy(x = current.overlayX(screen.x), y = current.overlayY(screen.y))
    }

    private fun advance(nanos: Long) {
        update(nanos)
        if (position.needsFrame) frames.start() else frames.stop()
    }

    private fun update(nanos: Long) {
        val current = geometry ?: return
        val timestamp = maxOf(nanos, position.lastFrameNanos ?: nanos)
        val previous = position
        position = CursorPhysics.step(previous, keys.direction, timestamp, current.safeBounds())
        if (position.x != previous.x || position.y != previous.y) notifyPosition()
    }

    private fun scrollAtEdge(nanos: Long) {
        val current = geometry ?: return
        val edge = edgeScroll(position.x, position.y, current.safeBounds(), keys.direction, horizontalSign())
        if (edge == CursorEdgeScroll(0, 0)) {
            lastEdgeNanos = null
            return
        }
        val last = lastEdgeNanos
        if (last == null || nanos - last >= EDGE_INTERVAL_NANOS) {
            lastEdgeNanos = nanos
            localPosition()?.let { onEdge(it.first, it.second, edge) }
        }
    }

    private fun notifyPosition() {
        localPosition()?.let { onMove(it.first, it.second) }
    }

    private fun hide() {
        visible = false
        lastEdgeNanos = null
        keys.clear()
        frames.stop()
        position = position.copy(vx = 0.0, vy = 0.0, held = CursorDirection(0, 0), lastFrameNanos = null, heldNanos = 0)
    }

    private companion object {
        const val EDGE_INTERVAL_NANOS = 50_000_000L
    }
}
