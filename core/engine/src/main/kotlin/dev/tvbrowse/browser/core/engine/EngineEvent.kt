package dev.tvbrowse.browser.core.engine

/** Why the engine cannot show web pages (NFR-12). */
enum class EngineUnavailableReason {
    WebViewMissing,
    WebViewTooOld,
}

/** Network-level failures only; HTTP response bodies remain the site's own page. */
enum class NetworkFailure {
    NoConnection,
    Dns,
    Timeout,
    Connection,
}

/** Certificate error category, rendered from localised resources rather than platform error text. */
enum class CertificateFailure {
    NotYetValid,
    Expired,
    IdMismatch,
    Untrusted,
    DateInvalid,
    Invalid,
    Other,
}

/** Native D-pad directions reported by the engine without Android key-code dependencies. */
enum class PageDirection { Up, Down, Left, Right }

/** Events that a [BrowserEngine] reports, always on the main thread. */
sealed interface EngineEvent {
    /** A page load for [url] started. */
    data class PageStarted(val url: String, val navigationId: Long) : EngineEvent

    /** The new main-frame page has its first committed visual; it can replace the loading panel. */
    data class PageVisualCommit(val url: String, val navigationId: Long) : EngineEvent

    /** The page load for [url] finished. */
    data class PageFinished(val url: String, val navigationId: Long) : EngineEvent

    /** A current main-frame navigation failed. */
    data class NavigationError(
        val navigationId: Long,
        val failure: NetworkFailure? = null,
        val url: String? = null,
    ) : EngineEvent

    /** A certificate failure was cancelled; it can never be proceeded through. */
    data class SslFailure(val navigationId: Long, val host: String, val errorType: CertificateFailure) : EngineEvent

    /** A current main-frame navigation was cancelled by browser policy. */
    data class NavigationCancelled(val navigationId: Long) : EngineEvent

    /**
     * The engine's back/forward list changed. [canGoBack] is the engine's truth (TECH_SPEC §3.5); [currentUrl]
     * is the URL of the current entry.
     */
    data class HistoryChanged(
        val canGoBack: Boolean,
        val currentUrl: String?,
        val currentIndex: Int = -1,
        val historySize: Int = 0,
        val canGoForward: Boolean = false,
    ) : EngineEvent

    /**
     * The renderer died and the engine recovered with a new WebView; [count] recoveries so far (FR-43). [reloading]
     * is true when the last real page is loading again (§3.5 case 4); false when there was no real page to reload.
     */
    data class RendererRecovered(val count: Int, val reloading: Boolean) : EngineEvent

    /** The renderer died again inside the crash-loop window: no recovery, the user sees a message (FR-43). */
    data object RecoveryLimitReached : EngineEvent

    /** No WebView can be created; nothing was loaded (NFR-12). */
    data class EngineUnavailable(val reason: EngineUnavailableReason) : EngineEvent

    /** The page tried to open a non-web scheme (`intent:`, `market:`, ...); it was blocked (§5.1, W1.2 staging). */
    data object NonWebSchemeBlocked : EngineEvent

    /** A page requested a sanitised external target; the user must confirm before it is opened. */
    data class ExternalNavigationRequested(val target: String) : EngineEvent

    /** No activity resolved or the page requested a disallowed external target. */
    data object NoExternalApp : EngineEvent

    /** The WebView asked for geolocation; the engine denied it. Origin is used only for per-load deduplication. */
    data class LocationUnsupported(val origin: String?) : EngineEvent

    /** The WebView asked for a protected media resource; the engine denied it. */
    data object MediaPermissionUnsupported : EngineEvent

    /** The Back landing guard cancelled an attempted return; contains no URL. */
    data object BackLandingReturnCancelled : EngineEvent

    /** The page did not consume a fresh D-pad press; timing and navigation identify the original key. */
    data class UnhandledDirection(
        val direction: PageDirection,
        val navigationId: Long,
        val downTime: Long,
    ) : EngineEvent

    /** The page did not consume the remote's Up key (legacy engine event). */
    data object UnhandledUp : EngineEvent

    /** A main-frame Google Accounts navigation was blocked by FR-56. */
    data object SignInBlocked : EngineEvent

    /** A TLS certificate error; the load was cancelled, never proceeded (§5.1). */
    data object SslErrorCancelled : EngineEvent
}
