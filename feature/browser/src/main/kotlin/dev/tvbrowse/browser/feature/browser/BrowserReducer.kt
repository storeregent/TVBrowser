package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.EngineUnavailableReason
import dev.tvbrowse.browser.core.engine.UrlDecision

/** Pure reducer and Back policy of the browser feature (TECH_SPEC §3.4, §3.5 cases 1, 2 and 4). */
object BrowserReducer {
    fun initialState(openTabs: Int): UiState = UiState(screen = Screen.Home, openTabs = openTabs)

    fun reduce(state: UiState, intent: BrowserIntent): Reduction = when (intent) {
        BrowserIntent.Back -> back(state)
        is BrowserIntent.SubmitAddress -> submit(state, intent.decision)
        BrowserIntent.DismissRecoveryLimit -> Reduction(state.copy(recoveryLimitShown = false))
        BrowserIntent.FocusHud -> Reduction(state.copy(hudVisible = true, hudFocused = true, hudMenuOpen = false))
        BrowserIntent.OpenHudMenu -> Reduction(state.copy(hudVisible = true, hudFocused = true, hudMenuOpen = true))
        BrowserIntent.HidePassiveHud -> Reduction(
            if (state.hudFocused || state.loading) state else state.copy(hudVisible = false),
        )
        is BrowserIntent.Engine -> Reduction(onEngineEvent(state, intent.event))
    }

    /**
     * The §3.5 Back stack for W1.2: the recovery-limit message first, then the page history (case 1), then Home
     * (case 2). On Home the callback is disabled and the system finishes the Activity.
     */
    fun backDecision(state: UiState): BackDecision = if (state.recoveryLimitShown || state.screen == Screen.Page) {
        BackDecision.AppHandles
    } else {
        BackDecision.SystemFinishes
    }

    private fun back(state: UiState): Reduction = when {
        state.recoveryLimitShown -> Reduction(state.copy(recoveryLimitShown = false))
        state.hudMenuOpen -> Reduction(state.copy(hudMenuOpen = false))
        state.hudFocused -> Reduction(state.copy(hudFocused = false, hudVisible = false))
        state.screen == Screen.Page && state.canGoBack -> Reduction(state.copy(hudVisible = true), EngineCommand.GoBack)
        state.screen == Screen.Page -> Reduction(
            state.copy(screen = Screen.Home, message = null, hudVisible = false, loading = false),
        )
        else -> Reduction(state)
    }

    private fun submit(state: UiState, decision: UrlDecision): Reduction = when (decision) {
        is UrlDecision.Allowed -> Reduction(
            state.copy(screen = Screen.Page, pageUrl = decision.url, message = null, hudVisible = true, loading = true),
            EngineCommand.LoadUrl(decision.url),
        )
        is UrlDecision.Refused -> Reduction(state.copy(message = UserMessage.Refused(decision.reason)))
    }

    private fun onEngineEvent(state: UiState, event: EngineEvent): UiState = when (event) {
        is EngineEvent.PageStarted -> state.copy(
            pageUrl = event.url,
            navigationId = event.navigationId,
            message = pageMessageCleared(state.message),
            hudVisible = true,
            loading = true,
        )
        is EngineEvent.PageVisualCommit -> if (event.url == state.pageUrl) state.copy(loading = false) else state
        is EngineEvent.PageFinished -> state.copy(pageUrl = event.url)
        is EngineEvent.NavigationError, is EngineEvent.NavigationCancelled -> state
        is EngineEvent.HistoryChanged -> state.copy(
            canGoBack = event.canGoBack,
            pageUrl = event.currentUrl ?: state.pageUrl,
        )
        // §3.5 case 4: the reloaded page is the first page of a new WebView, so Back shows Home.
        is EngineEvent.RendererRecovered -> state.copy(
            canGoBack = false,
            screen = if (event.reloading) state.screen else Screen.Home,
        )
        EngineEvent.RecoveryLimitReached -> state.copy(
            screen = Screen.Home,
            canGoBack = false,
            recoveryLimitShown = true,
        )
        is EngineEvent.EngineUnavailable -> state.copy(screen = Screen.Home, message = unavailable(event.reason))
        EngineEvent.NonWebSchemeBlocked -> state.copy(message = UserMessage.NonWebSchemeBlocked)
        EngineEvent.BackLandingReturnCancelled -> state
        EngineEvent.SslErrorCancelled -> state.copy(message = UserMessage.SslError)
    }

    /** A new page load clears the messages about the previous page, but not the address field message. */
    private fun pageMessageCleared(message: UserMessage?): UserMessage? = when (message) {
        UserMessage.NonWebSchemeBlocked, UserMessage.SslError -> null
        else -> message
    }

    private fun unavailable(reason: EngineUnavailableReason): UserMessage = when (reason) {
        EngineUnavailableReason.WebViewMissing -> UserMessage.WebViewMissing
        EngineUnavailableReason.WebViewTooOld -> UserMessage.WebViewTooOld
    }
}
