package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.EngineUnavailableReason
import dev.tvbrowse.browser.core.engine.UrlDecision
import dev.tvbrowse.browser.core.engine.isSameDocumentNavigation

/** Pure reducer and Back policy of the browser feature (TECH_SPEC §3.4, §3.5 cases 1, 2 and 4). */
object BrowserReducer {
    fun initialState(openTabs: Int): UiState = UiState(screen = Screen.Home, openTabs = openTabs)

    fun reduce(state: UiState, intent: BrowserIntent): Reduction = when (intent) {
        BrowserIntent.Back -> back(state)
        BrowserIntent.GoHome -> Reduction(state)
        is BrowserIntent.SubmitAddress -> submit(state, intent.decision)
        BrowserIntent.DismissRecoveryLimit -> Reduction(state.copy(recoveryLimitShown = false))
        BrowserIntent.DismissSignIn -> Reduction(state)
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
        is UrlDecision.Allowed -> {
            val sameDocument = state.screen == Screen.Page && isSameDocumentNavigation(state.pageUrl, decision.url)
            Reduction(
                state.copy(
                    screen = Screen.Page,
                    pageUrl = decision.url,
                    message = null,
                    hudVisible = true,
                    loading = !sameDocument,
                    navigationId = if (sameDocument) state.navigationId else AWAITING_START,
                ),
                EngineCommand.LoadUrl(decision.url),
            )
        }
        is UrlDecision.Refused -> Reduction(state.copy(message = UserMessage.Refused(decision.reason)))
    }

    private fun onEngineEvent(state: UiState, event: EngineEvent): UiState = when (event) {
        is EngineEvent.PageStarted -> if (state.screen == Screen.Page) {
            state.copy(
                pageUrl = event.url,
                navigationId = event.navigationId,
                message = pageMessageCleared(state.message),
                hudVisible = true,
                loading = true,
            )
        } else {
            state
        }
        is EngineEvent.PageVisualCommit -> finishNavigation(state, event.navigationId, event.url)
        is EngineEvent.PageFinished -> finishNavigation(state, event.navigationId, event.url)
        is EngineEvent.NavigationError -> finishNavigation(state, event.navigationId)
        is EngineEvent.NavigationCancelled -> finishNavigation(state, event.navigationId)
        else -> onOtherEngineEvent(state, event)
    }

    private fun onOtherEngineEvent(state: UiState, event: EngineEvent): UiState = when (event) {
        is EngineEvent.HistoryChanged -> state.copy(
            canGoBack = event.canGoBack,
            pageUrl = event.currentUrl ?: state.pageUrl,
        )
        // §3.5 case 4: the reloaded page is the first page of a new WebView, so Back shows Home.
        is EngineEvent.RendererRecovered -> state.copy(
            canGoBack = false,
            screen = if (event.reloading) state.screen else Screen.Home,
            loading = false,
        )
        EngineEvent.RecoveryLimitReached -> state.copy(
            screen = Screen.Home,
            canGoBack = false,
            recoveryLimitShown = true,
            loading = false,
        )
        is EngineEvent.EngineUnavailable -> state.copy(
            screen = Screen.Home,
            message = unavailable(event.reason),
            loading = false,
        )
        EngineEvent.NonWebSchemeBlocked -> state.copy(message = UserMessage.NonWebSchemeBlocked, loading = false)
        EngineEvent.BackLandingReturnCancelled -> state.copy(loading = false)
        EngineEvent.SslErrorCancelled -> state.copy(message = UserMessage.SslError, loading = false)
        else -> state
    }

    private fun finishNavigation(state: UiState, navigationId: Long, url: String? = null): UiState =
        if (state.screen == Screen.Page && navigationId == state.navigationId) {
            state.copy(loading = false, pageUrl = url ?: state.pageUrl)
        } else {
            state
        }

    /** A submitted address waits for its PageStarted, so a previous finish cannot end its loading state. */
    private const val AWAITING_START = -1L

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
