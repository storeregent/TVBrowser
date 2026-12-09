package dev.tvbrowse.browser.core.engine

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/**
 * Turn an untrusted page URL into data for a freshly constructed, implicit ACTION_VIEW. Intent URI selectors,
 * packages, components, flags, categories and all extras (including browser_fallback_url) are discarded.
 * This pure decision never launches anything; the UI must first obtain explicit user confirmation.
 */
object ExternalNavigationPolicy {
    fun sanitizedTarget(input: String): String? {
        val invalidCharacters = input.any { it.isWhitespace() || it.isISOControl() }
        if (input.isEmpty() || input.length > MAX_LENGTH || invalidCharacters) {
            return null
        }
        val candidate = if (input.startsWith("intent:", ignoreCase = true)) intentData(input) else input
        return candidate?.takeIf(::isSafeData)
    }

    @Suppress("ReturnCount")
    private fun intentData(input: String): String? {
        val marker = input.indexOf(INTENT_MARKER)
        if (marker < 0 || marker != input.lastIndexOf(INTENT_MARKER) || !input.endsWith(INTENT_END)) return null
        val start = marker + INTENT_MARKER.length
        val end = input.length - INTENT_END.length
        if (start > end) return null
        val metadata = input.substring(start, end)
        val primary = metadata.split(';').takeWhile { it != "SEL" }
        val schemes = primary.filter { it.startsWith("scheme=") }.map { it.removePrefix("scheme=") }
        if (schemes.size != 1 || !SCHEME.matches(schemes.single())) return null
        return "${schemes.single()}:${input.substring("intent:".length, marker)}"
    }

    private fun isSafeData(value: String): Boolean {
        val uri = try {
            URI(value)
        } catch (_: URISyntaxException) {
            null
        }
        val scheme = uri?.scheme?.lowercase(Locale.ROOT)
        val allowedScheme = scheme != null && scheme !in FORBIDDEN
        return uri != null && allowedScheme && !uri.rawSchemeSpecificPart.isNullOrEmpty()
    }

    private const val MAX_LENGTH = 8192
    private const val INTENT_MARKER = "#Intent;"
    private const val INTENT_END = ";end"
    private val SCHEME = Regex("[A-Za-z][A-Za-z0-9+.-]*")
    private val FORBIDDEN = setOf("intent", "javascript", "file", "content", "data", "blob", "about")
}
