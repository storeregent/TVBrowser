package dev.tvbrowse.browser.core.engine

/** Whether the installed WebView can be used (NFR-12). */
sealed interface WebViewStatus {
    /** A WebView package is installed and new enough. */
    data class Supported(val versionName: String) : WebViewStatus

    /** No WebView package is installed or enabled. */
    data object Missing : WebViewStatus

    /** The WebView major version is below [WebViewVersionPolicy.MIN_MAJOR_VERSION]. */
    data class TooOld(val versionName: String, val major: Int) : WebViewStatus
}

/** The pure "ok / missing / too old" decision of the WebView version guard (NFR-12, brief §4.3). */
object WebViewVersionPolicy {
    /**
     * Minimum WebView major version. 138 is the last WebView release that Chromium ships for Android 8 and 9
     * (API 26–28, our minSdk floor); 139 and later need Android 10 (Chromium PSA "Android 8 Oreo and 9 Pie are
     * deprecated", chromium-dev, 2025-06-19). Every device on our supported API levels can update to it, and an
     * older WebView lacks the security fixes and web platform features that current sites such as YouTube need.
     * Proposed in the W1.2 PR; the Lead decides.
     */
    const val MIN_MAJOR_VERSION = 138

    /**
     * [versionName] is the WebView package version name (for example "158.0.7204.180"), or null when no WebView
     * package is available. A name without a leading number (some OEM builds) is accepted: the missing-package
     * guard at creation time still protects the app.
     */
    fun decide(versionName: String?): WebViewStatus {
        val major = versionName?.substringBefore('.')?.trim()?.toIntOrNull()
        return when {
            versionName == null -> WebViewStatus.Missing
            major != null && major < MIN_MAJOR_VERSION -> WebViewStatus.TooOld(versionName, major)
            else -> WebViewStatus.Supported(versionName)
        }
    }
}
