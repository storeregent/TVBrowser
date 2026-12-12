package dev.tvbrowse.browser.feature.browser

/** Monotonic-time idle policy; scheduling and actual visibility remain owned by InputController. */
internal class CursorIdlePolicy {
    private var lastInput: Long? = null
    private var fullscreen = false

    fun activate(now: Long) { lastInput = now }
    fun deactivate() { lastInput = null }
    fun input(now: Long) { if (lastInput != null) lastInput = now }
    fun setFullscreen(value: Boolean) {
        fullscreen = value
    }
    fun deadline(): Long? = lastInput?.let { it + timeout }
    fun remaining(now: Long): Long? = lastInput?.let { last ->
        (timeout - (now - last).coerceAtLeast(0L)).coerceAtLeast(0L)
    }
    fun isExpired(now: Long): Boolean = remaining(now) == 0L

    private val timeout: Long get() = if (fullscreen) FULLSCREEN_MS else IDLE_MS

    private companion object {
        const val IDLE_MS = 3_500L
        const val FULLSCREEN_MS = 1_500L
    }
}
