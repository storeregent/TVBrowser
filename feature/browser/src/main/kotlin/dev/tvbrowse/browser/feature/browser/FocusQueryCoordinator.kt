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
    private var inFlightKey = false
    private var scheduled = false
    private var pending = false
    private var pendingKey = false

    fun configure(active: Boolean, pageId: Long) {
        if (enabled == active && page == pageId) return
        enabled = active
        page = pageId
        generation++
        pending = false
        pendingKey = false
        inFlightKey = false
        if (active) invalidate(fromKey = false)
    }

    fun invalidate(fromKey: Boolean) {
        if (!enabled) return
        generation++
        pending = true
        pendingKey = pendingKey || fromKey || (inFlight && inFlightKey)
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
        val wasKey = pendingKey
        pending = false
        pendingKey = false
        inFlight = true
        inFlightKey = wasKey
        query { result ->
            inFlight = false
            inFlightKey = false
            if (enabled && requestGeneration == generation) onResult(result, wasKey)
            schedule()
        }
    }
}
