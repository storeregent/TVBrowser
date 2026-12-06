package dev.tvbrowse.browser.core.engine

import dev.tvbrowse.browser.core.engine.CrashDecision.LimitReached
import dev.tvbrowse.browser.core.engine.CrashDecision.Recover
import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-43 / P-11: at most two recoveries in a sliding 60 s window of a monotonic clock. */
class CrashLoopGuardTest {
    private var now = 0L
    private val guard = CrashLoopGuard(clock = { now })

    private fun crashAt(millis: Long): CrashDecision {
        now = millis
        return guard.onCrash()
    }

    @Test
    fun twoCrashesRecoverAndTheThirdInsideTheWindowReachesTheLimit() {
        assertEquals(Recover, crashAt(0))
        assertEquals(Recover, crashAt(1_000))
        assertEquals(LimitReached, crashAt(59_999))
    }

    @Test
    fun aCrashInTheSixtyFirstSecondRecoversAgain() {
        crashAt(0)
        crashAt(1_000)

        assertEquals(Recover, crashAt(61_000))
    }

    @Test
    fun aRecoveryLeavesTheWindowExactlySixtySecondsLater() {
        crashAt(0)
        crashAt(1_000)

        assertEquals(LimitReached, crashAt(59_999))
        // The recovery at 0 ms is 60 000 ms old now, so it no longer counts.
        assertEquals(Recover, crashAt(60_000))
    }

    @Test
    fun aClockThatDoesNotMoveNeverAllowsMoreThanTwoRecoveries() {
        val decisions = List(5) { crashAt(42_000) }

        assertEquals(listOf(Recover, Recover, LimitReached, LimitReached, LimitReached), decisions)
    }

    @Test
    fun crashesAtTheLimitDoNotExtendTheWindow() {
        crashAt(0)
        crashAt(10_000)
        crashAt(30_000)

        assertEquals(Recover, crashAt(60_000))
    }

    @Test
    fun resetForgetsEveryRecovery() {
        crashAt(0)
        crashAt(0)
        guard.reset()

        assertEquals(Recover, crashAt(0))
    }

    @Test
    fun theLimitsMatchFr43() {
        assertEquals(2, CrashLoopGuard.MAX_RECOVERIES)
        assertEquals(60_000L, CrashLoopGuard.WINDOW_MILLIS)
    }
}
