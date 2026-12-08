package dev.tvbrowse.browser.core.engine

import java.net.URI
import java.util.Locale

/**
 * Guards the page selected by Back from a return to the URL just left. Fragments are ignored; an empty
 * path and `/` compare equally, while non-root trailing slashes and query strings remain significant.
 * Scheme and host are case-insensitive. No clock or timeout participates in the decision.
 *
 * The first different commit is the Back landing itself. A later different commit disarms the guard.
 * A new Back supersedes the old transaction. All user input, app commands and teardown disarm it.
 */
class BackLandingGuard {
    private var left: String? = null
    private var landing: String? = null

    fun arm(url: String?, blocked: Boolean = false) {
        left = if (blocked) null else normalized(url)
        landing = null
    }

    fun input() = reset()

    fun command() = reset()

    fun reset() {
        left = null
        landing = null
    }

    fun commit(url: String?) {
        val target = normalized(url) ?: return reset()
        if (left == null) return
        val currentLanding = landing
        if (currentLanding == null) {
            if (target != left) landing = target
        } else if (target != currentLanding) {
            reset()
        }
    }

    fun cancelRequest(url: String?, mainFrame: Boolean, hasGesture: Boolean): Boolean =
        left != null && mainFrame && !hasGesture && normalized(url) == left

    private fun normalized(value: String?): String? {
        if (value == null) return null
        val uri = try {
            URI(value)
        } catch (_: IllegalArgumentException) {
            return null
        } catch (_: java.net.URISyntaxException) {
            return null
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "http" && scheme != "https") return null
        val port = if (uri.port >= 0) ":${uri.port}" else ""
        val user = uri.rawUserInfo?.let { "$it@" }.orEmpty()
        val path = uri.rawPath.orEmpty().ifEmpty { "/" }
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        return "$scheme://$user$host$port$path$query"
    }
}
