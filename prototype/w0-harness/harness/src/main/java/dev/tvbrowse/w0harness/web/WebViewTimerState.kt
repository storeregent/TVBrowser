package dev.tvbrowse.w0harness.web

/** Pure process-wide timer intent. paused includes a pending pause; only a
 * successful native resume clears it. Destroying all handles does not reset it.
 */
class WebViewTimerState {
    enum class Action { PAUSE, RESUME }
    var paused = false
        private set
    var resumed = false
        private set
    var pending: Action? = null
        private set

    fun pause(live: Int): Action? {
        resumed = false
        paused = true
        pending = Action.PAUSE
        return pending.takeIf { live > 0 }
    }
    fun resume(live: Int): Action? {
        resumed = true
        pending = Action.RESUME
        return pending.takeIf { live > 0 }
    }
    // onPause precedes onStop: do not fulfill a deferred resume in that gap.
    fun notResumed() { resumed = false }
    fun created(): Action? = when {
        resumed && pending == Action.RESUME -> Action.RESUME
        !resumed && pending == Action.PAUSE -> Action.PAUSE
        else -> null
    }
    fun applied(action: Action) {
        check(action == pending)
        paused = action == Action.PAUSE
        pending = null
    }
}
