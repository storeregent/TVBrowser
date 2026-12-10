package dev.tvbrowse.browser.engine.webview

import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Optional debug-only observation of successful WebView construction. Main thread only. */
interface WebViewConstructionObserver {
    fun onConstructed()
}

@Module
@InstallIn(SingletonComponent::class)
interface WebViewConstructionObserverModule {
    @BindsOptionalOf
    fun optionalWebViewConstructionObserver(): WebViewConstructionObserver
}
