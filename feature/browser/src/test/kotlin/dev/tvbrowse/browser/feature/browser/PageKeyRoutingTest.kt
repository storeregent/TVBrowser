package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.PageInputMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageKeyRoutingTest {
    @Test
    fun pageKeyOwnershipMatchesTheModeTable() {
        val rows = listOf(
            PageInputMode.Cursor to listOf(PageKeyOwner.Cursor, PageKeyOwner.Cursor),
            PageInputMode.Focus to listOf(PageKeyOwner.NativePage, PageKeyOwner.NativePage),
            PageInputMode.Scroll to listOf(PageKeyOwner.Scroll, PageKeyOwner.CursorRestore),
        )
        rows.forEach { (mode, owners) ->
            assertEquals(owners[0], pageKeyOwner(mode, PageKey.Direction))
            assertEquals(owners[1], pageKeyOwner(mode, PageKey.ShortOk))
            assertEquals(PageKeyOwner.Hud, pageKeyOwner(mode, PageKey.LongOk))
            assertEquals(PageKeyOwner.Hud, pageKeyOwner(mode, PageKey.Menu))
            assertEquals(PageKeyOwner.Back, pageKeyOwner(mode, PageKey.Back))
        }
    }

    @Test
    fun menuWithNoFocusOwnerIsStillRoutedToHudOnUnblockedPage() {
        // Focus ownership is deliberately not an input to the gate.
        assertTrue(pageHudKeysAllowed(onPage = true, blocked = false, fullscreen = false))
        assertEquals(PageKeyOwner.Hud, pageKeyOwner(PageInputMode.Focus, PageKey.Menu))
        assertEquals(PageKeyOwner.Hud, pageKeyOwner(PageInputMode.Focus, PageKey.LongOk))
        assertFalse(pageHudKeysAllowed(onPage = false, blocked = false, fullscreen = false))
        assertFalse(pageHudKeysAllowed(onPage = true, blocked = true, fullscreen = false))
        assertFalse(pageHudKeysAllowed(onPage = true, blocked = false, fullscreen = true))
    }

    @Test
    fun fullscreenCapturesOkButDoesNotOpenHud() {
        assertTrue(pageKeysAllowed(onPage = true, blocked = false))
        assertEquals(PageKeyOwner.Cursor, pageKeyOwner(PageInputMode.Cursor, PageKey.ShortOk))
        assertEquals(PageKeyOwner.Hud, pageKeyOwner(PageInputMode.Cursor, PageKey.LongOk))
        assertFalse(pageHudKeysAllowed(onPage = true, blocked = false, fullscreen = true))
        assertTrue(pageHudKeysAllowed(onPage = true, blocked = false, fullscreen = false))
        assertFalse(pageKeysAllowed(onPage = true, blocked = true))
        assertFalse(pageKeysAllowed(onPage = false, blocked = false))
    }
}
