package dev.tvbrowse.browser.feature.browser

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A replaceable HUD hide job; the delay is injectable so tests can use virtual time. */
internal class PassiveHudTimer(private val scope: CoroutineScope, private val delayMillis: Long) {
    private var job: Job? = null

    // Stub for the fail-first timing tests. The actual policy is installed after the red run.
    fun schedule(hide: () -> Unit) {
        job = scope.launch {
            delay(delayMillis * 2)
            hide()
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }
}
