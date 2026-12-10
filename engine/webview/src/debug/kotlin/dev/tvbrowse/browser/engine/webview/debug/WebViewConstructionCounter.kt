package dev.tvbrowse.browser.engine.webview.debug

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tvbrowse.browser.engine.webview.WebViewConstructionObserver
import javax.inject.Inject
import javax.inject.Singleton

/** Process-lifetime count; never reset, so the first-run proof cannot hide prior constructions. */
@Singleton
class WebViewConstructionCounter @Inject constructor() : WebViewConstructionObserver {
    var count: Int = 0
        private set

    override fun onConstructed() {
        count += 1
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface WebViewConstructionCounterModule {
    @Binds
    fun bindWebViewConstructionObserver(counter: WebViewConstructionCounter): WebViewConstructionObserver
}
