package dev.tvbrowse.browser.feature.browser

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tvbrowse.browser.core.engine.TabManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** MVI view model: the UI sends [BrowserIntent]s, the pure [BrowserReducer] produces the next [UiState]. */
@HiltViewModel
class BrowserViewModel @Inject constructor(tabManager: TabManager) : ViewModel() {
    private val mutableState = MutableStateFlow(BrowserReducer.initialState(openTabs = tabManager.tabs.value.size))

    val state: StateFlow<UiState> = mutableState.asStateFlow()

    fun onIntent(intent: BrowserIntent) {
        mutableState.update { current -> BrowserReducer.reduce(current, intent) }
    }
}
