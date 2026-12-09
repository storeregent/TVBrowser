package dev.tvbrowse.browser.feature.browser

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A replaceable HUD hide job; the delay is injectable so tests can use virtual time. */
internal class PassiveHudTimer(private val scope: CoroutineScope, private val delayMillis: Long) {
    private var job: Job? = null

    fun schedule(hide: () -> Unit) {
        cancel()
        job = scope.launch {
            delay(delayMillis)
            hide()
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }
}
