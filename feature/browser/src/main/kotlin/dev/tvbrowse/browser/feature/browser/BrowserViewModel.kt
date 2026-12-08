package dev.tvbrowse.browser.feature.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tvbrowse.browser.core.engine.BrowserEngine
import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.TabManager
import dev.tvbrowse.browser.core.engine.UrlPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * MVI view model: user intents and engine events go through the pure [BrowserReducer]; the engine command it
 * returns, if any, runs right after the state update. Main thread only.
 */
@HiltViewModel
class BrowserViewModel @Inject constructor(
    tabManager: TabManager,
    private val engine: BrowserEngine,
    private val urlPolicy: UrlPolicy,
) : ViewModel() {
    private val mutableState = MutableStateFlow(BrowserReducer.initialState(openTabs = tabManager.tabs.value.size))

    val state: StateFlow<UiState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            engine.events.collect { event -> onIntent(BrowserIntent.Engine(event)) }
        }
    }

    /** OK on the address field. Bare words are refused, never searched (FD-15: no search engine before W1.3). */
    fun onAddressSubmitted(text: String) {
        onIntent(BrowserIntent.SubmitAddress(urlPolicy.evaluate(text)))
    }

    /** Input disarms the engine guard even if the event is subsequently handled by the page. */
    fun onUserInput() = engine.execute(EngineCommand.UserInput)

    fun onIntent(intent: BrowserIntent) {
        val reduction = BrowserReducer.reduce(mutableState.value, intent)
        mutableState.value = reduction.state
        reduction.command?.let(engine::execute)
    }
}
