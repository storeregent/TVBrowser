package dev.tvbrowse.browser.core.engine

import java.net.IDN

/**
 * The host and optional port of a web address for [UrlPolicy], validated and normalised: lower case, IDN hosts
 * in their ASCII (punycode) form, IPv6 literals in brackets.
 */
internal class Authority private constructor(val host: String, val port: String?) {
    fun render(): String = if (port == null) host else "$host:$port"

    /** Without a scheme, a host needs a dot and a non-numeric top-level label, unless it is an IP literal. */
    fun isPlausibleWithoutScheme(): Boolean {
        val labels = host.split('.')
        val isIpv4 = labels.size == IPV4_PARTS &&
            labels.all { it.length in 1..IPV4_PART_DIGITS && it.all(Char::isDigit) }
        return host.startsWith('[') || host == LOCALHOST || isIpv4 ||
            (labels.size > 1 && labels.last().any(Char::isLetter))
    }

    companion object {
        const val LOCALHOST = "localhost"
        private const val MAX_HOST_LENGTH = 253
        private const val MAX_IPV6_LENGTH = 45
        private const val MAX_PORT_DIGITS = 5
        private const val MAX_PORT = 65_535
        private const val IPV4_PARTS = 4
        private const val IPV4_PART_DIGITS = 3
        private val AUTHORITY_END = charArrayOf('/', '?', '#')
        private val IPV6 = Regex("^[0-9A-Fa-f:.]+$")
        private val HOST_LABEL = Regex("^[a-z0-9_](?:[a-z0-9_\\-]{0,61}[a-z0-9_])?$")

        /** The authority part of [text] (it starts after any `scheme://`): everything before `/`, `?` or `#`. */
        fun textOf(text: String): String {
            val end = text.indexOfAny(AUTHORITY_END)
            return if (end < 0) text else text.substring(0, end)
        }

        /** The validated authority, or null when the host or the port is invalid. */
        fun parse(text: String): Authority? = splitHostAndPort(text)?.let { (hostText, port) ->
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
    }
}
