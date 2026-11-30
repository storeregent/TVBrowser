package dev.tvbrowse.w0harness.web

import dev.tvbrowse.w0harness.app.AdbAction
import dev.tvbrowse.w0harness.app.AdbExtras
import org.junit.Assert.*
import org.junit.Test

class HomeNavigationTest {
    @Test fun `Home replaces old stack forward history scroll and title only in target tab`() {
        val manager = TabManager()
        val other = manager.openTab("https://other.invalid/")!!
        val active = manager.openTab("https://example.com/")!!
        manager.updateTab { it.pushUrl("https://example.com/old").copy(scrollY = 40, title = "Old") }
        manager.back()
        manager.updateTab { it.homeRoot("https://www.wikipedia.org/") }
        val root = manager.activeTab()!!
        assertEquals(active.id, root.id)
        assertEquals(listOf("https://www.wikipedia.org/"), root.urlStack)
        assertEquals(0, root.index)
        assertEquals(0, root.scrollY)
        assertNull(root.title)
        assertFalse(manager.canBack()); assertFalse(manager.canForward())
        assertEquals(other, manager.tab(other.id))
        manager.updateTab { it.pushUrl("https://en.wikipedia.org/") }
        assertEquals("https://www.wikipedia.org/", manager.back()!!.currentUrl)
        assertNull(manager.back())
        val restored = TabManager.fromJson(manager.toJson())!!
        assertEquals(manager.allTabs, restored.allTabs)
        assertEquals("https://en.wikipedia.org/", restored.forward()!!.currentUrl)
    }
    @Test fun `matching original load tolerates only HTTP empty root path normalization`() {
        assertTrue(HomeNavigationRules.sameLoad("https://example.com", "https://example.com/"))
        assertTrue(HomeNavigationRules.sameLoad("about:blank", "about:blank"))
        assertFalse(HomeNavigationRules.sameLoad("https://www.wikipedia.org/", "https://en.wikipedia.org/"))
        assertFalse(HomeNavigationRules.sameLoad("https://a.invalid/a", "https://a.invalid/a/"))
        assertFalse(HomeNavigationRules.sameLoad("https://a.invalid/?a=1", "https://a.invalid/?a=2"))
        assertFalse(HomeNavigationRules.sameLoad("https://a.invalid/", "https://a.invalid/#link"))
    }
    @Test fun `Home automation action parses without changing ordinary tab hook`() {
        assertEquals(AdbAction.HOME_URL, AdbExtras.parse(mapOf(AdbExtras.KEY_ACTION to "home_url")).action)
        assertEquals(AdbAction.OPEN_TAB, AdbExtras.parse(mapOf(AdbExtras.KEY_ACTION to "open_tab")).action)
    }
}
