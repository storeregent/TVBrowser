package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionMessageTest {
    @Test
    fun deniedSitePermissionsHaveAnInformationalMessage() {
        val page = UiState(screen = Screen.Page, openTabs = 1)
        val location = BrowserReducer.reduce(
            page,
            BrowserIntent.Engine(EngineEvent.LocationUnsupported("https://a.example")),
        )
        val media = BrowserReducer.reduce(page, BrowserIntent.Engine(EngineEvent.MediaPermissionUnsupported))
        assertEquals(UserMessage.LocationUnsupported, location.state.message)
        assertEquals(UserMessage.MediaPermissionUnsupported, media.state.message)
    }

    @Test
    fun locationMessageIsAtMostOncePerOriginPerPageLoad() {
        fun event(state: UiState, event: EngineEvent) = BrowserReducer.reduce(state, BrowserIntent.Engine(event)).state
        val page = UiState(screen = Screen.Page, openTabs = 1)
        val first = event(page, EngineEvent.LocationUnsupported("https://a.example"))
        assertEquals(UserMessage.LocationUnsupported, first.message)
        val cleared = first.copy(message = null)
        assertEquals(cleared, event(cleared, EngineEvent.LocationUnsupported("https://a.example")))
        val other = event(cleared, EngineEvent.LocationUnsupported("https://b.example"))
        assertEquals(UserMessage.LocationUnsupported, other.message)
        val afterNull = event(other.copy(message = null), EngineEvent.LocationUnsupported(null))
        assertEquals(UserMessage.LocationUnsupported, afterNull.message)
        val clearedNull = afterNull.copy(message = null)
        assertEquals(clearedNull, event(clearedNull, EngineEvent.LocationUnsupported(null)))
        val nextLoad = event(afterNull, EngineEvent.PageStarted("https://a.example/next", 1))
        assertEquals(emptySet<String?>(), nextLoad.locationNotifiedOrigins)
        val again = event(nextLoad, EngineEvent.LocationUnsupported("https://a.example"))
        assertEquals(UserMessage.LocationUnsupported, again.message)
        val home = UiState(screen = Screen.Home, openTabs = 1)
        assertEquals(home, event(home, EngineEvent.LocationUnsupported("https://a.example")))
    }
}
