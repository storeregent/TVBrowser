package dev.tvbrowse.browser.core.engine

/** The `distribution` flavor dimension (TECH_SPEC §3.6). */
enum class Distribution {
    Gms,
    Nogms;

    companion object {
        /** Maps the Gradle flavor name (`BuildConfig.FLAVOR`) to a [Distribution]. */
        fun fromFlavor(flavor: String): Distribution = when (flavor) {
            "gms" -> Gms
            "nogms" -> Nogms
            else -> throw IllegalArgumentException("Unknown distribution flavor '$flavor'")
        }
    }
}

/** `mixedContentMode` values used by the table. */
enum class MixedContentMode { NeverAllow }

/** `onReceivedSslError` behaviour. */
enum class SslErrorHandling { AlwaysCancel }

/** Page-initiated non-web schemes. W1.2 blocks them (Lead-approved staging); W1.3 adds the confirmation dialog. */
enum class NonWebSchemeHandling { Block }

/**
 * TECH_SPEC §5.1 security defaults table as code (X-3, brief M-2). One instance per flavor and build type;
 * `WebViewFactory` applies it to every WebView and `SecurityDefaultsTest` asserts every row. A change here
 * must also be made in the TECH_SPEC table (through its owner).
 */
data class SecurityDefaults(
    val javaScriptEnabled: Boolean,
    /** Lead D-5: site DOM storage is enabled for both flavors. */
    val domStorageEnabled: Boolean,
    val allowFileAccess: Boolean,
    val allowContentAccess: Boolean,
    val allowFileAccessFromFileUrls: Boolean,
    val allowUniversalAccessFromFileUrls: Boolean,
    val mixedContentMode: MixedContentMode,
    val geolocationEnabled: Boolean,
    val javaScriptCanOpenWindowsAutomatically: Boolean,
    val supportMultipleWindows: Boolean,
    val mediaPlaybackRequiresUserGesture: Boolean,
    /** FD-6: per WebView, guarded by `WebViewFeature.SAFE_BROWSING_ENABLE`. */
    val safeBrowsingEnabled: Boolean,
    /** Manifest meta-data `android.webkit.WebView.MetricsOptOut` (FD-6); checked on the merged manifest. */
    val metricsOptOut: Boolean,
    val acceptThirdPartyCookies: Boolean,
    val sslErrorHandling: SslErrorHandling,
    /** `onRenderProcessGone` is always handled by `WebViewProcessOwner` and returns true (FR-43). */
    val handlesRenderProcessGone: Boolean,
    /** Address bar: `http`/`https` only; `chrome://` test URLs only when this is true (debug). */
    val chromeTestUrlsAllowed: Boolean,
    val nonWebSchemeHandling: NonWebSchemeHandling,
    val webContentsDebuggingEnabled: Boolean,
    /** `network_security_config.xml` `base-config cleartextTrafficPermitted` (P-6). */
    val cleartextTrafficPermitted: Boolean,
) {
    companion object {
        /** The table values for [distribution] in a debug ([debug] = true) or release-like build. */
        fun of(distribution: Distribution, debug: Boolean) = SecurityDefaults(
            javaScriptEnabled = true,
            domStorageEnabled = true,
            allowFileAccess = false,
            allowContentAccess = false,
            allowFileAccessFromFileUrls = false,
            allowUniversalAccessFromFileUrls = false,
            mixedContentMode = MixedContentMode.NeverAllow,
            // Lead FR-48 correction: callback must run and always deny without retaining; see
            // https://github.com/storeregent/TVBrowser/pull/69#issuecomment-7530070668 and LocationRequestTest.
            geolocationEnabled = true,
            javaScriptCanOpenWindowsAutomatically = false,
            supportMultipleWindows = false,
            mediaPlaybackRequiresUserGesture = true,
            safeBrowsingEnabled = distribution == Distribution.Gms,
            metricsOptOut = true,
            acceptThirdPartyCookies = false,
            sslErrorHandling = SslErrorHandling.AlwaysCancel,
            handlesRenderProcessGone = true,
            chromeTestUrlsAllowed = debug,
            nonWebSchemeHandling = NonWebSchemeHandling.Block,
            webContentsDebuggingEnabled = debug,
            cleartextTrafficPermitted = true,
        )
    }
}
