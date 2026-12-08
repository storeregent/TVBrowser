package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SameDocumentNavigationTest {
    @Test
    fun onlyFragmentChangesStayInTheSameDocument() {
        assertTrue(isSameDocumentNavigation("https://example.com/a", "https://example.com/a#one"))
        assertTrue(isSameDocumentNavigation("https://example.com/a#one", "https://example.com/a#two"))
        assertTrue(isSameDocumentNavigation("https://example.com/a#one", "https://example.com/a"))
        assertFalse(isSameDocumentNavigation("https://example.com/a", "https://example.com/a"))
        assertFalse(isSameDocumentNavigation("https://example.com/a#one", "https://example.com/b#two"))
        assertFalse(isSameDocumentNavigation("https://example.com/a#one", "https://example.com/a?q=2#two"))
        assertFalse(isSameDocumentNavigation(null, "https://example.com/a#one"))
        assertTrue(isSameDocumentNavigation("HTTPS://Example.COM", "https://example.com/#part"))
        assertFalse(isSameDocumentNavigation("https://example.com/a/#one", "https://example.com/a#two"))
        assertFalse(isSameDocumentNavigation("invalid#one", "invalid#two"))
    }
}
