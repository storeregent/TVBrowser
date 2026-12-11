package dev.tvbrowse.browser.feature.browser

/** One-shot frame requests. Implementations invoke callbacks on the UI thread. */
internal interface CursorFrameScheduler {
    fun post(callback: (Long) -> Unit)
    fun remove(callback: (Long) -> Unit)
}

/** Requests frames only while the owner says movement or glide continues. UI thread only. */
internal class CursorFrameDriver(
    private val scheduler: CursorFrameScheduler,
    private val onFrame: (Long) -> Boolean,
) {
    var running: Boolean = false
        private set
    private var pending: ((Long) -> Unit)? = null

    fun start() {
        if (running) return
        running = true
        schedule()
    }

    fun stop() {
        running = false
        pending?.let(scheduler::remove)
        pending = null
    }

    private fun schedule() {
        if (!running || pending != null) return
        lateinit var callback: (Long) -> Unit
        callback = { time ->
            if (running && pending === callback) {
                pending = null
                val continueMoving = onFrame(time)
                if (pending == null) {
                    if (continueMoving && running) schedule() else running = false
                }
            }
        }
        pending = callback
        scheduler.post(callback)
    }
}
