package dev.tvbrowse.browser.core.engine

/**
 * Desktop layout hint, using the installed WebView's actual Chromium version. If no valid version is present,
 * preserve the platform default rather than fabricate a version. This is never a Google sign-in workaround.
 */
fun desktopUserAgent(defaultUserAgent: String): String {
    val version = CHROME_VERSION.find(defaultUserAgent)?.groupValues?.get(1) ?: return defaultUserAgent
    return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/${version.substringBefore('.')}.0.0.0 Safari/537.36"
}

private val CHROME_VERSION = Regex("(?:^|\\s)Chrome/(\\d+\\.\\d+\\.\\d+\\.\\d+)(?=\\s|$)")
