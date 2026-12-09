package dev.tvbrowse.browser.feature.browser

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PassiveHudTimerTest {
    @Test
    fun hidesOnlyAfterTheVisiblePageDeadline() = runTest {
        var hides = 0
        val timer = PassiveHudTimer(this, 3_500)
        timer.schedule { hides++ }
        advanceTimeBy(3_499)
        runCurrent()
        assertEquals(0, hides)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(1, hides)
    }

    @Test
    fun restartingCancelsTheOldDeadlineAndCancelLeavesNoOrphans() = runTest {
        var hides = 0
        val timer = PassiveHudTimer(this, 3_500)
        timer.schedule { hides++ }
        advanceTimeBy(2_000)
        timer.schedule { hides++ }
        advanceTimeBy(1_500)
        runCurrent()
        assertEquals(0, hides)
        timer.cancel()
        advanceTimeBy(10_000)
        runCurrent()
        assertEquals(0, hides)
    }
}
