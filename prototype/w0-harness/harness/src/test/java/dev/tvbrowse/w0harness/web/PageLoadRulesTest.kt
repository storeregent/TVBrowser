package dev.tvbrowse.w0harness.web

import org.junit.Assert.*
import org.junit.Test

class PageLoadRulesTest {
    @Test fun timeoutHasExactBoundaryAndNonnegativeDuration() {
        val overlay = PageLoadRules.Overlay("https://example.com/", 100, 1)
        assertFalse(overlay.expired(20_099))
        assertTrue(overlay.expired(20_100))
        assertTrue(overlay.expired(20_101))
        assertEquals(0L, overlay.elapsed(99))
        assertEquals(20_000L, overlay.elapsed(20_100))
    }
    @Test fun httpPanelIsMainFrameOnlyAndAtLeast400() {
        for (status in listOf(200, 204, 301, 399)) assertFalse(PageLoadRules.httpError(true, status))
        for (status in listOf(400, 403, 404, 500, 599)) {
            assertTrue(PageLoadRules.httpError(true, status))
            assertFalse(PageLoadRules.httpError(false, status))
        }
        assertFalse(PageLoadRules.networkError(false))
        assertTrue(PageLoadRules.networkError(true))
    }
    @Test fun hostTextDoesNotLeakCredentialsAndHasSafeFallback() {
        assertEquals("example.com", PageLoadRules.host("https://user:pass@example.com/path"))
        assertEquals("page", PageLoadRules.host("not a url"))
        assertEquals("page", PageLoadRules.host("about:blank"))
    }
}
