package dev.tvbrowse.browser.engine.webview

import android.webkit.WebResourceRequest
import android.webkit.WebView
import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

enum class NavigationEventKind {
    GoBack,
    Started,
    Finished,
    History,
    Request,
    Cancelled,
}

/** Optional diagnostics, bound only in debug builds. Never controls navigation. Main thread only. */
interface NavigationObserver {
    fun onEvent(kind: NavigationEventKind, view: WebView, url: String?, request: WebResourceRequest? = null)
}

@Module
@InstallIn(SingletonComponent::class)
interface NavigationObserverModule {
    @BindsOptionalOf
    fun optionalNavigationObserver(): NavigationObserver
}
