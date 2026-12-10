package dev.tvbrowse.browser.di

import android.os.SystemClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tvbrowse.browser.BuildConfig
import dev.tvbrowse.browser.core.engine.BackLandingGuard
import dev.tvbrowse.browser.core.engine.CrashLoopGuard
import dev.tvbrowse.browser.core.engine.Distribution
import dev.tvbrowse.browser.core.engine.LogRedactor
import dev.tvbrowse.browser.core.engine.Logger
import dev.tvbrowse.browser.core.engine.SafeBrowsingController
import dev.tvbrowse.browser.core.engine.SecurityDefaults
import dev.tvbrowse.browser.core.engine.TabManager
import dev.tvbrowse.browser.core.engine.UrlPolicy
import dev.tvbrowse.browser.core.engine.WebViewStatus
import dev.tvbrowse.browser.core.engine.WebViewVersionPolicy
import dev.tvbrowse.browser.engine.webview.WebViewProcessOwner
import dev.tvbrowse.browser.logging.LogcatLogger
import javax.inject.Singleton

/** Process-scoped owners and policies from the pure-Kotlin `:core:engine` module (TECH_SPEC §3.3 rule 4). */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideBackLandingGuard(): BackLandingGuard = BackLandingGuard()

    @Provides
    @Singleton
    fun provideTabManager(): TabManager = TabManager()

    /** The §5.1 table for this flavor and build type (FD-6: Safe Browsing on in gms, off in nogms). */
    @Provides
    @Singleton
    fun provideSecurityDefaults(): SecurityDefaults =
        SecurityDefaults.of(Distribution.fromFlavor(BuildConfig.FLAVOR), debug = BuildConfig.DEBUG)

    /** Address field: `chrome://` test URLs only where the table allows them (debug). */
    @Provides
    fun provideUrlPolicy(defaults: SecurityDefaults): UrlPolicy =
        UrlPolicy(allowChromeTestUrls = defaults.chromeTestUrlsAllowed)

    /** NFR-12: check package metadata before Welcome without creating a WebView. */
    @Provides
    fun provideWebViewStatus(owner: WebViewProcessOwner): WebViewStatus =
        WebViewVersionPolicy.decide(owner.currentWebViewVersion())

    @Provides
    fun provideSafeBrowsingController(owner: WebViewProcessOwner): SafeBrowsingController = owner

    @Provides
    fun provideDistribution(): Distribution = Distribution.fromFlavor(BuildConfig.FLAVOR)

    /** FR-43 / P-11: the crash-loop window uses elapsedRealtime, never the wall clock. */
    @Provides
    @Singleton
    fun provideCrashLoopGuard(): CrashLoopGuard = CrashLoopGuard(clock = SystemClock::elapsedRealtime)

    /** P-7: release-like and release builds log warnings and errors only, without sensitive values. */
    @Provides
    @Singleton
    fun provideLogger(): Logger = LogcatLogger(LogRedactor(releaseBuild = !BuildConfig.DEBUG))
}
