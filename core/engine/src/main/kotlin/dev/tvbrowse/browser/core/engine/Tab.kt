package dev.tvbrowse.browser.core.engine

/** One browser tab. [url] is null while the tab shows Home. */
class Tab(val id: Long, val url: String?) {
    val isEmpty: Boolean get() = url == null
}
