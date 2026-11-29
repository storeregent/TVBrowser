package dev.tvbrowse.w0harness.util

/** Pure key-stream reducer. Numeric constants are stable Android KeyEvent values;
 * no Android classes/clock/HUD state are needed for the JVM decision tests. */
object LongOkPolicy {
    const val THRESHOLD_MS = 600L
    private const val DOWN = 0
    private const val UP = 1
    enum class Action { PASS, BUFFER_DOWN, REPLAY_SHORT_PRESS, CONSUME_REPEAT, CONSUME_UP, TOGGLE_HUD }
    data class Press(val keyCode: Int, val downTimeMs: Long, val buffered: Boolean, val toggled: Boolean = false)
    data class Result(val press: Press?, val action: Action, val durationMs: Long = 0)

    fun isOkKey(keyCode: Int) = keyCode == 23 || keyCode == 66 || keyCode == 160

    fun reduce(
        press: Press?, keyCode: Int, action: Int, repeatCount: Int,
        downTimeMs: Long, eventTimeMs: Long, inBrowser: Boolean, canceled: Boolean = false, longPressFlag: Boolean = false,
    ): Result {
        if (!isOkKey(keyCode)) return Result(press, Action.PASS)
        val matches = press != null && press.keyCode == keyCode && press.downTimeMs == downTimeMs
        val duration = (eventTimeMs - downTimeMs).coerceAtLeast(0)
        if (action == DOWN) {
            if (repeatCount == 0 && !matches) return Result(Press(keyCode, downTimeMs, buffered = inBrowser),
                if (inBrowser) Action.BUFFER_DOWN else Action.PASS)
            // A flag/repeat without its matching initial DOWN cannot toggle.
            if (matches && press!!.buffered && !press.toggled && inBrowser && !canceled &&
                (duration >= THRESHOLD_MS || longPressFlag)) {
                return Result(press.copy(toggled = true), Action.TOGGLE_HUD, duration)
            }
            return Result(press, Action.CONSUME_REPEAT)
        }
        if (action == UP && matches) {
            val decision = when {
                !press!!.buffered -> Action.PASS
                press.toggled || canceled || !inBrowser -> Action.CONSUME_UP
                // No qualifying held repeat: a long release must not replay an
                // initial DOWN into the page/HUD, and must not toggle on release.
                duration >= THRESHOLD_MS -> Action.CONSUME_UP
                else -> Action.REPLAY_SHORT_PRESS
            }
            return Result(null, decision, duration)
        }
        return Result(press, Action.PASS)
    }
}
