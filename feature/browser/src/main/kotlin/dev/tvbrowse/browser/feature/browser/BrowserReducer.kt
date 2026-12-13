package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.EngineUnavailableReason
import dev.tvbrowse.browser.core.engine.NetworkFailure
import dev.tvbrowse.browser.core.engine.SignInPolicy
import dev.tvbrowse.browser.core.engine.UrlDecision
import dev.tvbrowse.browser.core.engine.isSameDocumentNavigation

/** Pure reducer and Back policy of the browser feature (TECH_SPEC §3.4, §3.5 cases 1, 2 and 4). */
// All browser state transitions have one pure owner.
@Suppress("TooManyFunctions")
object BrowserReducer {
    fun initialState(openTabs: Int): UiState = UiState(screen = Screen.Home, openTabs = openTabs)

    fun reduce(state: UiState, intent: BrowserIntent): Reduction = when (intent) {
        is BrowserIntent.Engine -> Reduction(onEngineEvent(state, intent.event))
        is BrowserIntent.SubmitAddress -> submit(state, intent.decision)
        is BrowserIntent.OpenSearchPicker -> Reduction(state.copy(pendingSearch = intent.query))
        BrowserIntent.CancelSearchPicker -> Reduction(state.copy(pendingSearch = null))
        else -> reduceControls(state, intent)
    }

    private fun reduceControls(state: UiState, intent: BrowserIntent): Reduction = when (intent) {
        BrowserIntent.Back -> back(state)
        BrowserIntent.NavigateBack -> navigateBack(state)
        BrowserIntent.GoHome -> goHome(state)
        BrowserIntent.Forward -> if (state.canGoForward) Reduction(state, EngineCommand.GoForward) else Reduction(state)
        BrowserIntent.Reload -> Reduction(state, EngineCommand.Reload)
        BrowserIntent.RetryError -> retryError(state)
        BrowserIntent.ShowErrorDetails -> showErrorDetails(state)
        BrowserIntent.ConfirmExternal -> Reduction(
            state.copy(externalTarget = null),
            state.externalTarget?.let { EngineCommand.OpenExternal(it) },
        )
        else -> chrome(state, intent)
    }

    private fun chrome(state: UiState, intent: BrowserIntent): Reduction = when (intent) {
        BrowserIntent.DismissRecoveryLimit -> Reduction(state.copy(recoveryLimitShown = false))
        BrowserIntent.DismissSignIn -> Reduction(state.copy(signInDialog = false))
        BrowserIntent.CancelExternal -> Reduction(state.copy(externalTarget = null))
        else -> hud(state, intent)
    }

    private fun hud(state: UiState, intent: BrowserIntent): Reduction = when (intent) {
        BrowserIntent.FocusHud -> Reduction(requestHudFocus(state, menuOpen = false))
        is BrowserIntent.HudFocusLost -> if (state.hudFocused && intent.request == state.hudFocusRequest) {
            closeMenu(state)
        } else {
            Reduction(state)
        }
        BrowserIntent.CloseHud -> closeMenu(state)
        BrowserIntent.OpenHudMenu -> if (state.hudMenuOpen) {
            closeMenu(state)
        } else {
            Reduction(requestHudFocus(state, menuOpen = true))
        }
        BrowserIntent.HidePassiveHud -> Reduction(
            if (state.hudFocused || state.loading) state else state.copy(hudVisible = false),
        )
        else -> Reduction(state)
    }

    /**
     * The §3.5 Back stack for W1.2: the recovery-limit message first, then the page history (case 1), then Home
     * (case 2). On Home the callback is disabled and the system finishes the Activity.
     */
    fun backDecision(state: UiState): BackDecision {
        val modalVisible = state.recoveryLimitShown || state.signInDialog || state.externalTarget != null ||
            state.pendingSearch != null
        return if (modalVisible || state.screen == Screen.Page) {
            BackDecision.AppHandles
        } else {
            BackDecision.SystemFinishes
        }
    }

    private fun back(state: UiState): Reduction = when {
        state.pendingSearch != null -> Reduction(state.copy(pendingSearch = null))
        state.recoveryLimitShown -> Reduction(state.copy(recoveryLimitShown = false))
        state.signInDialog -> Reduction(state.copy(signInDialog = false))
        state.externalTarget != null -> Reduction(state.copy(externalTarget = null))
        state.pageError != null -> backFromError(state)
        state.hudMenuOpen -> closeMenu(state)
        state.hudFocused -> Reduction(state.copy(hudFocused = false, hudVisible = false))
        state.screen == Screen.Page -> navigateBack(state)
        else -> Reduction(state)
    }

    private fun requestHudFocus(state: UiState, menuOpen: Boolean): UiState = state.copy(
        hudVisible = true,
        hudFocused = true,
        hudMenuOpen = menuOpen,
        hudFocusRequest = state.hudFocusRequest + 1,
    )

    private fun closeMenu(state: UiState): Reduction = Reduction(
        state.copy(hudMenuOpen = false, hudFocused = false, hudVisible = false),
    )

    private fun navigateBack(state: UiState): Reduction = when {
        state.screen != Screen.Page -> Reduction(state)
        state.canGoBack -> Reduction(state.copy(hudVisible = true), EngineCommand.GoBack)
        else -> goHome(state)
    }

    private fun goHome(state: UiState): Reduction = Reduction(
        state.copy(
            screen = Screen.Home,
            pageUrl = null,
            committedUrl = null,
            canGoBack = false,
            canGoForward = false,
            message = null,
            hudVisible = false,
            hudFocused = false,
            hudMenuOpen = false,
            loading = false,
            externalTarget = null,
            pageError = null,
            pendingSearch = null,
        ),
        EngineCommand.StopForHome,
    )

    private fun submit(state: UiState, decision: UrlDecision): Reduction = when (decision) {
        is UrlDecision.Allowed -> if (SignInPolicy.isBlockedUrl(decision.url)) {
            Reduction(state.copy(signInDialog = true, loading = false))
        } else {
            val sameDocument = state.screen == Screen.Page && isSameDocumentNavigation(state.pageUrl, decision.url)
            Reduction(
                state.copy(
                    screen = Screen.Page,
                    pageUrl = decision.url,
                    message = null,
                    pageError = null,
                    hudVisible = true,
                    hudFocused = false,
                    hudMenuOpen = false,
                    loading = !sameDocument,
                    canGoBack = if (state.screen == Screen.Home) false else state.canGoBack,
                    canGoForward = if (state.screen == Screen.Home) false else state.canGoForward,
                    navigationId = if (sameDocument) state.navigationId else AWAITING_START,
                ),
                EngineCommand.LoadUrl(decision.url, newRoot = state.screen == Screen.Home),
            )
        }
        is UrlDecision.Refused -> Reduction(state.copy(message = UserMessage.Refused(decision.reason)))
    }

    private fun onEngineEvent(state: UiState, event: EngineEvent): UiState = when (event) {
        is EngineEvent.PageStarted -> if (state.screen == Screen.Page && !isErrorPageStart(state, event.url)) {
            state.copy(
                pageUrl = event.url,
                navigationId = event.navigationId,
                locationNotifiedOrigins = emptySet(),
                message = pageMessageCleared(state.message),
                pageError = null,
                hudVisible = true,
                loading = true,
            )
        } else {
            state
        }
        is EngineEvent.PageVisualCommit -> finishNavigation(state, event.navigationId, event.url)
        is EngineEvent.PageFinished -> finishNavigation(state, event.navigationId, event.url)
        is EngineEvent.NavigationError -> networkError(state, event)
        is EngineEvent.SslFailure -> sslError(state, event)
        is EngineEvent.NavigationCancelled -> finishNavigation(state, event.navigationId)
        else -> onOtherEngineEvent(state, event)
    }

    /** Error-document callbacks must not erase the panel; an explicit retry clears it before a new start. */
    private fun isErrorPageStart(state: UiState, url: String): Boolean = when (val error = state.pageError) {
        is PageError.Network -> error.url == url
        is PageError.Ssl -> state.pageUrl == url
        null -> false
    }

    private fun onOtherEngineEvent(state: UiState, event: EngineEvent): UiState = when (event) {
        is EngineEvent.HistoryChanged -> state.copy(
            canGoBack = event.canGoBack,
            canGoForward = event.canGoForward,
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
        is EngineEvent.UnhandledDirection -> onUnhandledDirection(state, event)
        EngineEvent.SignInBlocked -> state.copy(
            signInDialog = true,
            loading = false,
            pageUrl = state.committedUrl ?: state.pageUrl,
        )
        else -> onSecurityEvent(state, event)
    }

    private fun onUnhandledDirection(state: UiState, event: EngineEvent.UnhandledDirection): UiState {
        val pageEligible = state.screen == Screen.Page && !state.hasBlockingModal()
        val hudRequested = event.navigationId == state.navigationId &&
            unhandledDirectionAction(event.direction) == UnhandledDirectionAction.Hud
        return if (pageEligible && hudRequested) requestHudFocus(state, state.hudMenuOpen) else state
    }

    private fun onSecurityEvent(state: UiState, event: EngineEvent): UiState = when (event) {
        EngineEvent.NonWebSchemeBlocked -> state.copy(message = UserMessage.NonWebSchemeBlocked, loading = false)
        is EngineEvent.ExternalNavigationRequested -> state.copy(externalTarget = event.target, loading = false)
        EngineEvent.NoExternalApp -> state.copy(message = UserMessage.NoExternalApp, loading = false)
        is EngineEvent.LocationUnsupported -> locationDenied(state, event.origin)
        EngineEvent.MediaPermissionUnsupported -> state.copy(message = UserMessage.MediaPermissionUnsupported)
        EngineEvent.BackLandingReturnCancelled -> state.copy(loading = false)
        EngineEvent.SslErrorCancelled -> state.copy(message = UserMessage.SslError, loading = false)
        else -> state
    }

    private fun locationDenied(state: UiState, origin: String?): UiState =
        if (state.screen != Screen.Page || origin in state.locationNotifiedOrigins) {
            state
        } else {
            state.copy(
                message = UserMessage.LocationUnsupported,
                locationNotifiedOrigins = state.locationNotifiedOrigins + origin,
            )
        }

    @Suppress("ReturnCount")
    private fun networkError(state: UiState, event: EngineEvent.NavigationError): UiState {
        if (state.screen != Screen.Page || event.navigationId != state.navigationId) return state
        if (state.pageError is PageError.Ssl) return state
        val failure = event.failure ?: NetworkFailure.Connection
        val url = event.url ?: state.pageUrl ?: return state.copy(loading = false)
        return state.copy(
            loading = false,
            hudVisible = false,
            hudFocused = false,
            hudMenuOpen = false,
            pageError = PageError.Network(failure, url),
        )
    }

    private fun sslError(state: UiState, event: EngineEvent.SslFailure): UiState =
        if (state.screen == Screen.Page && event.navigationId == state.navigationId) {
            state.copy(
                loading = false,
                hudVisible = false,
                hudFocused = false,
                hudMenuOpen = false,
                pageError = PageError.Ssl(event.host, event.errorType),
            )
        } else {
            state
        }

    private fun retryError(state: UiState): Reduction {
        val error = state.pageError as? PageError.Network ?: return Reduction(state)
        return Reduction(
            state.copy(pageError = null, loading = true, hudVisible = true, navigationId = AWAITING_START),
            EngineCommand.LoadUrl(error.url),
        )
    }

    private fun showErrorDetails(state: UiState): Reduction {
        val error = state.pageError as? PageError.Ssl ?: return Reduction(state)
        return Reduction(state.copy(pageError = error.copy(detailsVisible = true)))
    }

    private fun backFromError(state: UiState): Reduction {
        val ssl = state.pageError as? PageError.Ssl
        if (ssl?.detailsVisible == true) return Reduction(state.copy(pageError = ssl.copy(detailsVisible = false)))
        return navigateBack(state.copy(pageError = null))
    }

    private fun finishNavigation(state: UiState, navigationId: Long, url: String? = null): UiState =
        if (state.screen == Screen.Page && state.pageError == null && navigationId == state.navigationId) {
            state.copy(loading = false, pageUrl = url ?: state.pageUrl, committedUrl = url ?: state.committedUrl)
        } else {
            state
        }

    /** A submitted address waits for its PageStarted, so a previous finish cannot end its loading state. */
    private const val AWAITING_START = -1L

    /** A new page load clears the messages about the previous page, but not the address field message. */
    private fun pageMessageCleared(message: UserMessage?): UserMessage? = when (message) {
        UserMessage.NonWebSchemeBlocked,
        UserMessage.NoExternalApp,
        UserMessage.LocationUnsupported,
        UserMessage.MediaPermissionUnsupported,
        UserMessage.SslError -> null
        else -> message
    }

    private fun unavailable(reason: EngineUnavailableReason): UserMessage = when (reason) {
        EngineUnavailableReason.WebViewMissing -> UserMessage.WebViewMissing
        EngineUnavailableReason.WebViewTooOld -> UserMessage.WebViewTooOld
    }
}
