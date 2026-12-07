package dev.tvbrowse.browser.core.engine

/** One browser tab with its restore-only navigation copy [nav] (FR-13). [url] is null while the tab shows Home. */
data class Tab(val id: Long, val nav: NavMirror = NavMirror()) {
    val url: String? get() = nav.currentUrl
    val isEmpty: Boolean get() = url == null
}
