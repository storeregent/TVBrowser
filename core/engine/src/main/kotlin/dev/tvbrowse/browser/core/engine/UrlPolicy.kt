package dev.tvbrowse.browser.core.engine

import java.net.IDN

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
            ('.' in candidate || candidate.equals(LOCALHOST, ignoreCase = true))
        return if (isHostAndPort) null else candidate.lowercase()
    }

    private fun withoutScheme(text: String): UrlDecision {
        val authorityText = authorityOf(text)
        val authority = parseAuthority(authorityText)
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
        val authorityText = authorityOf(afterSlashes)
        val authority = parseAuthority(authorityText)
        return if (!rest.startsWith("//") || authority == null) {
            refused(RefusalReason.Malformed)
        } else {
            val pathAndQuery = afterSlashes.substring(authorityText.length).replace(" ", "%20")
            UrlDecision.Allowed("$scheme://${authority.render()}$pathAndQuery")
        }
    }

    private fun authorityOf(text: String): String {
        val end = text.indexOfAny(AUTHORITY_END)
        return if (end < 0) text else text.substring(0, end)
    }

    private fun parseAuthority(text: String): Authority? = splitHostAndPort(text)?.let { (hostText, port) ->
        val host = if (hostText.startsWith('[')) ipv6Host(hostText) else asciiHost(hostText)
        host?.takeIf { port == null || isValidPort(port) }?.let { Authority(it, port) }
    }

    /** Host and optional port. User info (`user@host`) is refused: it only serves to disguise the real host. */
    private fun splitHostAndPort(text: String): Pair<String, String?>? = when {
        '@' in text -> null
        text.startsWith('[') -> {
            val close = text.indexOf(']')
            val after = if (close < 0) null else text.substring(close + 1)
            when {
                after == null -> null
                after.isEmpty() -> text to null
                after.startsWith(':') -> text.substring(0, close + 1) to after.substring(1)
                else -> null
            }
        }
        else -> text.split(':').let { parts ->
            when (parts.size) {
                1 -> text to null
                2 -> parts[0] to parts[1]
                else -> null
            }
        }
    }

    private fun ipv6Host(text: String): String? {
        val inner = text.removePrefix("[").removeSuffix("]")
        val valid = text.endsWith(']') && ':' in inner && inner.length <= MAX_IPV6_LENGTH && IPV6.matches(inner)
        return if (valid) "[${inner.lowercase()}]" else null
    }

    /** The ASCII (punycode) form of an IDN host, or null when it is not a valid host name. */
    private fun asciiHost(text: String): String? {
        val ascii = try {
            IDN.toASCII(text.lowercase())
        } catch (expected: IllegalArgumentException) {
            null
        }
        return ascii?.takeIf(::isValidHostName)
    }

    private fun isValidHostName(host: String): Boolean =
        host.length in 1..MAX_HOST_LENGTH && host.split('.').all { label -> HOST_LABEL.matches(label) }

    private fun isValidPort(port: String): Boolean =
        port.length in 1..MAX_PORT_DIGITS && port.all(Char::isDigit) && port.toInt() in 1..MAX_PORT

    private fun refused(reason: RefusalReason) = UrlDecision.Refused(reason)

    private class Authority(val host: String, val port: String?) {
        fun render(): String = if (port == null) host else "$host:$port"

        /** Without a scheme, a host needs a dot and a non-numeric top-level label, unless it is an IP literal. */
        fun isPlausibleWithoutScheme(): Boolean {
            val labels = host.split('.')
            val isIpv4 = labels.size == IPV4_PARTS &&
                labels.all { it.length in 1..IPV4_PART_DIGITS && it.all(Char::isDigit) }
            return host.startsWith('[') || host == LOCALHOST || isIpv4 ||
                (labels.size > 1 && labels.last().any(Char::isLetter))
        }
    }

    private companion object {
        const val HTTP = "http"
        const val HTTPS = "https"
        const val CHROME = "chrome"
        const val LOCALHOST = "localhost"
        const val MAX_LENGTH = 8192
        const val MAX_HOST_LENGTH = 253
        const val MAX_IPV6_LENGTH = 45
        const val MAX_PORT_DIGITS = 5
        const val MAX_PORT = 65_535
        const val IPV4_PARTS = 4
        const val IPV4_PART_DIGITS = 3
        val AUTHORITY_END = charArrayOf('/', '?', '#')
        val SCHEME = Regex("^([A-Za-z][A-Za-z0-9+.\\-]*):")
        val IPV6 = Regex("^[0-9A-Fa-f:.]+$")
        val HOST_LABEL = Regex("^[a-z0-9_](?:[a-z0-9_\\-]{0,61}[a-z0-9_])?$")
    }
}

/**
 * Page-initiated navigations (TECH_SPEC §5.1 row "Page-initiated non-web schemes"). W1.2 staging, approved by
 * the Lead: every other scheme (`intent:`, `market:`, `file:`, app schemes, ...) is blocked and never launched;
 * the confirmation dialog arrives in W1.3.
 */
object PageNavigationPolicy {
    private val webSchemes = setOf("http", "https", "about", "data", "blob")

    /** True when the WebView may handle a navigation to a URL with [scheme] itself; false means block it. */
    fun isWebScheme(scheme: String?): Boolean = scheme?.lowercase() in webSchemes
}
