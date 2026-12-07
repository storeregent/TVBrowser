package dev.tvbrowse.browser.core.engine

/** A clock that never jumps: `SystemClock.elapsedRealtime()` in the app, a fake clock in tests (P-11). */
fun interface MonotonicClock {
    fun elapsedMillis(): Long
}

/** What to do after a renderer crash (FR-43). */
enum class CrashDecision {
    /** Recreate the WebView and reload the last real URL. */
    Recover,

    /** Too many crashes in the window: show the recovery-limit message instead of recovering again. */
    LimitReached,
}

/**
 * FR-43 crash-loop guard: at most [maxRecoveries] recoveries in a sliding window of [windowMillis], measured
 * with a monotonic clock, never the wall clock (P-11). A recovery counts while it is less than [windowMillis]
 * old. Used on the main thread only (by `WebViewProcessOwner`).
 */
class CrashLoopGuard(
    private val clock: MonotonicClock,
    private val maxRecoveries: Int = MAX_RECOVERIES,
    private val windowMillis: Long = WINDOW_MILLIS,
) {
    private var recoveries: List<Long> = emptyList()

    fun onCrash(): CrashDecision {
        val now = clock.elapsedMillis()
        val recent = recoveries.filter { now - it < windowMillis }
        return if (recent.size < maxRecoveries) {
            recoveries = recent + now
            CrashDecision.Recover
        } else {
            recoveries = recent
            CrashDecision.LimitReached
        }
    }

    /** Forgets every recovery (debug test hooks only, so that instrumented tests do not depend on each other). */
    fun reset() {
        recoveries = emptyList()
    }

    companion object {
        const val MAX_RECOVERIES = 2
        const val WINDOW_MILLIS = 60_000L
    }
}
