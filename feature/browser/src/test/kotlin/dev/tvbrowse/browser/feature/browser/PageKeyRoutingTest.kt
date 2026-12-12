package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.PageInputMode
import org.junit.Assert.assertEquals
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
}
