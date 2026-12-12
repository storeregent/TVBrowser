package dev.tvbrowse.browser.feature.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tvbrowse.browser.core.engine.BrowserEngine
import dev.tvbrowse.browser.core.engine.BrowserPreferences
import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.engine.SearchEngine
import dev.tvbrowse.browser.core.engine.SearchInput
import dev.tvbrowse.browser.core.engine.SearchInputPolicy
import dev.tvbrowse.browser.core.engine.TabManager
import dev.tvbrowse.browser.core.engine.UrlDecision
import dev.tvbrowse.browser.core.engine.UrlPolicy
import dev.tvbrowse.browser.core.ui.theme.TvMotion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Optional
import javax.inject.Inject

/**
 * MVI view model: user intents and engine events go through the pure [BrowserReducer]; the engine command it
 * returns, if any, runs right after the state update. Main thread only.
 */
@HiltViewModel
@Suppress("TooManyFunctions") // The browser view model owns intents, preferences and the transient input mode.
class BrowserViewModel @Inject constructor(
    tabManager: TabManager,
    private val engine: BrowserEngine,
    private val urlPolicy: UrlPolicy,
    private val preferences: BrowserPreferences,
    private val searchOverride: Optional<SearchUrlOverride> = Optional.empty(),
) : ViewModel() {
    private val mutableState = MutableStateFlow(BrowserReducer.initialState(openTabs = tabManager.tabs.value.size))

    val state: StateFlow<UiState> = mutableState.asStateFlow()
    private var submissionGeneration = 0L
    private val hudTimer = PassiveHudTimer(viewModelScope, TvMotion.HudVisibleMillis)

    init {
        viewModelScope.launch {
            engine.events.collect { event -> onIntent(BrowserIntent.Engine(event)) }
        }
        viewModelScope.launch {
            try {
                preferences.values.collect { values ->
                    if (mutableState.value.pageInputMode != PageInputMode.Scroll) {
                        mutableState.value = mutableState.value.copy(pageInputMode = values.pageInputMode)
                    }
                }
            } catch (_: IOException) {
                mutableState.value = mutableState.value.copy(message = UserMessage.PreferenceStorageError)
            }
        }
    }

    /** Scroll is a temporary reading mode; it is never written to preferences. */
    fun togglePageInputMode() {
        val mode = if (state.value.pageInputMode == PageInputMode.Cursor) PageInputMode.Scroll else PageInputMode.Cursor
        mutableState.value = mutableState.value.copy(pageInputMode = mode)
        onIntent(BrowserIntent.HudFocusLost)
    }

    fun exitScrollMode() {
        if (state.value.pageInputMode == PageInputMode.Scroll) {
            mutableState.value = mutableState.value.copy(pageInputMode = PageInputMode.Cursor)
        }
    }

    /** Search requires an explicit engine; addresses still follow the existing URL/scheme policy. */
    fun onAddressSubmitted(text: String) {
        submissionGeneration += 1
        when (val input = SearchInputPolicy(urlPolicy).evaluate(text)) {
            is SearchInput.Address -> onIntent(BrowserIntent.SubmitAddress(UrlDecision.Allowed(input.url)))
            is SearchInput.Refused -> onIntent(BrowserIntent.SubmitAddress(UrlDecision.Refused(input.reason)))
            is SearchInput.Search -> openSearch(input.query, submissionGeneration)
        }
    }

    private fun openSearch(query: String, generation: Long) {
        viewModelScope.launch {
            try {
                val engine = preferences.values.first().engine
                if (generation != submissionGeneration) return@launch
                if (engine == null) {
                    onIntent(BrowserIntent.OpenSearchPicker(query))
                } else {
                    onIntent(BrowserIntent.SubmitAddress(UrlDecision.Allowed(searchUrl(engine, query))))
                }
            } catch (_: IOException) {
                if (generation == submissionGeneration) {
                    mutableState.value = mutableState.value.copy(message = UserMessage.PreferenceStorageError)
                }
            }
        }
    }

    private fun searchUrl(engine: SearchEngine, query: String): String =
        searchOverride.orElse(null)?.url(engine, query) ?: engine.searchUrl(query)

    /** Persist the explicit choice before navigating; Back can cancel a pending search. */
    fun selectSearchEngine(engine: SearchEngine) {
        val query = mutableState.value.pendingSearch ?: return
        viewModelScope.launch {
            try {
                preferences.setSearchEngine(engine)
                if (mutableState.value.pendingSearch == query) {
                    onIntent(BrowserIntent.CancelSearchPicker)
                    onIntent(BrowserIntent.SubmitAddress(UrlDecision.Allowed(searchUrl(engine, query))))
                }
            } catch (_: IOException) {
                onIntent(BrowserIntent.CancelSearchPicker)
                mutableState.value = mutableState.value.copy(message = UserMessage.PreferenceStorageError)
            }
        }
    }

    /** Input disarms the engine guard even if the event is subsequently handled by the page. */
    fun onUserInput() = engine.execute(EngineCommand.UserInput)

    fun onIntent(intent: BrowserIntent) {
        if (intent == BrowserIntent.Back || intent == BrowserIntent.GoHome) submissionGeneration += 1
        if (intent is BrowserIntent.Engine && intent.event is EngineEvent.PageStarted) exitScrollMode()
        val before = mutableState.value
        val reduction = BrowserReducer.reduce(before, intent)
        val after = if (!before.hudVisible && reduction.state.hudVisible) {
            reduction.state.copy(hudRevealCount = before.hudRevealCount + 1)
        } else {
            reduction.state
        }
        mutableState.value = after
        updateHudTimer(before, after, intent)
        reduction.command?.let(engine::execute)
    }

    /** Own one replaceable job: a new load cancels it, and the first visible terminal event starts it. */
    private fun updateHudTimer(before: UiState, after: UiState, intent: BrowserIntent) {
        if (shouldCancelHudTimer(before, after, intent)) hudTimer.cancel()
        if (shouldScheduleHudTimer(before, after, intent)) {
            hudTimer.schedule { onIntent(BrowserIntent.HidePassiveHud) }
        }
    }

    private fun shouldCancelHudTimer(before: UiState, after: UiState, intent: BrowserIntent): Boolean {
        val navigationStarted = intent is BrowserIntent.Engine && intent.event is EngineEvent.PageStarted
        val newLoad = after.loading && (!before.loading || navigationStarted || intent is BrowserIntent.SubmitAddress)
        return newLoad || after.screen == Screen.Home || after.hudFocused
    }

    private fun shouldScheduleHudTimer(before: UiState, after: UiState, intent: BrowserIntent): Boolean {
        val allowedAddress = intent is BrowserIntent.SubmitAddress && intent.decision is UrlDecision.Allowed
        val sameDocument = allowedAddress && before.screen == Screen.Page && !after.loading
        val passivePage = after.screen == Screen.Page && after.hudVisible && !after.hudFocused
        return (before.loading || sameDocument) && !after.loading && passivePage
    }
}
