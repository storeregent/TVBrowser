package dev.tvbrowse.browser.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tvbrowse.browser.core.engine.TabManager
import javax.inject.Singleton

/** Process-scoped owners from the pure-Kotlin `:core:engine` module (TECH_SPEC §3.3 rule 4). */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideTabManager(): TabManager = TabManager()
}
