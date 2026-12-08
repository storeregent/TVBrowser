package dev.tvbrowse.browser.feature.browser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tvbrowse.browser.core.engine.BrowserEngine
import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.TabManager
import dev.tvbrowse.browser.core.engine.UrlDecision
import dev.tvbrowse.browser.core.engine.UrlPolicy
import dev.tvbrowse.browser.core.ui.theme.TvMotion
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
    private val hudTimer = PassiveHudTimer(viewModelScope, TvMotion.HudVisibleMillis)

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
