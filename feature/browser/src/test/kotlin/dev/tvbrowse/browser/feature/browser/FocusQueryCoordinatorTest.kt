package dev.tvbrowse.browser.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusQueryCoordinatorTest {
    @Test
    fun coalescesScrollAndKeysWithOnlyOneQueryInFlight() {
        val frames = ArrayDeque<() -> Unit>()
        val requests = ArrayDeque<(String) -> Unit>()
        val results = mutableListOf<Pair<String, Boolean>>()
        val coordinator = FocusQueryCoordinator<String>(frames::addLast, requests::addLast) { result, key ->
            results.add(result to key)
        }
        coordinator.configure(true, 1)
        coordinator.invalidate(false)
        coordinator.invalidate(true)
        assertEquals(1, frames.size)
        frames.removeFirst()()
        assertEquals(1, requests.size)
        coordinator.invalidate(false)
        assertEquals(0, frames.size)
        requests.removeFirst()("stale")
        assertEquals(emptyList<Pair<String, Boolean>>(), results)
        frames.removeFirst()()
        requests.removeFirst()("current")
        assertEquals(listOf("current" to false), results)
    }

    @Test
    fun callbackFromOldPageCannotTriggerFallbackOnNewPage() {
        val frames = ArrayDeque<() -> Unit>()
        val requests = ArrayDeque<(String) -> Unit>()
        val results = mutableListOf<Pair<String, Boolean>>()
        val coordinator = FocusQueryCoordinator<String>(frames::addLast, requests::addLast) { result, key ->
            results.add(result to key)
        }
        coordinator.configure(true, 1)
        coordinator.invalidate(true)
        frames.removeFirst()()
        coordinator.configure(true, 2)
        requests.removeFirst()("old page none")
        frames.removeFirst()()
        requests.removeFirst()("new page")
        assertEquals(listOf("new page" to false), results)
    }

    @Test
    fun laterHandledKeyRevokesUnhandledPermissionEvenWhileQueryIsInFlight() {
        val frames = ArrayDeque<() -> Unit>()
        val requests = ArrayDeque<(String) -> Unit>()
        val results = mutableListOf<Pair<String, Boolean>>()
        val coordinator = FocusQueryCoordinator<String>(frames::addLast, requests::addLast) { result, unhandled ->
            results.add(result to unhandled)
        }
        coordinator.configure(true, 1)
        coordinator.invalidate(fromUnhandled = true)
        frames.removeFirst()()
        coordinator.invalidate(fromUnhandled = false, newKey = true)
        requests.removeFirst()("stale none")
        frames.removeFirst()()
        requests.removeFirst()("handled none")
        assertEquals(listOf("handled none" to false), results)
    }

    @Test
    fun unhandledCallbackRequiresFreshQueryAfterAKeyQueryAlreadyStarted() {
        val frames = ArrayDeque<() -> Unit>()
        val requests = ArrayDeque<(String) -> Unit>()
        val results = mutableListOf<Pair<String, Boolean>>()
        val coordinator = FocusQueryCoordinator<String>(frames::addLast, requests::addLast) { result, unhandled ->
            results.add(result to unhandled)
        }
        coordinator.configure(true, 1)
        coordinator.invalidate(fromUnhandled = false, newKey = true)
        frames.removeFirst()()
        coordinator.invalidate(fromUnhandled = true)
        requests.removeFirst()("before unhandled")
        frames.removeFirst()()
        requests.removeFirst()("after unhandled")
        assertEquals(listOf("after unhandled" to true), results)
    }
}
