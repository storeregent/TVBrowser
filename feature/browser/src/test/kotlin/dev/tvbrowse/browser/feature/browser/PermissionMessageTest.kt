package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class PermissionMessageTest {
    @Test
    fun deniedSitePermissionsHaveAnInformationalMessage() {
        val page = UiState(screen = Screen.Page, openTabs = 1)
        val location = BrowserReducer.reduce(page, BrowserIntent.Engine(EngineEvent.LocationUnsupported))
        val media = BrowserReducer.reduce(page, BrowserIntent.Engine(EngineEvent.MediaPermissionUnsupported))
        assertEquals(UserMessage.LocationUnsupported, location.state.message)
        assertEquals(UserMessage.MediaPermissionUnsupported, media.state.message)
    }
}
