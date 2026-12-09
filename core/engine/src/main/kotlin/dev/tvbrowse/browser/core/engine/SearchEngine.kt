package dev.tvbrowse.browser.core.engine

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Neutral alphabetical engine table (L-5). Templates require the founder's physical-device verification. */
enum class SearchEngine(val id: String, val label: String, private val template: String) {
    Bing("bing", "Bing", "https://www.bing.com/search?q=%s"),
    DuckDuckGo("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    Ecosia("ecosia", "Ecosia", "https://www.ecosia.org/search?q=%s"),
    Google("google", "Google", "https://www.google.com/search?q=%s"),
    Startpage("startpage", "Startpage", "https://www.startpage.com/sp/search?query=%s");

    /** The query is encoded as UTF-8 percent-encoded data, never interpolated as URL syntax. */
    fun searchUrl(query: String): String =
        template.replace("%s", URLEncoder.encode(query, StandardCharsets.UTF_8.name()).replace("+", "%20"))

    companion object {
        /** Unknown and absent stored IDs are deliberately treated as no selection. */
        fun fromId(id: String?): SearchEngine? = entries.firstOrNull { it.id == id }
    }
}
