package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.TabManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class BrowserViewModelTest {
    @Test
    fun startsOnHomeWithTheSingleTab() = runTest {
        val viewModel = BrowserViewModel(TabManager())

        assertEquals(UiState(screen = Screen.Home, openTabs = 1), viewModel.state.first())
    }

    @Test
    fun backOnHomeLeavesStateUnchanged() = runTest {
        val viewModel = BrowserViewModel(TabManager())
        val before = viewModel.state.first()

        viewModel.onIntent(BrowserIntent.Back)

        assertEquals(before, viewModel.state.first())
    }
}
