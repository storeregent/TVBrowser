package dev.tvbrowse.browser.feature.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dev.tvbrowse.browser.core.engine.CursorDirection
import dev.tvbrowse.browser.core.engine.CursorPhysics
import dev.tvbrowse.browser.core.engine.CursorState

/** Private movement machinery owned by InputController. All methods run on the UI thread. */
internal class CursorMotionSession(
    scheduler: CursorFrameScheduler,
    private val onMove: (Float, Float) -> Unit = { _, _ -> },
    private val nowNanos: () -> Long = System::nanoTime,
) {
    var position by mutableStateOf(CursorState(0.0, 0.0))
        private set
    var visible by mutableStateOf(false)
        private set
    private var geometry: CursorPageGeometry? = null
    private var active = false
    private var initialized = false
    private var userHidden = false
    private val keys = CursorHeldKeys()
    private val captured = mutableSetOf<CursorKey>()
    private val frames = CursorFrameDriver(scheduler) { nanos ->
        if (!active || geometry == null) {
            false
        } else {
            update(nanos)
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

    fun endPage() {
        active = false
        hide()
        geometry = null
        initialized = false
        userHidden = false
    }

    val hasHeldKeys: Boolean get() = keys.direction != CursorDirection(0, 0)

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
        if (keys.down(key, repeat = false)) advance(nowNanos())
        return true
    }

    fun localPosition(): Pair<Float, Float>? {
        if (!active || !visible) return null
        val page = geometry ?: return null
        return page.localX(position.x).toFloat() to page.localY(position.y).toFloat()
    }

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

    private fun notifyPosition() {
        localPosition()?.let { onMove(it.first, it.second) }
    }

    private fun hide() {
        visible = false
        keys.clear()
        frames.stop()
        position = position.copy(vx = 0.0, vy = 0.0, held = CursorDirection(0, 0), lastFrameNanos = null, heldNanos = 0)
    }
}
