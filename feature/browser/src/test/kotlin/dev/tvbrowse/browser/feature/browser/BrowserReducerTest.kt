package dev.tvbrowse.browser.feature.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class BrowserReducerTest {
    @Test
    fun initialStateIsHomeWithOneTab() {
        assertEquals(UiState(screen = Screen.Home, openTabs = 1), BrowserReducer.initialState(openTabs = 1))
    }

    @Test
    fun backOnHomeKeepsHome() {
        val home = BrowserReducer.initialState(openTabs = 1)

        assertEquals(home, BrowserReducer.reduce(home, BrowserIntent.Back))
    }

    @Test
    fun backDecisionOnHomeIsSystemFinishes() {
        val home = BrowserReducer.initialState(openTabs = 1)

        assertEquals(BackDecision.SystemFinishes, BrowserReducer.backDecision(home))
    }
}
