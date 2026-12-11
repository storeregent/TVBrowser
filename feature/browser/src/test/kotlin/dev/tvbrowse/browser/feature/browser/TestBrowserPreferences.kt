package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.BrowserPreferenceValues
import dev.tvbrowse.browser.core.engine.BrowserPreferences
import dev.tvbrowse.browser.core.engine.Distribution
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.engine.SearchEngine
import kotlinx.coroutines.flow.MutableStateFlow

internal class TestBrowserPreferences : BrowserPreferences {
    override val values = MutableStateFlow(BrowserPreferenceValues.defaults(Distribution.Gms))

    override suspend fun completeFirstRun(engine: SearchEngine?, suggestionsEnabled: Boolean) {
        values.value = values.value.copy(
            firstRunComplete = true,
            engine = engine,
            suggestionsEnabled = suggestionsEnabled,
        )
    }

    override suspend fun setSearchEngine(engine: SearchEngine?) {
        values.value = values.value.copy(engine = engine)
    }
    override suspend fun setSuggestionsEnabled(enabled: Boolean) {
        values.value = values.value.copy(suggestionsEnabled = enabled)
    }
    override suspend fun setSafeBrowsingEnabled(enabled: Boolean) {
        values.value = values.value.copy(safeBrowsingEnabled = enabled)
    }
    override suspend fun setPageInputMode(mode: PageInputMode) {
        values.value = values.value.copy(pageInputMode = mode)
    }
}
