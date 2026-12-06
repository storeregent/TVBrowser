package dev.tvbrowse.browser.core.engine

import dev.tvbrowse.browser.core.engine.RefusalReason.Empty
import dev.tvbrowse.browser.core.engine.RefusalReason.Malformed
import dev.tvbrowse.browser.core.engine.RefusalReason.NeedsAddress
import dev.tvbrowse.browser.core.engine.RefusalReason.UnsupportedScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Brief M-3: table-driven test of the address-field policy (TECH_SPEC §5.1 row "Address bar"). */
class UrlPolicyTest {
    private val releaseLike = policyFor(debug = false)
    private val debug = policyFor(debug = true)

    /** The policy as `:app` builds it, from the SecurityDefaults of the build type. */
    private fun policyFor(debug: Boolean) =
        UrlPolicy(allowChromeTestUrls = SecurityDefaults.of(Distribution.Gms, debug).chromeTestUrlsAllowed)

    private fun allowed(url: String) = UrlDecision.Allowed(url)

    private fun refused(reason: RefusalReason) = UrlDecision.Refused(reason)

    /** Input → expected decision in a release-like build. */
    private val releaseTable: List<Pair<String, UrlDecision>> = listOf(
        // Bare hosts become https; web addresses are normalised (scheme and host lower case).
        "example.com" to allowed("https://example.com"),
        "  example.com  " to allowed("https://example.com"),
        "https://example.com" to allowed("https://example.com"),
        "HTTPS://EXAMPLE.COM/Path?Q=1" to allowed("https://example.com/Path?Q=1"),
        "HtTp://Example.com" to allowed("http://example.com"),
        "\thttp://example.com/a\n" to allowed("http://example.com/a"),
        "http://example.com:8080/x" to allowed("http://example.com:8080/x"),
        "example.com:443" to allowed("https://example.com:443"),
        "http://10.0.2.2:8000/a.html" to allowed("http://10.0.2.2:8000/a.html"),
        "10.0.2.2:8000/a.html" to allowed("https://10.0.2.2:8000/a.html"),
        "localhost:8080" to allowed("https://localhost:8080"),
        "https://www.youtube.com" to allowed("https://www.youtube.com"),
        // IPv6 hosts
        "http://[::1]:8080/" to allowed("http://[::1]:8080/"),
        "http://[2001:DB8::1]/" to allowed("http://[2001:db8::1]/"),
        "[2001:db8::1]" to allowed("https://[2001:db8::1]"),
        // IDN hosts load in their ASCII (punycode) form
        "bücher.de" to allowed("https://xn--bcher-kva.de"),
        "https://münchen.de/karte" to allowed("https://xn--mnchen-3ya.de/karte"),
        "https://example.com/a b" to allowed("https://example.com/a%20b"),
        // Bare words are not a search in W1.2 (FD-15)
        "youtube" to refused(NeedsAddress),
        "cat videos" to refused(NeedsAddress),
        "what is example.com" to refused(NeedsAddress),
        "2.5" to refused(NeedsAddress),
        "" to refused(Empty),
        "   " to refused(Empty),
        // Every scheme except http/https is refused, whatever its case or leading spaces
        "javascript:alert(1)" to refused(UnsupportedScheme),
        "JaVaScRiPt:alert(document.cookie)" to refused(UnsupportedScheme),
        "  javascript:alert(1)" to refused(UnsupportedScheme),
        "javascript:1" to refused(UnsupportedScheme),
        "file:///sdcard" to refused(UnsupportedScheme),
        "FILE:///sdcard/Download/a.html" to refused(UnsupportedScheme),
        "content://media/external/file/1" to refused(UnsupportedScheme),
        "data:text/html,<script>alert(1)</script>" to refused(UnsupportedScheme),
        "intent://scan/#Intent;scheme=zxing;end" to refused(UnsupportedScheme),
        "about:blank" to refused(UnsupportedScheme),
        "market://details?id=x" to refused(UnsupportedScheme),
        "mailto:a@example.com" to refused(UnsupportedScheme),
        "ftp://example.com" to refused(UnsupportedScheme),
        "view-source:https://example.com" to refused(UnsupportedScheme),
        "chrome://crash" to refused(UnsupportedScheme),
        "CHROME://crash" to refused(UnsupportedScheme),
        // Broken web addresses and hidden control characters
        "java\tscript:alert(1)" to refused(Malformed),
        "\u0000javascript:alert(1)" to refused(Malformed),
        "http:example.com" to refused(Malformed),
        "http://" to refused(Malformed),
        "http://exa mple.com" to refused(Malformed),
        "http://user@evil.example" to refused(Malformed),
        "http://example.com:99999" to refused(Malformed),
        "http://example.com:" to refused(Malformed),
        "http://-bad-.com" to refused(Malformed),
        "http://[::1" to refused(Malformed),
        "-bad-.com" to refused(Malformed),
        "https://" + "a".repeat(9000) + ".com" to refused(Malformed),
    )

    @Test
    fun releaseLikeTableHasAtLeastThirtyInputs() {
        assertTrue(releaseTable.size >= MIN_TABLE_SIZE)
    }

    @Test
    fun releaseLikeDecisionsMatchTheTable() {
        val mismatches = releaseTable.mapNotNull { (input, expected) ->
            val actual = releaseLike.evaluate(input)
            if (actual == expected) null else "'$input': expected $expected, got $actual"
        }
        assertEquals("", mismatches.joinToString("\n"))
    }

    @Test
    fun chromeCrashIsRefusedInReleaseLike() {
        assertFalse(SecurityDefaults.of(Distribution.Nogms, debug = false).chromeTestUrlsAllowed)
        assertEquals(refused(UnsupportedScheme), releaseLike.evaluate("chrome://crash"))
    }

    @Test
    fun chromeTestUrlsAreAllowedOnlyInDebug() {
        assertEquals(allowed("chrome://crash"), debug.evaluate("chrome://crash"))
        assertEquals(allowed("chrome://crash"), debug.evaluate("  CHROME://crash"))
        assertEquals(refused(UnsupportedScheme), debug.evaluate("chrome:"))
        assertEquals(refused(UnsupportedScheme), debug.evaluate("chrome://"))
    }

    @Test
    fun debugStillRefusesEveryOtherNonWebScheme() {
        listOf("javascript:alert(1)", "file:///sdcard", "data:text/html,x", "intent://x", "about:blank").forEach {
            assertEquals(it, refused(UnsupportedScheme), debug.evaluate(it))
        }
    }

    @Test
    fun pageNavigationsToWebSchemesAreLeftToTheEngine() {
        listOf("http", "HTTPS", "about", "data", "blob").forEach {
            assertTrue(it, PageNavigationPolicy.isWebScheme(it))
        }
    }

    @Test
    fun pageNavigationsToNonWebSchemesAreBlocked() {
        listOf("intent", "market", "file", "content", "mailto", "tel", "chrome", "myapp", null).forEach {
            assertFalse("$it", PageNavigationPolicy.isWebScheme(it))
        }
    }

    private companion object {
        const val MIN_TABLE_SIZE = 30
    }
}
