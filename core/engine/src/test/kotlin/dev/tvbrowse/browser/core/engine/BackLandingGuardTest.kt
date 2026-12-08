package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackLandingGuardTest {
    private val left = "https://example.com/watch?v=1#top"
    private val landing = "https://example.com/redirect"
    private val guard = BackLandingGuard()

    @Test
    fun cancelsRepeatedReturnsAfterBackLanding() {
        guard.arm(left)
        guard.commit(landing)
        assertTrue(guard.cancelRequest("https://example.com/watch?v=1#other", true, false))
        assertTrue(guard.cancelRequest("https://example.com/watch?v=1", true, false))
        assertFalse(guard.cancelRequest("https://example.com/watch?v=2", true, false))
        assertFalse(guard.cancelRequest(left, false, false))
        assertFalse(guard.cancelRequest(left, true, true))
    }

    @Test
    fun inputCommandAndResetDisarm() {
        listOf<(BackLandingGuard) -> Unit>(
            { it.input() },
            { it.command() },
            { it.reset() },
        ).forEach { disarm ->
            guard.arm(left)
            guard.commit(landing)
            disarm(guard)
            assertFalse(guard.cancelRequest(left, true, false))
        }
    }

    @Test
    fun differentLaterCommitDisarmsAndNewBackRearms() {
        guard.arm(left)
        guard.commit(landing)
        guard.commit("https://example.com/other")
        assertFalse(guard.cancelRequest(left, true, false))
        guard.arm("https://example.org/")
        guard.commit(landing)
        assertFalse(guard.cancelRequest(left, true, false))
        assertTrue(guard.cancelRequest("https://example.org", true, false))
    }

    @Test
    fun normalizesRootSlashOnlyAndIgnoresFragments() {
        guard.arm("HTTPS://EXAMPLE.COM#fragment")
        guard.commit(landing)
        assertTrue(guard.cancelRequest("https://example.com/", true, false))
        guard.arm("https://example.com/path/")
        guard.commit(landing)
        assertFalse(guard.cancelRequest("https://example.com/path", true, false))
    }

    @Test
    fun noCancellationWithoutBackOrWhenAccessibilityOrImeIsActive() {
        assertFalse(guard.cancelRequest(left, true, false))
        guard.arm(left, blocked = true)
        guard.commit(landing)
        assertFalse(guard.cancelRequest(left, true, false))
        guard.arm(left)
        guard.input()
        guard.commit(landing)
        assertFalse(guard.cancelRequest(left, true, false))
    }

    @Test
    fun normalRequestsAndHistoryChangesDoNotGetCancelled() {
        guard.arm(left)
        guard.commit(landing)
        // A replace or HTTP redirect to a different URL, including a pushState URL, is allowed.
        assertFalse(guard.cancelRequest("https://example.com/other", true, false))
        assertFalse(guard.cancelRequest("https://example.com/redirect?state=1", true, false))
        guard.commit("https://example.com/other")
        assertFalse(guard.cancelRequest(left, true, false))
    }

    @Test
    fun aNewBackSupersedesAnUnfinishedBack() {
        guard.arm(left)
        guard.arm("https://example.org/new")
        guard.commit(landing)
        assertFalse(guard.cancelRequest(left, true, false))
        assertTrue(guard.cancelRequest("https://example.org/new", true, false))
    }

    @Test
    fun emptyUrlAndInvalidUrlsNeverArm() {
        guard.arm(null)
        guard.commit(landing)
        assertFalse(guard.cancelRequest(left, true, false))
        guard.arm("not a valid url")
        guard.commit(landing)
        assertFalse(guard.cancelRequest("not a valid url", true, false))
    }
}
