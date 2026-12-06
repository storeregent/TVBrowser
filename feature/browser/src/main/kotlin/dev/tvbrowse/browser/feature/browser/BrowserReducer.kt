package dev.tvbrowse.browser.feature.browser

/** Pure reducer and Back policy of the browser feature. */
object BrowserReducer {
    fun initialState(openTabs: Int): UiState = UiState(screen = Screen.Home, openTabs = openTabs)

    fun reduce(state: UiState, intent: BrowserIntent): UiState = when (intent) {
        // Home is the bottom of the stack: Back is not handled by the app, so the state does not change.
        BrowserIntent.Back -> state
    }

    /** Back stack step (5) of TECH_SPEC §3.5: on Home the callback is disabled and the system finishes. */
    fun backDecision(state: UiState): BackDecision = when (state.screen) {
        Screen.Home -> BackDecision.SystemFinishes
    }
}
