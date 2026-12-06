package dev.tvbrowse.browser.feature.browser

/** Screens of the browser feature. W1.1 has only Home. */
enum class Screen {
    Home,
}

/** Immutable UI state (TECH_SPEC §3.4 MVI). */
data class UiState(val screen: Screen, val openTabs: Int)

/** User intents. W1.1 knows only Back. */
sealed interface BrowserIntent {
    data object Back : BrowserIntent
}

/** Who handles a Back press (TECH_SPEC §3.5 Back callback stack). */
enum class BackDecision {
    /** No app callback is enabled; the system finishes the Activity. */
    SystemFinishes,

    /** An app callback is enabled and consumes Back. */
    AppHandles,
}
