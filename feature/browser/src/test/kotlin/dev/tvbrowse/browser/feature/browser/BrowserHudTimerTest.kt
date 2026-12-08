package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.TabManager
import dev.tvbrowse.browser.core.engine.UrlPolicy
import dev.tvbrowse.browser.core.engine.testing.FakeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserHudTimerTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun timerBeginsWhenVisibleAndIsCancelledByANewLoad() = runTest(dispatcher) {
        val viewModel = BrowserViewModel(TabManager(), FakeEngine(), UrlPolicy(false))
        viewModel.onAddressSubmitted("example.com")
        viewModel.onIntent(BrowserIntent.Engine(EngineEvent.PageStarted("https://example.com", 1)))
        advanceTimeBy(5_000)
        assertTrue(viewModel.state.value.hudVisible)
        viewModel.onIntent(BrowserIntent.Engine(EngineEvent.PageVisualCommit("https://example.com/", 1)))
        runCurrent()
        advanceTimeBy(2_000)
        viewModel.onIntent(BrowserIntent.Engine(EngineEvent.PageStarted("https://example.com/next", 2)))
        runCurrent()
        advanceTimeBy(2_000)
        assertTrue(viewModel.state.value.hudVisible)
        viewModel.onIntent(BrowserIntent.Engine(EngineEvent.PageFinished("https://example.com/next", 2)))
        runCurrent()
        advanceTimeBy(3_499)
        runCurrent()
        assertTrue(viewModel.state.value.hudVisible)
        advanceTimeBy(1)
        runCurrent()
        assertFalse(viewModel.state.value.hudVisible)
    }

    @Test
    fun focusedHudIsNotHiddenByAnOldPassiveDeadline() = runTest(dispatcher) {
        val viewModel = BrowserViewModel(TabManager(), FakeEngine(), UrlPolicy(false))
        viewModel.onAddressSubmitted("example.com")
        viewModel.onIntent(BrowserIntent.Engine(EngineEvent.PageStarted("https://example.com", 1)))
        viewModel.onIntent(BrowserIntent.Engine(EngineEvent.PageFinished("https://example.com", 1)))
        runCurrent()
        viewModel.onIntent(BrowserIntent.FocusHud)
        advanceTimeBy(10_000)
        runCurrent()
        assertTrue(viewModel.state.value.hudVisible)
        assertTrue(viewModel.state.value.hudFocused)
    }
}
