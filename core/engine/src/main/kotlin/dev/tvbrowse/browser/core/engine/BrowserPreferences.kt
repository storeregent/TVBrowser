package dev.tvbrowse.browser.core.engine

import kotlinx.coroutines.flow.Flow

/** Browser chrome always uses D-pad focus; Scroll is a transient page-only mode. */
enum class PageInputMode { Cursor, Focus, Scroll }

/** Immutable, application-owned preferences. No default search engine is selected (FD-15). */
data class BrowserPreferenceValues(
    val firstRunComplete: Boolean,
    val engine: SearchEngine?,
    val suggestionsEnabled: Boolean,
    val safeBrowsingEnabled: Boolean,
    val pageInputMode: PageInputMode = PageInputMode.Cursor,
) {
    companion object {
        fun defaults(distribution: Distribution) = BrowserPreferenceValues(
            firstRunComplete = false,
            engine = null,
            suggestionsEnabled = true,
            safeBrowsingEnabled = distribution == Distribution.Gms,
        )
    }
}

/** Storage boundary; implementations read and write off the main thread. */
interface BrowserPreferences {
    val values: Flow<BrowserPreferenceValues>

    /** Commit the first-run choices and completion together so a restart cannot observe a half-complete setup. */
    suspend fun completeFirstRun(engine: SearchEngine?, suggestionsEnabled: Boolean)
    suspend fun setSearchEngine(engine: SearchEngine?)
    suspend fun setSuggestionsEnabled(enabled: Boolean)
    suspend fun setSafeBrowsingEnabled(enabled: Boolean)
    suspend fun setPageInputMode(mode: PageInputMode)
}
