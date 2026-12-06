package dev.tvbrowse.browser.engine.webview

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tvbrowse.browser.core.engine.BrowserEngine
import dev.tvbrowse.browser.core.ui.EngineSurface

/** Binds [BrowserEngine] and [EngineSurface] to the system WebView engine for the whole process. */
@Module
@InstallIn(SingletonComponent::class)
interface WebViewEngineModule {
    @Binds
    fun bindBrowserEngine(engine: SystemWebViewEngine): BrowserEngine

    @Binds
    fun bindEngineSurface(surface: WebViewEngineSurface): EngineSurface
}
