package dev.tvbrowse.browser.engine.webview

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class PageScriptTest {
    @Test
    fun scalarJsonSchemaIsStrictAndBounded() {
        assertEquals(ScrollUpResult.Yes, parseScrollUpResult("true"))
        assertEquals(ScrollUpResult.No, parseScrollUpResult("false"))
        assertEquals(ScrollUpResult.Unknown, parseScrollUpResult("\"unknown\""))
        listOf(null, "null", "0", "{}", "true ", "\"true\"", "x".repeat(100)).forEach {
            assertNull(parseScrollUpResult(it))
        }
    }

    @Test
    fun coordinatesAreFiniteBoundedAndFormattedIndependentlyOfLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertTrue(checkNotNull(scrollUpScript(1.5f, 2.25f)).endsWith("(1.500,2.250)"))
            listOf(Float.NaN, Float.POSITIVE_INFINITY, -1f, 1_000_001f).forEach {
                assertNull(scrollUpScript(it, 0f))
                assertNull(scrollUpScript(0f, it))
            }
        } finally {
            Locale.setDefault(previous)
        }
    }
}
