package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.CertificateFailure
import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.NetworkFailure
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.engine.RefusalReason
import dev.tvbrowse.browser.core.engine.UrlDecision

/** Screens of the browser feature. */
enum class Screen {
    /** The wordmark and the temporary address field (W1.2; W1.3 replaces the field with the HUD). */
    Home,

    /** The engine surface, full screen. */
    Page,
}

/** A short plain message. The designed error screens come in W1.3. */
sealed interface UserMessage {
    /** The address field input was refused by `UrlPolicy`. */
    data class Refused(val reason: RefusalReason) : UserMessage

    /** A page tried to open another app (`intent:`, `market:`, ...); it was blocked (W1.2 staging). */
    data object NonWebSchemeBlocked : UserMessage

    /** A confirmed or malformed external link has no safe handler. */
    data object NoExternalApp : UserMessage

    /** Site location or protected media permission was denied. */
    data object LocationUnsupported : UserMessage

    data object MediaPermissionUnsupported : UserMessage

    /** A TLS certificate error cancelled the load (§5.1). */
    data object SslError : UserMessage

    /** The search engine choice could not be stored. */
    data object PreferenceStorageError : UserMessage

    /** NFR-12: no WebView package is installed or enabled. */
    data object WebViewMissing : UserMessage

    /** NFR-12: the WebView is older than the supported minimum. */
    data object WebViewTooOld : UserMessage
}

/** Browser-owned network or SSL error, never an HTTP response with a site-provided body. */
sealed interface PageError {
    data class Network(val failure: NetworkFailure, val url: String) : PageError

    data class Ssl(val host: String, val errorType: CertificateFailure, val detailsVisible: Boolean = false) : PageError
}

/** Immutable UI state (TECH_SPEC §3.4 MVI). */
data class UiState(
    val screen: Screen,
    val openTabs: Int,
    /** The engine's `canGoBack` (§3.5 case 1). */
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    /** The URL of the current page, or null before the first page. */
    val pageUrl: String? = null,
    /** The last page confirmed visible, retained when a redirect is blocked. */
    val committedUrl: String? = null,
    val message: UserMessage? = null,
    /** Origins already told about location denial during the current main-frame page load. */
    val locationNotifiedOrigins: Set<String?> = emptySet(),
    /** FR-43: the renderer crashed too often; the message stays until OK or Back dismisses it. */
    val recoveryLimitShown: Boolean = false,
    /** FR-56 blocks navigation and shows an informational dialog. */
    val signInDialog: Boolean = false,
    /** A sanitised external target awaiting explicit confirmation. */
    val externalTarget: String? = null,
    val pageError: PageError? = null,
    /** A search waits for an explicit engine selection, or null when the picker is closed. */
    val pendingSearch: String? = null,
    /** The passive HUD does not take focus or consume Back. */
    val hudVisible: Boolean = false,
    val hudRevealCount: Int = 0,
    val hudFocused: Boolean = false,
    /** Distinguishes a new focus request from a stale loss callback after a quick reopen. */
    val hudFocusRequest: Long = 0L,
    val hudMenuOpen: Boolean = false,
    val pageInputMode: PageInputMode = PageInputMode.Cursor,
    /** Incremented when a page temporarily falls back from Focus to Cursor. */
    val focusFallbackNotice: Int = 0,
    /** A new page is hidden until the engine reports its first visual commit. */
    val loading: Boolean = false,
    /** The engine-assigned generation of the active main-frame navigation. */
    val navigationId: Long = 0,
) {
    /** The "Not secure" label on `http://` pages (the real security chip comes with the HUD in W1.3). */
    val notSecure: Boolean get() = screen == Screen.Page && pageUrl?.startsWith("http://", ignoreCase = true) == true
}

/** User intents and engine events, the only inputs of the reducer. */
sealed interface BrowserIntent {
    data object Back : BrowserIntent

    /** The HUD Back button navigates the page rather than dismissing focused chrome. */
    data object NavigateBack : BrowserIntent

    data object GoHome : BrowserIntent

    data object Forward : BrowserIntent

    data object Reload : BrowserIntent

    data object RetryError : BrowserIntent

    data object ShowErrorDetails : BrowserIntent

    /** The address field was submitted; `UrlPolicy` already decided. */
    data class SubmitAddress(val decision: UrlDecision) : BrowserIntent

    data object DismissRecoveryLimit : BrowserIntent

    data object DismissSignIn : BrowserIntent

    data object CancelExternal : BrowserIntent

    data object ConfirmExternal : BrowserIntent

    data class OpenSearchPicker(val query: String) : BrowserIntent

    data object CancelSearchPicker : BrowserIntent

    data object FocusHud : BrowserIntent

    data class HudFocusLost(val request: Long) : BrowserIntent

    /** An explicit user or mode-change request to close the HUD. */
    data object CloseHud : BrowserIntent

    data object OpenHudMenu : BrowserIntent

    data object HidePassiveHud : BrowserIntent

    data class Engine(val event: EngineEvent) : BrowserIntent
}

/** The next state and, at most, one engine command to run. */
data class Reduction(val state: UiState, val command: EngineCommand? = null)

/** Who handles a Back press (TECH_SPEC §3.5 Back callback stack). */
enum class BackDecision {
    /** No app callback is enabled; the system finishes the Activity. */
    SystemFinishes,

    /** An app callback is enabled and consumes Back. */
    AppHandles,
}
