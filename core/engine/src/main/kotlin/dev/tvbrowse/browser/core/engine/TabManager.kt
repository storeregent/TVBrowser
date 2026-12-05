package dev.tvbrowse.browser.core.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Owner of the tab model (TECH_SPEC §3.4). W1–2: exactly one tab, in memory only (X-2).
 * The app provides one process-scoped instance through Hilt.
 */
class TabManager {
    private val mutableTabs = MutableStateFlow(listOf(Tab(id = FIRST_TAB_ID, url = null)))

    /** The open tabs. Always exactly [MAX_TABS] in W1–2. */
    val tabs: StateFlow<List<Tab>> = mutableTabs.asStateFlow()

    /** The tab the user sees. */
    val activeTab: Tab get() = tabs.value.first()

    companion object {
        /** W1–2 limit (X-2). */
        const val MAX_TABS = 1

        private const val FIRST_TAB_ID = 1L
    }
}
