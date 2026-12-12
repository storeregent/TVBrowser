package dev.tvbrowse.browser.core.data

import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.tvbrowse.browser.core.engine.BrowserPreferenceValues
import dev.tvbrowse.browser.core.engine.BrowserPreferences
import dev.tvbrowse.browser.core.engine.Distribution
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.engine.SearchEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.File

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
            pageInputMode = PageInputMode.entries.firstOrNull {
                it.name == stored[PAGE_INPUT_MODE] && it != PageInputMode.Scroll
            } ?: PageInputMode.Cursor,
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

    override suspend fun setPageInputMode(mode: PageInputMode) {
        store.edit { it[PAGE_INPUT_MODE] = if (mode == PageInputMode.Scroll) PageInputMode.Cursor.name else mode.name }
    }

    companion object {
        /** A corrupt preferences file is replaced with defaults; other I/O failures are reported to the caller. */
        fun create(
            produceFile: () -> File,
            scope: CoroutineScope,
            distribution: Distribution,
        ): DataStoreBrowserPreferences {
            val store = PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                migrations = listOf(ScrollModeMigration),
                scope = scope,
                produceFile = produceFile,
            )
            return DataStoreBrowserPreferences(store, distribution)
        }

        private val FIRST_RUN_COMPLETE = booleanPreferencesKey("first_run_complete")
        private val ENGINE = stringPreferencesKey("search_engine")
        private val SUGGESTIONS = booleanPreferencesKey("suggestions_enabled")
        private val SAFE_BROWSING = booleanPreferencesKey("safe_browsing_enabled")
        private val PAGE_INPUT_MODE = stringPreferencesKey("page_input_mode")
    }
}

/** One-time migration of the obsolete persisted reading mode, before any preferences are emitted. */
internal object ScrollModeMigration : DataMigration<Preferences> {
    private val key = stringPreferencesKey("page_input_mode")

    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        currentData[key] == PageInputMode.Scroll.name

    override suspend fun migrate(currentData: Preferences): Preferences = currentData.toMutablePreferences().apply {
        this[key] = PageInputMode.Cursor.name
    }

    override suspend fun cleanUp() = Unit
}
