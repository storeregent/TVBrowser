package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavMirrorTest {
    private val a = "https://a.example/"
    private val b = "http://b.example/"

    @Test
    fun emptyMirrorHasNoUrls() {
        val mirror = NavMirror()

        assertNull(mirror.currentUrl)
        assertNull(mirror.lastRealUrl)
        assertEquals(NavMirror.NO_ENTRY, mirror.currentIndex)
    }

    @Test
    fun mirrorsTheEngineListAndItsCurrentEntry() {
        val mirror = NavMirror().mirrored(listOf(a, b), 1)

        assertEquals(listOf(a, b), mirror.entries)
        assertEquals(b, mirror.currentUrl)
        assertEquals(b, mirror.lastRealUrl)
    }

    @Test
    fun goingBackMovesTheCurrentEntryAndTheLastRealUrl() {
        val mirror = NavMirror().mirrored(listOf(a, b), 1).mirrored(listOf(a, b), 0)

        assertEquals(a, mirror.currentUrl)
        assertEquals(a, mirror.lastRealUrl)
    }

    @Test
    fun aChromeUrlNeverBecomesTheLastRealUrl() {
        val withCrash = NavMirror().mirrored(listOf(a, b), 1).mirrored(listOf(a, b, "chrome://crash"), 2)
        val crashOnly = NavMirror().mirrored(listOf(b), 0).mirrored(listOf("chrome://crash"), 0)

        assertEquals("chrome://crash", withCrash.currentUrl)
        assertEquals(b, withCrash.lastRealUrl)
        assertEquals(b, crashOnly.lastRealUrl)
    }

    @Test
    fun internalUrlsAreNotReal() {
        listOf("chrome://crash", "about:blank", "data:text/html,x", "file:///sdcard", "").forEach {
            assertFalse(it, NavMirror.isRealUrl(it))
        }
        assertTrue(NavMirror.isRealUrl("HTTPS://A.EXAMPLE/"))
        assertTrue(NavMirror.isRealUrl(b))
    }

    @Test
    fun outOfRangeIndexesAreClamped() {
        assertEquals(b, NavMirror().mirrored(listOf(a, b), 7).currentUrl)
        assertEquals(a, NavMirror().mirrored(listOf(a, b), -3).currentUrl)
        assertEquals(NavMirror.NO_ENTRY, NavMirror().mirrored(emptyList(), 0).currentIndex)
    }

    @Test
    fun anEmptyListKeepsTheLastRealUrl() {
        val mirror = NavMirror().mirrored(listOf(a), 0).mirrored(emptyList(), 0)

        assertNull(mirror.currentUrl)
        assertEquals(a, mirror.lastRealUrl)
    }

    @Test
    fun theMirrorKeepsItsOwnCopyOfTheList() {
        val source = mutableListOf(a)
        val mirror = NavMirror().mirrored(source, 0)

        source += b

        assertEquals(listOf(a), mirror.entries)
    }
}
