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
    fun fullscreenUsesShorterDeadlineAndInactiveNeverExpires() {
        val policy = CursorIdlePolicy()
        policy.activate(0L)
        policy.setFullscreen(true, 200L)
        assertFalse(policy.isExpired(1_699L))
        assertTrue(policy.isExpired(1_700L))
        policy.deactivate()
        assertFalse(policy.isExpired(Long.MAX_VALUE))
    }
}
