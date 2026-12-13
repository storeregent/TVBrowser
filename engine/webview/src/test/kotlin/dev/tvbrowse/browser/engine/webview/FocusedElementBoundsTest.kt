package dev.tvbrowse.browser.engine.webview

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusedElementBoundsTest {
    @Test
    fun validBoundsAndNoFocusedElementAreDistinct() {
        assertEquals(FocusBoundsResult.None, parseFocusBounds("null"))
        val bounds = FocusedElementBounds(1.5, 2.0, 90.0, 30.0)
        assertEquals(FocusBoundsResult.Visible(bounds), parseFocusBounds("[[1.5,2,9e1,30],[]]"))
        val one = FocusedElementBounds(2.0, 3.0, 20.0, 15.0)
        assertEquals(FocusBoundsResult.Visible(bounds, listOf(one)), parseFocusBounds("[[1.5,2,90,30],[[2,3,20,15]]]"))
        val eight = List(8) { "[2,3,20,15]" }.joinToString(",")
        assertEquals(FocusBoundsResult.Visible(bounds, List(8) { one }), parseFocusBounds("[[1.5,2,90,30],[$eight]]"))
    }

    @Test
    fun malformedOversizedAndImpossibleValuesAreIgnored() {
        val nine = List(9) { "[2,3,20,15]" }.joinToString(",")
        listOf(
            null, "", "[]", "[[0,0,1],[]]", "[[0,0,1,2,3],[]]", "[[0,0,0,2],[]]", "[[0,1,2,1],[]]",
            "[[-1,0,1,2],[]]", "[[0,0,1000001,2],[]]", "[[0,0,1e999,2],[]]", "[[NaN,0,1,2],[]]",
            "[[0,0,100,30],[[NaN,3,20,15]]]", "[[0,0,100,30],[$nine]]", "[[0,0,1,2],[[0,0,2,2]]]",
            "[[0,0,1,2],[]]junk", "null ", "\"invalid\"", "[[0,0,1,2],[]]" + " ".repeat(2100),
        ).forEach { assertEquals("result $it", FocusBoundsResult.Invalid, parseFocusBounds(it)) }
    }
}
