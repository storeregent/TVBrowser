package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.BrowserPreferenceValues
import dev.tvbrowse.browser.core.engine.BrowserPreferences
import dev.tvbrowse.browser.core.engine.Distribution
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.engine.SafeBrowsingController
import dev.tvbrowse.browser.core.engine.SearchEngine
import dev.tvbrowse.browser.core.engine.WebViewStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class StartupViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val preferences = FakePreferences()
    private val safeBrowsing = SafeBrowsingController { }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun firstRunKeepsDraftUntilContinueThenOpensHome() = runTest(dispatcher) {
        val model = StartupViewModel(preferences, WebViewStatus.Supported("143"), safeBrowsing)
        assertEquals(StartupRoute.Loading, model.route.value)
        advanceUntilIdle()
        assertEquals(StartupRoute.Welcome, model.route.value)
        model.onWelcomeAction(WelcomeAction.SelectEngine(SearchEngine.Bing))
        model.onWelcomeAction(WelcomeAction.SetSuggestions(false))
        assertEquals(BrowserPreferenceValues.defaults(Distribution.Gms), preferences.values.value)
        model.onWelcomeAction(WelcomeAction.Continue)
        advanceUntilIdle()
        assertEquals(StartupRoute.Browser, model.route.value)
        assertEquals(BrowserPreferenceValues(true, SearchEngine.Bing, false, true), preferences.values.value)
    }

    @Test
    fun continueWithoutAnEngineAndRelaunchSkipWelcome() = runTest(dispatcher) {
        val first = StartupViewModel(preferences, WebViewStatus.Supported("143"), safeBrowsing)
        advanceUntilIdle()
        first.onWelcomeAction(WelcomeAction.Continue)
        advanceUntilIdle()
        assertEquals(StartupRoute.Browser, first.route.value)
        assertEquals(null, preferences.values.value.engine)
        val relaunched = StartupViewModel(preferences, WebViewStatus.Supported("143"), safeBrowsing)
        advanceUntilIdle()
        assertEquals(StartupRoute.Browser, relaunched.route.value)
    }

    @Test
    fun storedSafeBrowsingIsAppliedBeforeBrowserAndUpdatedAfterwards() = runTest(dispatcher) {
        preferences.completeFirstRun(null, true)
        preferences.setSafeBrowsingEnabled(false)
        val applied = mutableListOf<Boolean>()
        val model = StartupViewModel(
            preferences,
            WebViewStatus.Supported("143"),
            SafeBrowsingController { applied.add(it) },
        )
        advanceUntilIdle()
        assertEquals(listOf(false), applied)
        assertEquals(StartupRoute.Browser, model.route.value)
        preferences.setSafeBrowsingEnabled(true)
        advanceUntilIdle()
        assertEquals(listOf(false, true), applied)
    }

    @Test
    fun missingOrOldWebViewTakesPrecedenceOverWelcome() = runTest(dispatcher) {
        val missing = StartupViewModel(preferences, WebViewStatus.Missing, safeBrowsing)
        val old = StartupViewModel(preferences, WebViewStatus.TooOld("120", 120), safeBrowsing)
        assertEquals(StartupRoute.WebViewMissing, missing.route.value)
        assertEquals(StartupRoute.WebViewTooOld, old.route.value)
        advanceUntilIdle()
        assertEquals(StartupRoute.WebViewMissing, missing.route.value)
        assertEquals(StartupRoute.WebViewTooOld, old.route.value)
    }

    @Test
    fun otherIoFailuresStillShowStorageError() = runTest(dispatcher) {
        val failing = object : BrowserPreferences by preferences {
            override val values = flow<BrowserPreferenceValues> { throw IOException("disk unavailable") }
        }
        val model = StartupViewModel(failing, WebViewStatus.Supported("143"), safeBrowsing)
        advanceUntilIdle()
        assertEquals(StartupRoute.StorageError, model.route.value)
    }

    private class FakePreferences : BrowserPreferences {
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
}
