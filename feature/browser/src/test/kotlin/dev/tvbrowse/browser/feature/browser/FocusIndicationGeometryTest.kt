package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.ui.PageFocusRect
import dev.tvbrowse.browser.core.ui.PageFocusResult
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusIndicationGeometryTest {
    private val bounds = PageFocusRect(10f, 10f, 300f, 100f)
    private val page = PageFocusRect(0f, 0f, 400f, 200f)

    @Test
    fun unionPadsPastElementEdgeButStaysInPage() {
        val lines = listOf(PageFocusRect(10f, 12f, 100f, 30f), PageFocusRect(20f, 30f, 150f, 50f))
        assertEquals(
            PageFocusRect(7f, 9f, 153f, 53f),
            focusIndicationRect(PageFocusResult.Visible(bounds, lines), page, 3f, 24f, 20f),
        )
        val pageAtEdge = PageFocusRect(10f, 10f, 400f, 200f)
        assertEquals(
            PageFocusRect(10f, 10f, 153f, 53f),
            focusIndicationRect(PageFocusResult.Visible(bounds, lines), pageAtEdge, 3f, 24f, 20f),
        )
    }

    @Test
    fun noLinesUseElementAndSmallLinesGrowAroundCentre() {
        assertEquals(bounds, focusIndicationRect(PageFocusResult.Visible(bounds), page, 3f, 24f, 20f))
        val tiny = listOf(PageFocusRect(100f, 40f, 110f, 46f))
        assertEquals(
            PageFocusRect(90f, 30f, 120f, 56f),
            focusIndicationRect(PageFocusResult.Visible(bounds, tiny), page, 3f, 24f, 20f),
        )
        val nearEdge = listOf(PageFocusRect(11f, 11f, 16f, 15f))
        assertEquals(
            PageFocusRect(7f, 7f, 28.5f, 26f),
            focusIndicationRect(PageFocusResult.Visible(bounds, nearEdge), page, 3f, 24f, 20f),
        )
    }
}
