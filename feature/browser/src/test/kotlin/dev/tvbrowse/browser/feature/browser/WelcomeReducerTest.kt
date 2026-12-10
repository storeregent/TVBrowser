package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WelcomeReducerTest {
    @Test
    fun noEngineIsSelectedAndSuggestionsAreOnInitially() {
        val state = WelcomeState()
        assertNull(state.engine)
        assertTrue(state.suggestionsEnabled)
    }

    @Test
    fun selectionAndSuggestionChangesStayDraftUntilContinue() {
        val engine = WelcomeReducer.reduce(WelcomeState(), WelcomeAction.SelectEngine(SearchEngine.Ecosia))
        val updated = WelcomeReducer.reduce(engine.state, WelcomeAction.SetSuggestions(false))
        assertEquals(SearchEngine.Ecosia, updated.state.engine)
        assertFalse(updated.state.suggestionsEnabled)
        assertNull(updated.effect)
        val finish = WelcomeReducer.reduce(updated.state, WelcomeAction.Continue)
        assertEquals(WelcomeEffect.CompleteFirstRun(SearchEngine.Ecosia, false), finish.effect)
    }

    @Test
    fun continueWithoutEngineCompletesFirstRun() {
        val result = WelcomeReducer.reduce(WelcomeState(), WelcomeAction.Continue)
        assertEquals(WelcomeEffect.CompleteFirstRun(null, true), result.effect)
    }

    @Test
    fun backExitsWithoutCompletingOrPersistingTheDraft() {
        val draft = WelcomeState(engine = SearchEngine.Bing, suggestionsEnabled = false)
        val result = WelcomeReducer.reduce(draft, WelcomeAction.Back)
        assertEquals(WelcomeEffect.Exit, result.effect)
    }
}
