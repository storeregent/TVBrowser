package dev.tvbrowse.browser.engine.webview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PageCoordinateConverterTest {
    @Test
    fun cssBoundsUseScreenOffsetScaleAndPageClipping() {
        val converter = PageCoordinateConverter(100f, 50f, 1330f, 665f, 1.33f)
        val rect = converter.screenBounds(FocusedElementBounds(100.0, 50.0, 1100.0, 600.0))
        assertEquals(ScreenFocusRect(233f, 116.5f, 1430f, 715f), rect)
        assertEquals(100f to 50f, converter.cssPoint(133f, 66.5f))
    }

    @Test
    fun fullscreenUsesTheActiveTargetsOwnOffsetAndBounds() {
        val converter = PageCoordinateConverter(0f, 0f, 1920f, 1080f, 2f)
        assertEquals(
            ScreenFocusRect(20f, 40f, 60f, 80f),
            converter.screenBounds(FocusedElementBounds(10.0, 20.0, 30.0, 40.0)),
        )
        assertNull(converter.screenBounds(FocusedElementBounds(1100.0, 20.0, 1200.0, 40.0)))
        assertNull(converter.copy(scale = 0f).cssPoint(1f, 2f))
    }
}
