package dev.tvbrowse.w0harness.web

/** Pure diagnostics/UI policy, not site-specific behavior. */
object PageLoadRules {
    const val TIMEOUT_MS = 20_000L
    data class Overlay(val url: String, val shownAtMs: Long, val token: Long) {
        fun expired(nowMs: Long) = nowMs - shownAtMs >= TIMEOUT_MS
        fun elapsed(nowMs: Long) = (nowMs - shownAtMs).coerceAtLeast(0)
    }
    data class PageError(val url: String, val code: String, val fromHome: Boolean)
    fun httpError(mainFrame: Boolean, status: Int) = mainFrame && status >= 400
    fun networkError(mainFrame: Boolean) = mainFrame
    fun host(url: String): String = runCatching { java.net.URI(url).host ?: "page" }.getOrDefault("page")
}
