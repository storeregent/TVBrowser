package dev.tvbrowse.browser.feature.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorIdlePolicyTest {
    @Test
    fun hidesAtDeadlineAndActivityRestartsTimer() {
        val policy = CursorIdlePolicy()
        policy.activate(100L)
        assertFalse(policy.isExpired(3_599L))
        policy.input(3_000L)
        assertFalse(policy.isExpired(6_499L))
        assertTrue(policy.isExpired(6_500L))
    }

    @Test
    fun enteringFullscreenKeepsLastInputAndShortensPendingDeadline() {
        val policy = CursorIdlePolicy()
        policy.activate(100L)
        assertFalse(policy.isExpired(1_500L))
        policy.setFullscreen(true)
        assertTrue(policy.deadline() == 1_600L)
        assertFalse(policy.isExpired(1_599L))
        assertTrue(policy.isExpired(1_600L))
        assertTrue(policy.remaining(1_700L) == 0L)
    }

    @Test
    fun fullscreenUsesShorterDeadlineAndInactiveNeverExpires() {
        val policy = CursorIdlePolicy()
        policy.activate(0L)
        policy.setFullscreen(true)
        assertFalse(policy.isExpired(1_499L))
        assertTrue(policy.isExpired(1_500L))
        policy.deactivate()
        assertTrue(policy.deadline() == null)
        assertFalse(policy.isExpired(Long.MAX_VALUE))
    }
}
