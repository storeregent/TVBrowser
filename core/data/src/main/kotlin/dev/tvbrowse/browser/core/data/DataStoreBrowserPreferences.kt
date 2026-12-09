package dev.tvbrowse.browser.core.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.tvbrowse.browser.core.engine.BrowserPreferenceValues
import dev.tvbrowse.browser.core.engine.BrowserPreferences
import dev.tvbrowse.browser.core.engine.Distribution
import dev.tvbrowse.browser.core.engine.SearchEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** DataStore serializes writes and performs file I/O in its injected, application-owned IO scope. */
class DataStoreBrowserPreferences(
    private val store: DataStore<Preferences>,
    private val distribution: Distribution,
) : BrowserPreferences {
    override val values: Flow<BrowserPreferenceValues> = store.data.map { stored ->
        val defaults = BrowserPreferenceValues.defaults(distribution)
        BrowserPreferenceValues(
            firstRunComplete = stored[FIRST_RUN_COMPLETE] ?: defaults.firstRunComplete,
            engine = SearchEngine.fromId(stored[ENGINE]),
            suggestionsEnabled = stored[SUGGESTIONS] ?: defaults.suggestionsEnabled,
            safeBrowsingEnabled = distribution == Distribution.Gms &&
                (stored[SAFE_BROWSING] ?: defaults.safeBrowsingEnabled),
        )
    }.distinctUntilChanged()

    override suspend fun completeFirstRun(engine: SearchEngine?, suggestionsEnabled: Boolean) {
        store.edit { values ->
            if (engine == null) values.remove(ENGINE) else values[ENGINE] = engine.id
            values[SUGGESTIONS] = suggestionsEnabled
            values[FIRST_RUN_COMPLETE] = true
        }
    }

    override suspend fun setSearchEngine(engine: SearchEngine?) {
        store.edit { if (engine == null) it.remove(ENGINE) else it[ENGINE] = engine.id }
    }

    override suspend fun setSuggestionsEnabled(enabled: Boolean) {
        store.edit { it[SUGGESTIONS] = enabled }
    }

    override suspend fun setSafeBrowsingEnabled(enabled: Boolean) {
        store.edit { it[SAFE_BROWSING] = distribution == Distribution.Gms && enabled }
    }

    private companion object {
        val FIRST_RUN_COMPLETE = booleanPreferencesKey("first_run_complete")
        val ENGINE = stringPreferencesKey("search_engine")
        val SUGGESTIONS = booleanPreferencesKey("suggestions_enabled")
        val SAFE_BROWSING = booleanPreferencesKey("safe_browsing_enabled")
    }
}
