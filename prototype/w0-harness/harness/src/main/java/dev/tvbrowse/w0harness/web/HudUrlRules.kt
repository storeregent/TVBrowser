package dev.tvbrowse.w0harness.web

/** A request wins until the active view starts/commits it; redirects then win. */
object HudUrlRules {
    data class Display(val url: String?, val pending: Boolean) {
        val text: String get() = if (pending) "Loading · $url" else url ?: "(no page loaded)"
    }
    fun display(requested: String?, started: String?) = Display(requested ?: started, requested != null)
}
