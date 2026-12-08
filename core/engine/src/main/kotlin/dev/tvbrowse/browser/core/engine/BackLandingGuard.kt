package dev.tvbrowse.browser.core.engine

import java.net.URI
import java.util.Locale

/** The guard remains available with accessibility services unless touch exploration is active. */
fun isBackLandingGuardAllowed(touchExploration: Boolean): Boolean = !touchExploration

enum class GuardTransitionKind {
    Armed,
    Blocked,
    Disarmed,
}

enum class GuardReason {
    Ime,
    TouchExploration,
    InvalidUrl,
    Input,
    Command,
    CommitElsewhere,
    HostReset,
    RendererGone,
}

data class GuardTransition(val kind: GuardTransitionKind, val reason: GuardReason? = null)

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

    /** Optional debug listener; transitions never include URLs. Main thread only. */
    var onTransition: ((GuardTransition) -> Unit)? = null

    fun arm(url: String?, imeVisible: Boolean = false, touchExploration: Boolean = false) {
        val normalizedUrl = normalized(url)
        val reason = when {
            imeVisible -> GuardReason.Ime
            !isBackLandingGuardAllowed(touchExploration) -> GuardReason.TouchExploration
            normalizedUrl == null -> GuardReason.InvalidUrl
            else -> null
        }
        left = if (reason == null) normalizedUrl else null
        landing = null
        val kind = if (reason == null) GuardTransitionKind.Armed else GuardTransitionKind.Blocked
        onTransition?.invoke(GuardTransition(kind, reason))
    }

    fun input() = reset(GuardReason.Input)

    fun command() = reset(GuardReason.Command)

    fun reset(reason: GuardReason = GuardReason.HostReset) {
        val wasArmed = left != null
        left = null
        landing = null
        if (wasArmed) onTransition?.invoke(GuardTransition(GuardTransitionKind.Disarmed, reason))
    }

    fun commit(url: String?) {
        val target = normalized(url) ?: return reset(GuardReason.CommitElsewhere)
        if (left == null) return
        val currentLanding = landing
        if (currentLanding == null) {
            if (target != left) landing = target
        } else if (target != currentLanding) {
            reset(GuardReason.CommitElsewhere)
        }
    }

    fun cancelRequest(url: String?, mainFrame: Boolean, hasGesture: Boolean): Boolean =
        left != null && mainFrame && !hasGesture && normalized(url) == left

    private fun normalized(value: String?): String? {
        val uri = value?.let(::parseUri)
        val scheme = uri?.scheme?.lowercase(Locale.ROOT)
        val host = uri?.host?.lowercase(Locale.ROOT)
        return if (uri == null || scheme !in setOf("http", "https") || host == null) {
            null
        } else {
            val port = if (uri.port >= 0) ":${uri.port}" else ""
            val user = uri.rawUserInfo?.let { "$it@" }.orEmpty()
            val path = uri.rawPath.orEmpty().ifEmpty { "/" }
            val query = uri.rawQuery?.let { "?$it" }.orEmpty()
            "$scheme://$user$host$port$path$query"
        }
    }

    private fun parseUri(value: String): URI? = try {
        URI(value)
    } catch (_: java.net.URISyntaxException) {
        null
    }
}
