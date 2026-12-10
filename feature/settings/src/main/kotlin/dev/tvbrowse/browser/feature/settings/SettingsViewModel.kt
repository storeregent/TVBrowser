package dev.tvbrowse.browser.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tvbrowse.browser.core.engine.BrowserPreferenceValues
import dev.tvbrowse.browser.core.engine.BrowserPreferences
import dev.tvbrowse.browser.core.engine.Distribution
import dev.tvbrowse.browser.core.engine.SearchEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: BrowserPreferences,
    val distribution: Distribution,
) : ViewModel() {
    private val mutableError = MutableStateFlow(false)
    val error = mutableError.asStateFlow()
    val values: StateFlow<BrowserPreferenceValues?> = preferences.values.catch { failure ->
        if (failure is IOException) mutableError.value = true else throw failure
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setEngine(engine: SearchEngine) = save { preferences.setSearchEngine(engine) }
    fun setSuggestions(enabled: Boolean) = save { preferences.setSuggestionsEnabled(enabled) }
    fun setSafeBrowsing(enabled: Boolean) = save { preferences.setSafeBrowsingEnabled(enabled) }

    private fun save(write: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                write()
                mutableError.value = false
            } catch (_: IOException) {
                mutableError.value = true
            }
        }
    }
}
