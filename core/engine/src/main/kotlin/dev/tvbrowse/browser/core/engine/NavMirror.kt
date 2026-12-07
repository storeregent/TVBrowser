package dev.tvbrowse.browser.core.engine

/**
 * Restore-only copy of one tab's back/forward list (FR-13 W1–2, TECH_SPEC §3.5). The engine updates it from
 * `doUpdateVisitedHistory`; it **never drives navigation**: the WebView list is the truth during a session.
 *
 * [lastRealUrl] is what a renderer-crash recovery reloads (§3.5 case 4). Only `http`/`https` URLs count as
 * real, so a `chrome://crash` entry can never become the reload target and a recovery cannot loop.
 * Immutable: every update returns a new instance.
 */
data class NavMirror(
    val entries: List<String> = emptyList(),
    val currentIndex: Int = NO_ENTRY,
    val lastRealUrl: String? = null,
) {
    /** The URL of the current entry, or null when the list is empty. */
    val currentUrl: String? get() = entries.getOrNull(currentIndex)

    /**
     * A new mirror of the engine list [newEntries] with [newIndex] as the current entry. The last real URL is
     * the nearest real entry at or before the current one; without one, the previous [lastRealUrl] is kept.
     */
    fun mirrored(newEntries: List<String>, newIndex: Int): NavMirror {
        val copy = newEntries.toList()
        val index = if (copy.isEmpty()) NO_ENTRY else newIndex.coerceIn(0, copy.lastIndex)
        val nearestReal = (index downTo 0).asSequence().map { copy[it] }.firstOrNull(::isRealUrl)
        return NavMirror(copy, index, nearestReal ?: lastRealUrl)
    }

    companion object {
        const val NO_ENTRY = -1

        /** Only web pages are real; `chrome://`, `about:`, `data:` and other internal URLs are not. */
        fun isRealUrl(url: String): Boolean =
            url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
    }
}
