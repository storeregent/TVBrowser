package dev.tvbrowse.browser.core.engine

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TabManagerTest {
    @Test
    fun startsWithExactlyOneEmptyTab() = runTest {
        val manager = TabManager()

        val tabs = manager.tabs.first()

        assertEquals(TabManager.MAX_TABS, tabs.size)
        assertTrue(tabs.single().isEmpty)
        assertNull(tabs.single().url)
    }

    @Test
    fun activeTabIsTheOnlyTab() {
        val manager = TabManager()

        assertSame(manager.tabs.value.single(), manager.activeTab)
        assertEquals(Tab(id = 1L), manager.activeTab)
    }

    @Test
    fun historyChangesAreMirroredIntoTheActiveTab() {
        val manager = TabManager()

        manager.onHistoryChanged(listOf("https://a.example/", "https://b.example/"), 1)

        assertEquals("https://b.example/", manager.activeTab.url)
        assertEquals("https://b.example/", manager.activeTab.nav.lastRealUrl)
        assertFalse(manager.activeTab.isEmpty)
        assertEquals(TabManager.MAX_TABS, manager.tabs.value.size)
    }

    @Test
    fun aCrashUrlKeepsThePreviousLastRealUrl() {
        val manager = TabManager()
        manager.onHistoryChanged(listOf("https://a.example/"), 0)

        manager.onHistoryChanged(listOf("https://a.example/", "chrome://crash"), 1)

        assertEquals("https://a.example/", manager.activeTab.nav.lastRealUrl)
    }

    @Test
    fun clearForgetsTheNavigationButKeepsTheTab() {
        val manager = TabManager()
        manager.onHistoryChanged(listOf("https://a.example/"), 0)

        manager.clear()

        assertTrue(manager.activeTab.isEmpty)
        assertNull(manager.activeTab.nav.lastRealUrl)
        assertEquals(TabManager.MAX_TABS, manager.tabs.value.size)
    }
}
