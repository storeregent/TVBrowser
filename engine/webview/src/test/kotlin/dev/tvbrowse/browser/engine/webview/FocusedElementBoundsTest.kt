package dev.tvbrowse.browser.engine.webview

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusedElementBoundsTest {
    @Test
    fun validBoundsAndNoFocusedElementAreDistinct() {
        assertEquals(FocusBoundsResult.None, parseFocusBounds("null"))
        assertEquals(
            FocusBoundsResult.Visible(FocusedElementBounds(1.5, 2.0, 90.0, 30.0)),
            parseFocusBounds("[1.5, 2, 9e1, 30]"),
        )
    }

    @Test
    fun malformedOversizedAndImpossibleValuesAreIgnored() {
        listOf(
            null, "", "[]", "[0,0,1]", "[0,0,1,2,3]", "[0,0,0,2]", "[0,1,2,1]",
            "[-1,0,1,2]", "[0,0,1000001,2]", "[0,0,1e999,2]", "[NaN,0,1,2]",
            "[0,0,1,2]junk", "null ", "\"invalid\"", "[0,0,1,2]" + " ".repeat(200),
        ).forEach { assertEquals("result $it", FocusBoundsResult.Invalid, parseFocusBounds(it)) }
    }
}
