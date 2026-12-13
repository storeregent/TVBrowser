package dev.tvbrowse.browser.engine.webview

import android.annotation.SuppressLint
import android.content.Context
import android.util.AndroidRuntimeException
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tvbrowse.browser.core.engine.LogLevel
import dev.tvbrowse.browser.core.engine.Logger
import dev.tvbrowse.browser.core.engine.MixedContentMode
import dev.tvbrowse.browser.core.engine.SafeBrowsingPolicy
import dev.tvbrowse.browser.core.engine.SecurityDefaults
import dev.tvbrowse.browser.core.engine.desktopUserAgent
import java.util.Optional
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The only place that constructs a WebView (TECH_SPEC §3.4, brief M-2). It applies the whole §5.1 table from
 * [SecurityDefaults], including the flavor's Safe Browsing value (FD-6) and the third-party cookie setting.
 * Optional APIs are used only behind `WebViewFeature.isFeatureSupported` (NFR-12). Main thread only.
 */
@Singleton
class WebViewFactory @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val defaults: SecurityDefaults,
    private val logger: Logger,
    private val bus: EngineEventBus,
    private val host: WebViewHost,
    observer: Optional<WebViewConstructionObserver>,
) {
    private val constructionObserver = observer.orElse(null)
    private var safeBrowsingEnabled = defaults.safeBrowsingEnabled

    /** Cache the effective value for new views and update an existing one. Main thread only. */
    fun setSafeBrowsing(enabled: Boolean, live: WebView?) {
        safeBrowsingEnabled = SafeBrowsingPolicy.effective(defaults.safeBrowsingEnabled, enabled)
        live?.let { applySafeBrowsing(it) }
    }

    private fun applySafeBrowsing(view: WebView) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            WebSettingsCompat.setSafeBrowsingEnabled(view.settings, safeBrowsingEnabled)
        }
    }

    /**
     * The version name of the current WebView package, or null when none is installed or enabled (NFR-12).
     * Any thread (`WebViewCompat.getCurrentWebViewPackage` is `@AnyThread`).
     */
    fun currentVersionName(): String? = WebViewCompat.getCurrentWebViewPackage(appContext)?.versionName

    /** A new WebView with the §5.1 defaults and [client], or null when the WebView package is missing. */
    fun create(context: Context, client: WebViewClient, isLive: (WebView) -> Boolean): WebView? {
        val view = try {
            WebView(context)
        } catch (missingPackage: AndroidRuntimeException) {
            // Source: AOSP frameworks/base core/java/android/webkit/WebViewFactory.java, getProvider(): when no
            // WebView package can be loaded, the MissingWebViewPackageException is rethrown as an
            // AndroidRuntimeException from the WebView constructor. Only this type is caught (NFR-12).
            logger.log(LogLevel.Error, TAG, "WebView package missing", error = missingPackage)
            null
        }
        view?.let {
            constructionObserver?.onConstructed()
            apply(it, client, isLive)
        }
        return view
    }

    // A browser must run JavaScript (§5.1 row javaScriptEnabled = true), so Lint's XSS warning does not apply.
    @SuppressLint("SetJavaScriptEnabled")
    private fun apply(view: WebView, client: WebViewClient, isLive: (WebView) -> Boolean) {
        WebView.setWebContentsDebuggingEnabled(defaults.webContentsDebuggingEnabled)
        view.settings.apply {
            userAgentString = desktopUserAgent(userAgentString)
            configureCursorInitialFocus(::setNeedInitialFocus)
            javaScriptEnabled = defaults.javaScriptEnabled
            domStorageEnabled = defaults.domStorageEnabled
            allowFileAccess = defaults.allowFileAccess
            allowContentAccess = defaults.allowContentAccess
            applyFileUrlAccess(this)
            mixedContentMode = when (defaults.mixedContentMode) {
                MixedContentMode.NeverAllow -> WebSettings.MIXED_CONTENT_NEVER_ALLOW
            }
            setGeolocationEnabled(defaults.geolocationEnabled)
            javaScriptCanOpenWindowsAutomatically = defaults.javaScriptCanOpenWindowsAutomatically
            setSupportMultipleWindows(defaults.supportMultipleWindows)
            mediaPlaybackRequiresUserGesture = defaults.mediaPlaybackRequiresUserGesture
        }
        applyDesktopMetadata(view.settings)
        applySafeBrowsing(view)
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, defaults.acceptThirdPartyCookies)
        view.webViewClient = client
        view.webChromeClient = EngineWebChromeClient(bus, host) { isLive(view) }
    }

    private fun applyDesktopMetadata(settings: WebSettings) {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
            val metadata = UserAgentMetadata.Builder(WebSettingsCompat.getUserAgentMetadata(settings))
                .setMobile(false)
                .setPlatform("Linux")
                .setPlatformVersion("")
                .setModel("")
                .setArchitecture("x86")
                .setBitness(DESKTOP_BITNESS)
                .build()
            WebSettingsCompat.setUserAgentMetadata(settings, metadata)
        } else {
            logger.log(LogLevel.Warn, TAG, "User-Agent Client Hints metadata override unsupported")
        }
    }

    // §5.1 sets both to false explicitly; the setters are deprecated since API 30 but still apply on API 26-29.
    @Suppress("DEPRECATION")
    private fun applyFileUrlAccess(settings: WebSettings) {
        settings.allowFileAccessFromFileURLs = defaults.allowFileAccessFromFileUrls
        settings.allowUniversalAccessFromFileURLs = defaults.allowUniversalAccessFromFileUrls
    }

    private companion object {
        const val TAG = "WebViewFactory"
        const val DESKTOP_BITNESS = 64
    }
}

/** WebSettings exposes a setter but no public getter; this seam is tested and applied only by the factory. */
internal fun configureCursorInitialFocus(setNeedInitialFocus: (Boolean) -> Unit) {
    setNeedInitialFocus(false)
}
