package dev.tvbrowse.browser.feature.browser

import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tvbrowse.browser.core.engine.SearchEngine

/** Optional instrumentation-only URL template, absent from release builds. */
interface SearchUrlOverride {
    fun url(engine: SearchEngine, query: String): String
}

@Module
@InstallIn(SingletonComponent::class)
interface SearchUrlOverrideModule {
    @BindsOptionalOf
    fun optionalSearchUrlOverride(): SearchUrlOverride
}
