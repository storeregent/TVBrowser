package dev.tvbrowse.browser.core.engine

/** Why [UrlPolicy] refused an input. The feature shows one message per reason. */
enum class RefusalReason {
    /** The input is empty or only spaces. */
    Empty,

    /** Bare words: no scheme and no dot. This is not a search: the user picks the search engine in W1.3 (FD-15). */
    NeedsAddress,

    /** A scheme other than `http`/`https`, or a `chrome://` test URL outside debug builds (TECH_SPEC §5.1). */
    UnsupportedScheme,

    /** A web address with an invalid host, port or character. */
    Malformed,
}

/** The result of [UrlPolicy.evaluate]. */
sealed interface UrlDecision {
    /** [url] may be loaded as it is. */
    data class Allowed(val url: String) : UrlDecision

    /** The input must not be loaded; the feature shows a message for [reason]. */
    data class Refused(val reason: RefusalReason) : UrlDecision
}

/**
 * Address-field policy (TECH_SPEC §5.1 row "Address bar", brief M-3): only `http` and `https` addresses load.
 * A bare host such as `example.com` becomes `https://example.com`. `chrome://` test URLs (the W1.2 renderer
 * crash test) are allowed only when [allowChromeTestUrls] is true; `:app` sets it from `SecurityDefaults`,
 * which allows them in debug builds only.
 */
class UrlPolicy(private val allowChromeTestUrls: Boolean) {
    fun evaluate(input: String): UrlDecision {
        val text = input.trim()
        return when {
            text.isEmpty() -> refused(RefusalReason.Empty)
            // Control characters inside the text (for example "java\tscript:") are refused, never stripped.
            text.length > MAX_LENGTH || text.any(Char::isISOControl) -> refused(RefusalReason.Malformed)
            else -> evaluateTrimmed(text)
        }
    }

    private fun evaluateTrimmed(text: String): UrlDecision {
        val scheme = explicitScheme(text)
        val rest = scheme?.let { text.substring(it.length + 1) }.orEmpty()
        return when (scheme) {
            null -> withoutScheme(text)
            HTTP, HTTPS -> webAddress(scheme, rest)
            CHROME -> if (allowChromeTestUrls && rest.startsWith("//") && rest.length > 2) {
                UrlDecision.Allowed("$CHROME:$rest")
            } else {
                refused(RefusalReason.UnsupportedScheme)
            }
            else -> refused(RefusalReason.UnsupportedScheme)
        }
    }

    /** The lower-case scheme of [text], or null when it has none (`example.com`, `localhost:8080/a`). */
    private fun explicitScheme(text: String): String? {
        val match = SCHEME.find(text) ?: return null
        val candidate = match.groupValues[1]
        val afterColon = text.substring(match.range.last + 1)
        val isHostAndPort = afterColon.firstOrNull()?.isDigit() == true &&
            ('.' in candidate || candidate.equals(Authority.LOCALHOST, ignoreCase = true))
        return if (isHostAndPort) null else candidate.lowercase()
    }

    private fun withoutScheme(text: String): UrlDecision {
        val authorityText = Authority.textOf(text)
        val authority = Authority.parse(authorityText)
        return when {
            text.any(Char::isWhitespace) || authorityText.isEmpty() -> refused(RefusalReason.NeedsAddress)
            authority == null && '.' in authorityText -> refused(RefusalReason.Malformed)
            authority == null -> refused(RefusalReason.NeedsAddress)
            !authority.isPlausibleWithoutScheme() -> refused(RefusalReason.NeedsAddress)
            else -> UrlDecision.Allowed("$HTTPS://${authority.render()}${text.substring(authorityText.length)}")
        }
    }

    private fun webAddress(scheme: String, rest: String): UrlDecision {
        val afterSlashes = rest.removePrefix("//")
        val authorityText = Authority.textOf(afterSlashes)
        val authority = Authority.parse(authorityText)
        return if (!rest.startsWith("//") || authority == null) {
            refused(RefusalReason.Malformed)
        } else {
            val pathAndQuery = afterSlashes.substring(authorityText.length).replace(" ", "%20")
            UrlDecision.Allowed("$scheme://${authority.render()}$pathAndQuery")
        }
    }

    private fun refused(reason: RefusalReason) = UrlDecision.Refused(reason)

    private companion object {
        const val HTTP = "http"
        const val HTTPS = "https"
        const val CHROME = "chrome"
        const val MAX_LENGTH = 8192
        val SCHEME = Regex("^([A-Za-z][A-Za-z0-9+.\\-]*):")
    }
}

/**
 * Page-initiated navigations (TECH_SPEC §5.1 row "Page-initiated non-web schemes"). W1.2 staging, approved by
 * the Lead: every other scheme (`intent:`, `market:`, `file:`, app schemes, ...) is blocked and never launched;
 * the confirmation dialog arrives in W1.3.
 *
 * `data:`, `blob:` and `about:` stay with the WebView because pages use them for their own frames and downloads
 * (`about:blank` iframes, `blob:` media); Chromium already blocks top-frame `data:` navigations that a page starts
 * itself, so allowing `data:` here cannot open a page-made document in the main frame.
 */
object PageNavigationPolicy {
    private val webSchemes = setOf("http", "https", "about", "data", "blob")

    /** True when the WebView may handle a navigation to a URL with [scheme] itself; false means block it. */
    fun isWebScheme(scheme: String?): Boolean = scheme?.lowercase() in webSchemes
}
