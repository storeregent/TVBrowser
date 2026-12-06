package dev.tvbrowse.browser.core.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Owner of the tab model (TECH_SPEC §3.4). W1–2: exactly one tab, in memory only (X-2), with its [NavMirror].
 * The app provides one process-scoped instance through Hilt.
 */
class TabManager {
    private val mutableTabs = MutableStateFlow(listOf(Tab(id = FIRST_TAB_ID)))

    /** The open tabs. Always exactly [MAX_TABS] in W1–2. */
    val tabs: StateFlow<List<Tab>> = mutableTabs.asStateFlow()

    /** The tab the user sees. */
    val activeTab: Tab get() = tabs.value.first()

    /**
     * Mirrors the engine's back/forward list ([entries], current entry [currentIndex]) into the active tab.
     * Restore only (§3.5): nothing navigates from this copy during a live session.
     */
    fun onHistoryChanged(entries: List<String>, currentIndex: Int) {
        mutableTabs.update { tabs ->
            val activeId = tabs.first().id
            tabs.map { tab -> if (tab.id == activeId) tab.copy(nav = tab.nav.mirrored(entries, currentIndex)) else tab }
        }
    }

    /** Forgets the navigation of every tab: the Activity finished, so a relaunch starts on Home (§3.5 case 2). */
    fun clear() {
        mutableTabs.update { tabs -> tabs.map { tab -> tab.copy(nav = NavMirror()) } }
    }

    companion object {
        /** W1–2 limit (X-2). */
        const val MAX_TABS = 1

        private const val FIRST_TAB_ID = 1L
    }
}
