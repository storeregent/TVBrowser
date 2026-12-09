package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {
    @Test
    fun enginesAreAlphabeticalAndHaveStableIds() {
        assertEquals(
            listOf("Bing", "DuckDuckGo", "Ecosia", "Google", "Startpage"),
            SearchEngine.entries.map { it.label },
        )
        assertEquals(SearchEngine.DuckDuckGo, SearchEngine.fromId("duckduckgo"))
        assertNull(SearchEngine.fromId("unknown"))
        assertNull(SearchEngine.fromId(null))
    }

    @Test
    fun everyEngineUsesHttpsAndPercentEncodedUtf8() {
        val expected = listOf(
            "https://www.bing.com/search?q=weather%20Lahore%20%F0%9F%98%80%20%26%20tea",
            "https://duckduckgo.com/?q=weather%20Lahore%20%F0%9F%98%80%20%26%20tea",
            "https://www.ecosia.org/search?q=weather%20Lahore%20%F0%9F%98%80%20%26%20tea",
            "https://www.google.com/search?q=weather%20Lahore%20%F0%9F%98%80%20%26%20tea",
            "https://www.startpage.com/sp/search?query=weather%20Lahore%20%F0%9F%98%80%20%26%20tea",
        )
        assertEquals(expected, SearchEngine.entries.map { it.searchUrl("weather Lahore 😀 & tea") })
        SearchEngine.entries.forEach { engine ->
            assertTrue(engine.searchUrl("x".repeat(2_000)).startsWith("https://"))
            assertTrue(engine.searchUrl("100% +").contains("100%25%20%2B"))
        }
    }
}
