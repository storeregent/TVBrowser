package dev.tvbrowse.w0harness.web

import java.net.URI

/** WebView adds '/' to an empty HTTP path. Preserve query/fragment and every
 * non-root path: a later in-page link must never commit a pending Home root. */
object HomeNavigationRules {
    fun sameLoad(requested: String, original: String): Boolean {
        if (requested == original) return true
        fun canonical(url: String): String = runCatching {
            val uri = URI(url)
            if (uri.scheme?.lowercase() !in listOf("http", "https")) url
            else URI(uri.scheme.lowercase(), uri.userInfo, uri.host?.lowercase(), uri.port,
                uri.path?.ifEmpty { "/" }, uri.query, uri.fragment).toString()
        }.getOrDefault(url)
        return canonical(requested) == canonical(original)
    }
}
