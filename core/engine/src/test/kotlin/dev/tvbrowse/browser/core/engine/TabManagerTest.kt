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
        assertEquals(Tab(id = 1L, url = null), manager.activeTab)
    }

    @Test
    fun tabWithUrlIsNotEmpty() {
        val tab = Tab(id = 2L, url = "https://example.com/")

        assertFalse(tab.isEmpty)
        assertEquals(2L, tab.id)
    }
}
