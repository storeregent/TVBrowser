package dev.tvbrowse.browser.feature.browser.debug

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tvbrowse.browser.core.engine.SearchEngine
import dev.tvbrowse.browser.feature.browser.SearchUrlOverride
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

/** Enabled only through an instrumentation entry point, never an intent. Main thread only. */
@Singleton
class SearchUrlTestOverride @Inject constructor() : SearchUrlOverride {
    var testPageBase: String? = null

    override fun url(engine: SearchEngine, query: String): String {
        val base = testPageBase ?: return engine.searchUrl(query)
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name()).replace("+", "%20")
        return "$base/w13-search?engine=${engine.id}&q=$encoded"
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface SearchUrlTestOverrideModule {
    @Binds
    fun bindSearchUrlOverride(value: SearchUrlTestOverride): SearchUrlOverride
}
