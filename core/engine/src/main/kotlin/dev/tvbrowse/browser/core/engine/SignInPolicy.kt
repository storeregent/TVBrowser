package dev.tvbrowse.browser.core.engine

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/** FR-56: block the exact Google Accounts host, not host suffixes, path text or look-alikes. */
object SignInPolicy {
    fun isBlockedUrl(value: String): Boolean {
        val uri = try {
            URI(value)
        } catch (_: URISyntaxException) {
            return false
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        val host = uri.host?.lowercase(Locale.ROOT)?.removeSuffix(".")
        return scheme in setOf("http", "https") && host == "accounts.google.com"
    }
}
