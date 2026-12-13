package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * TECH_SPEC §5.1 enforcing test (X-3, brief M-2): every row of the table, for both flavors and for debug vs
 * release where the value differs. FR-48 geolocation is the Lead-approved §5.1 correction; the callback is
 * always-deny and LocationRequestTest exercises an actual request without granting or retaining it.
 * Decision: https://github.com/storeregent/TVBrowser/pull/69#issuecomment-7530070668
 */
class SecurityDefaultsTest {
    private fun assertTable(defaults: SecurityDefaults, safeBrowsing: Boolean, debug: Boolean) {
        val rows = mapOf(
            "javaScriptEnabled" to (defaults.javaScriptEnabled to true),
            "domStorageEnabled" to (defaults.domStorageEnabled to true),
            "allowFileAccess" to (defaults.allowFileAccess to false),
            "allowContentAccess" to (defaults.allowContentAccess to false),
            "allowFileAccessFromFileURLs" to (defaults.allowFileAccessFromFileUrls to false),
            "allowUniversalAccessFromFileURLs" to (defaults.allowUniversalAccessFromFileUrls to false),
            "mixedContentMode" to (defaults.mixedContentMode to MixedContentMode.NeverAllow),
            "geolocationEnabled" to (defaults.geolocationEnabled to true),
            "javaScriptCanOpenWindowsAutomatically" to (defaults.javaScriptCanOpenWindowsAutomatically to false),
            "supportMultipleWindows" to (defaults.supportMultipleWindows to false),
            "mediaPlaybackRequiresUserGesture" to (defaults.mediaPlaybackRequiresUserGesture to true),
            "Safe Browsing" to (defaults.safeBrowsingEnabled to safeBrowsing),
            "MetricsOptOut" to (defaults.metricsOptOut to true),
            "third-party cookies" to (defaults.acceptThirdPartyCookies to false),
            "onReceivedSslError" to (defaults.sslErrorHandling to SslErrorHandling.AlwaysCancel),
            "onRenderProcessGone" to (defaults.handlesRenderProcessGone to true),
            "address bar chrome:// test URLs" to (defaults.chromeTestUrlsAllowed to debug),
            "page-initiated non-web schemes" to (defaults.nonWebSchemeHandling to NonWebSchemeHandling.Block),
            "setWebContentsDebuggingEnabled" to (defaults.webContentsDebuggingEnabled to debug),
            "cleartext" to (defaults.cleartextTrafficPermitted to true),
        )
        rows.forEach { (row, actualToExpected) ->
            assertEquals("§5.1 row '$row'", actualToExpected.second, actualToExpected.first)
        }
        // A new field in SecurityDefaults needs a new row above (and in TECH_SPEC §5.1).
        assertEquals(SecurityDefaults::class.java.declaredFields.count { it.name != "Companion" }, rows.size)
    }

    @Test
    fun gmsDebug() = assertTable(SecurityDefaults.of(Distribution.Gms, debug = true), safeBrowsing = true, debug = true)

    @Test
    fun gmsReleaseLike() =
        assertTable(SecurityDefaults.of(Distribution.Gms, debug = false), safeBrowsing = true, debug = false)

    @Test
    fun nogmsDebug() =
        assertTable(SecurityDefaults.of(Distribution.Nogms, debug = true), safeBrowsing = false, debug = true)

    @Test
    fun nogmsReleaseLike() =
        assertTable(SecurityDefaults.of(Distribution.Nogms, debug = false), safeBrowsing = false, debug = false)

    @Test
    fun flavorNamesMapToDistributions() {
        assertEquals(Distribution.Gms, Distribution.fromFlavor("gms"))
        assertEquals(Distribution.Nogms, Distribution.fromFlavor("nogms"))
        assertThrows(IllegalArgumentException::class.java) { Distribution.fromFlavor("other") }
    }
}
