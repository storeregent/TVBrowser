package dev.tvbrowse.browser.engine.webview

import org.junit.Assert.assertEquals
import org.junit.Test

/** The platform has no public getter for needInitialFocus, so verify the factory's setter value. */
class WebViewFocusDefaultsTest {
    @Test
    fun cursorModeDisablesAutomaticFirstNodeFocus() {
        val writes = mutableListOf<Boolean>()
        configureCursorInitialFocus { writes.add(it) }
        assertEquals(listOf(false), writes)
    }
}
