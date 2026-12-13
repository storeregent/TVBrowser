package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.ui.PageFocusRect
import dev.tvbrowse.browser.core.ui.PageFocusResult
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusIndicationGeometryTest {
    private val bounds = PageFocusRect(10f, 10f, 300f, 100f)

    @Test
    fun unionPadsAndClipsToVisibleElement() {
        val lines = listOf(PageFocusRect(10f, 12f, 100f, 30f), PageFocusRect(20f, 30f, 150f, 50f))
        assertEquals(
            PageFocusRect(10f, 10f, 153f, 53f),
            focusIndicationRect(PageFocusResult.Visible(bounds, lines), 3f, 24f, 20f),
        )
    }

    @Test
    fun noLinesOrTooSmallUseTheClippedElement() {
        assertEquals(bounds, focusIndicationRect(PageFocusResult.Visible(bounds), 3f, 24f, 20f))
        val tiny = listOf(PageFocusRect(11f, 12f, 20f, 18f))
        assertEquals(bounds, focusIndicationRect(PageFocusResult.Visible(bounds, tiny), 3f, 24f, 20f))
    }
}
