package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.SearchEngine

/** Choices remain a draft until Continue; Back exits without completing or saving first run. */
data class WelcomeState(val engine: SearchEngine? = null, val suggestionsEnabled: Boolean = true)

sealed interface WelcomeAction {
    data class SelectEngine(val engine: SearchEngine) : WelcomeAction
    data class SetSuggestions(val enabled: Boolean) : WelcomeAction
    data object Continue : WelcomeAction
    data object Back : WelcomeAction
}

sealed interface WelcomeEffect {
    data class CompleteFirstRun(val engine: SearchEngine?, val suggestionsEnabled: Boolean) : WelcomeEffect
    data object Exit : WelcomeEffect
}

data class WelcomeReduction(val state: WelcomeState, val effect: WelcomeEffect? = null)

/** Pure first-run decision; the owner performs storage and navigation effects. */
object WelcomeReducer {
    fun reduce(state: WelcomeState, action: WelcomeAction): WelcomeReduction = when (action) {
        is WelcomeAction.SelectEngine -> WelcomeReduction(state.copy(engine = action.engine))
        is WelcomeAction.SetSuggestions -> WelcomeReduction(state.copy(suggestionsEnabled = action.enabled))
        WelcomeAction.Continue -> WelcomeReduction(
            state,
            WelcomeEffect.CompleteFirstRun(state.engine, state.suggestionsEnabled),
        )
        WelcomeAction.Back -> WelcomeReduction(state, WelcomeEffect.Exit)
    }
}
