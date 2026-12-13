package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class HorizontalWheelSignTest {
    @Test
    fun mouseSignChangesAtM145AndIncludesFinalM146Rule() {
        assertEquals(-1, horizontalWheelSign(143))
        assertEquals(-1, horizontalWheelSign(144))
        assertEquals(1, horizontalWheelSign(145))
        assertEquals(1, horizontalWheelSign(146))
        assertEquals(1, horizontalWheelSign(158))
        assertEquals(-1, horizontalWheelSign(null))
    }

    @Test
    fun majorUsesTheInstalledPackageVersion() {
        assertEquals(143, webViewMajor("143.0.7499.192"))
        assertEquals(158, webViewMajor("158.0.1"))
        assertEquals(null, webViewMajor("vendor"))
        assertEquals(null, webViewMajor(null))
    }
}
