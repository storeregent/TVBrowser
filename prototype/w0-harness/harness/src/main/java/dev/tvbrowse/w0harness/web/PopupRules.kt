package dev.tvbrowse.w0harness.web

import java.net.URI

/** Pure, lab-only policy. Neither WebView's gesture flag nor JS can grant consent. */
object PopupRules {
    const val GESTURE_WINDOW_MS = 800L
    val scenarios = listOf("same", "cross", "delayed", "blank", "redirect", "c30", "opener")
    const val PRIMARY = "appassets.androidplatform.net"
    const val SECONDARY = "w0-secondary.invalid"
    const val BASE = "https://$PRIMARY/assets/m3/"

    fun origin(url: String?): String? {
        if (url == null) return null
        return runCatching {
            val u = URI(url)
            if (u.scheme != "https" || u.userInfo != null || u.host == null || u.port !in listOf(-1, 443)) null
            else "https://${u.host.lowercase()}"
        }.getOrNull()
    }

    fun isLocal(url: String?): Boolean = runCatching {
        origin(url) in setOf("https://$PRIMARY", "https://$SECONDARY") &&
            URI(url!!).path.startsWith("/assets/")
    }.getOrDefault(false)

    fun decision(source: String?, target: String?, ageMs: Long): String = when {
        !isLocal(source) || !isLocal(target) -> "block_nonlocal_or_unknown"
        ageMs !in 0..GESTURE_WINDOW_MS -> "block_gesture_expired"
        origin(source) != origin(target) -> "confirm"
        else -> "allow"
    }

    fun cap(policy: Int): Int = if (policy == 1) 3 else 2
}
