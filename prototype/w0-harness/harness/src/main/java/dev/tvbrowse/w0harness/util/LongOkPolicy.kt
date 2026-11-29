package dev.tvbrowse.w0harness.util

/** Pure key-stream reducer. Numeric constants are stable Android KeyEvent values;
 * no Android classes/clock/HUD state are needed for the JVM decision tests. */
object LongOkPolicy {
    const val THRESHOLD_MS = 600L
    private const val DOWN = 0
    private const val UP = 1
    enum class Action { PASS, BUFFER_DOWN, REPLAY_SHORT_PRESS, CONSUME_REPEAT, CONSUME_UP, TOGGLE_HUD }
    data class Press(val keyCode: Int, val downTimeMs: Long, val buffered: Boolean, val longestDurationMs: Long = 0)
    data class Result(val press: Press?, val action: Action, val durationMs: Long = 0)

    fun isOkKey(keyCode: Int) = keyCode == 23 || keyCode == 66 || keyCode == 160

    fun reduce(
        press: Press?, keyCode: Int, action: Int, repeatCount: Int,
        downTimeMs: Long, eventTimeMs: Long, inBrowser: Boolean, canceled: Boolean = false,
    ): Result {
        if (!isOkKey(keyCode)) return Result(press, Action.PASS)
        val matches = press != null && press.keyCode == keyCode && press.downTimeMs == downTimeMs
        val duration = (eventTimeMs - downTimeMs).coerceAtLeast(0)
        if (action == DOWN) {
            if (repeatCount == 0) return Result(Press(keyCode, downTimeMs, buffered = inBrowser),
                if (inBrowser) Action.BUFFER_DOWN else Action.PASS)
            // Consume *all* repeat DOWNs, but only a matching initial DOWN can
            // establish a held press. In particular a stray repeat cannot toggle.
            val updated = if (matches) press!!.copy(longestDurationMs = maxOf(press.longestDurationMs, duration)) else press
            return Result(updated, Action.CONSUME_REPEAT)
        }
        if (action == UP && matches) {
            // API 34 `input keyevent --longpress` gives the repeat a later event
            // time but reuses the initial event time on UP. Retain the greatest
            // observed duration; do not trust FLAG_LONG_PRESS or a wall-clock delay.
            val heldMs = maxOf(duration, press!!.longestDurationMs)
            val decision = when {
                !press.buffered -> Action.PASS
                canceled || !inBrowser -> Action.CONSUME_UP
                heldMs >= THRESHOLD_MS -> Action.TOGGLE_HUD
                else -> Action.REPLAY_SHORT_PRESS
            }
            return Result(null, decision, heldMs)
        }
        return Result(press, Action.PASS)
    }
}
