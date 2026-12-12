package dev.tvbrowse.browser.feature.browser

/** Coalesces invalidations to a frame, serializes queries, and drops callbacks from older pages or keys. */
internal class FocusQueryCoordinator<T>(
    private val postFrame: (() -> Unit) -> Unit,
    private val query: ((T) -> Unit) -> Unit,
    private val onResult: (T, Boolean) -> Unit,
) {
    private var enabled = false
    private var page = 0L
    private var generation = 0L
    private var inFlight = false
    private var scheduled = false
    private var pending = false
    private var pendingUnhandled = false

    fun configure(active: Boolean, pageId: Long) {
        if (enabled == active && page == pageId) return
        enabled = active
        page = pageId
        generation++
        pending = false
        pendingUnhandled = false
        if (active) invalidate(fromUnhandled = false)
    }

    fun invalidate(fromUnhandled: Boolean, newKey: Boolean = false) {
        if (!enabled) return
        generation++
        pending = true
        pendingUnhandled = if (newKey) false else pendingUnhandled || fromUnhandled
        schedule()
    }

    private fun schedule() {
        val unavailable = !enabled || !pending
        if (unavailable || inFlight || scheduled) return
        scheduled = true
        postFrame {
            scheduled = false
            if (enabled && !inFlight && pending) startQuery()
        }
    }

    private fun startQuery() {
        val requestGeneration = generation
        val wasUnhandled = pendingUnhandled
        pending = false
        pendingUnhandled = false
        inFlight = true
        query { result ->
            inFlight = false
            if (enabled && requestGeneration == generation) onResult(result, wasUnhandled)
            schedule()
        }
    }
}
