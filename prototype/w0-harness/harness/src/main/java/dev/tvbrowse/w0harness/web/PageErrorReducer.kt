package dev.tvbrowse.w0harness.web

/** Main-frame errors belong to a load URL, never to a replaceable timing record.
 * WebView may report response-header errors BEFORE onPageStarted for that load.
 */
object PageErrorReducer {
    data class State(val error: PageLoadRules.PageError? = null, val failedUrl: String? = error?.url)
    sealed interface Event {
        data class Failed(val error: PageLoadRules.PageError) : Event
        data class Started(val url: String) : Event
        data class Committed(val url: String) : Event
        data class Finished(val url: String) : Event
        data class Timeout(val overlay: PageLoadRules.Overlay, val nowMs: Long) : Event
        data object Clear : Event
    }

    fun reduce(state: State, event: Event): State = when (event) {
        is Event.Failed -> State(event.error)
        is Event.Started -> {
            val error = state.error
            if (error != null && !HomeNavigationRules.sameLoad(error.url, event.url)) State() else state
        }
        // A commit/finish is not proof of success: usable 4xx bodies commit too.
        is Event.Committed, is Event.Finished -> state
        is Event.Timeout -> if (event.overlay.expired(event.nowMs)) {
            State(PageLoadRules.PageError(event.overlay.url, "TIMEOUT_20000", true))
        } else state
        Event.Clear -> State()
    }
}
