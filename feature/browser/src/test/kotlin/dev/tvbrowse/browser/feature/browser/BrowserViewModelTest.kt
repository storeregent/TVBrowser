package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.engine.RefusalReason
import dev.tvbrowse.browser.core.engine.SearchEngine
import dev.tvbrowse.browser.core.engine.TabManager
import dev.tvbrowse.browser.core.engine.UrlPolicy
import dev.tvbrowse.browser.core.engine.testing.FakeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Dispatchers.setMain / resetMain are experimental in kotlinx-coroutines-test.
@OptIn(ExperimentalCoroutinesApi::class)
class BrowserViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val engine = FakeEngine()
    private val preferences = TestBrowserPreferences()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): BrowserViewModel =
        BrowserViewModel(TabManager(), engine, UrlPolicy(allowChromeTestUrls = false), preferences)
            .also { advanceUntilIdle() }

    @Test
    fun startsOnHomeWithTheSingleTab() = runTest(dispatcher) {
        assertEquals(UiState(screen = Screen.Home, openTabs = 1), viewModel().state.value)
    }

    @Test
    fun modesCyclePersistChoicesAndRestoreAfterTemporaryModes() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.togglePageInputMode()
        advanceUntilIdle()
        assertEquals(PageInputMode.Focus, viewModel.state.value.pageInputMode)
        assertEquals(PageInputMode.Focus, preferences.values.value.pageInputMode)
        viewModel.togglePageInputMode()
        assertEquals(PageInputMode.Scroll, viewModel.state.value.pageInputMode)
        assertEquals(PageInputMode.Focus, preferences.values.value.pageInputMode)
        viewModel.exitScrollMode()
        assertEquals(PageInputMode.Cursor, viewModel.state.value.pageInputMode)
        viewModel.onIntent(BrowserIntent.Engine(EngineEvent.PageStarted("https://example.com/", 1)))
        assertEquals(PageInputMode.Focus, viewModel.state.value.pageInputMode)
        viewModel.fallbackFromFocus()
        assertEquals(PageInputMode.Cursor, viewModel.state.value.pageInputMode)
        assertEquals(PageInputMode.Focus, preferences.values.value.pageInputMode)
        viewModel.onIntent(BrowserIntent.Engine(EngineEvent.PageStarted("https://example.com/next", 2)))
        assertEquals(PageInputMode.Focus, viewModel.state.value.pageInputMode)
        viewModel.togglePageInputMode()
        viewModel.togglePageInputMode()
        advanceUntilIdle()
        assertEquals(PageInputMode.Cursor, preferences.values.value.pageInputMode)
    }

    @Test
    fun togglingModeClosesTheOpenHud() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.onAddressSubmitted("example.com")
        viewModel.onIntent(BrowserIntent.OpenHudMenu)
        assertTrue(viewModel.state.value.hudMenuOpen)
        viewModel.togglePageInputMode()
        assertEquals(PageInputMode.Focus, viewModel.state.value.pageInputMode)
        assertEquals(false, viewModel.state.value.hudMenuOpen)
        assertEquals(false, viewModel.state.value.hudFocused)
    }

    @Test
    fun anAddressIsNormalizedAndLoaded() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.onAddressSubmitted("  example.com ")

        assertEquals(listOf(EngineCommand.LoadUrl("https://example.com", newRoot = true)), engine.commands)
        assertEquals(Screen.Page, viewModel.state.value.screen)
    }

    @Test
    fun bareWordsOpenPickerWhenNoEngineIsChosen() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.onAddressSubmitted("weather")

        advanceUntilIdle()
        assertTrue(engine.commands.isEmpty())
        assertEquals("weather", viewModel.state.value.pendingSearch)
        viewModel.selectSearchEngine(SearchEngine.Ecosia)
        advanceUntilIdle()
        assertEquals(SearchEngine.Ecosia, preferences.values.value.engine)
        assertEquals(
            EngineCommand.LoadUrl("https://www.ecosia.org/search?q=weather", newRoot = true),
            engine.commands.last(),
        )
    }

    @Test
    fun chosenEngineSearchesAndBackCancelsPickerWithoutNavigating() = runTest(dispatcher) {
        preferences.setSearchEngine(SearchEngine.Bing)
        val viewModel = viewModel()
        viewModel.onAddressSubmitted("weather lahore")
        advanceUntilIdle()
        assertEquals(
            EngineCommand.LoadUrl("https://www.bing.com/search?q=weather%20lahore", newRoot = true),
            engine.commands.last(),
        )
        preferences.setSearchEngine(null)
        viewModel.onAddressSubmitted("cats")
        advanceUntilIdle()
        assertEquals("cats", viewModel.state.value.pendingSearch)
        viewModel.onIntent(BrowserIntent.Back)
        assertEquals(null, viewModel.state.value.pendingSearch)
    }

    @Test
    fun chromeCrashIsRefusedWhenTestUrlsAreOff() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.onAddressSubmitted("chrome://crash")

        assertTrue(engine.commands.isEmpty())
        assertEquals(UserMessage.Refused(RefusalReason.UnsupportedScheme), viewModel.state.value.message)
    }

    @Test
    fun engineEventsReachTheStateAndBackRunsGoBack() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.onAddressSubmitted("https://a.example/")

        engine.emit(EngineEvent.HistoryChanged(canGoBack = true, currentUrl = "https://a.example/b"))
        advanceUntilIdle()
        viewModel.onIntent(BrowserIntent.Back)

        assertEquals(EngineCommand.GoBack, engine.commands.last())
        assertEquals("https://a.example/b", viewModel.state.value.pageUrl)
    }

    @Test
    fun aRecoveryEventKeepsThePageAndBackThenShowsHome() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.onAddressSubmitted("https://a.example/")
        engine.emit(EngineEvent.HistoryChanged(canGoBack = true, currentUrl = "https://a.example/b"))

        engine.emit(EngineEvent.RendererRecovered(count = 1, reloading = true))
        advanceUntilIdle()
        viewModel.onIntent(BrowserIntent.Back)

        assertEquals(Screen.Home, viewModel.state.value.screen)
        assertEquals(
            listOf(EngineCommand.LoadUrl("https://a.example/", newRoot = true), EngineCommand.StopForHome),
            engine.commands,
        )
    }
}
