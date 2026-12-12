package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.PageDirection
import dev.tvbrowse.browser.core.ui.PageFocusRect
import dev.tvbrowse.browser.core.ui.PageFocusResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnhandledDirectionActionTest {
    @Test
    fun onlyUnhandledNonUpWithNoFocusFallsBack() {
        assertEquals(UnhandledDirectionAction.Hud, unhandledDirectionAction(PageDirection.Up))
        listOf(PageDirection.Down, PageDirection.Left, PageDirection.Right).forEach {
            assertEquals(UnhandledDirectionAction.Query, unhandledDirectionAction(it))
        }
        assertTrue(shouldFallbackForFocus(true, PageFocusResult.None))
        assertFalse(shouldFallbackForFocus(false, PageFocusResult.None))
        assertFalse(shouldFallbackForFocus(true, PageFocusResult.Visible(PageFocusRect(1f, 2f, 3f, 4f))))
        assertFalse(shouldFallbackForFocus(true, PageFocusResult.Invalid))
        assertFalse(shouldFallbackForFocus(true, null))
    }
}
