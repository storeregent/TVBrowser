package dev.tvbrowse.browser.debug

import android.content.Context
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.tvbrowse.browser.core.engine.BrowserPreferences
import dev.tvbrowse.browser.core.engine.SecurityDefaults
import dev.tvbrowse.browser.engine.webview.WebViewProcessOwner
import dev.tvbrowse.browser.engine.webview.debug.I2Probe
import dev.tvbrowse.browser.engine.webview.debug.WebViewTestHooks
import dev.tvbrowse.browser.feature.browser.debug.SearchUrlTestOverride

/**
 * Test hooks for the instrumented tests (brief M-1). They are reached only from instrumentation code calling this
 * debug-source-set class, never through an intent. P-10 proves that this package is absent from `releaseLike`.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface DebugHooks {
    fun processOwner(): WebViewProcessOwner

    fun diagnostics(): DebugDiagnostics

    fun webViewTestHooks(): WebViewTestHooks

    fun i2Probe(): I2Probe

    fun preferences(): BrowserPreferences

    fun securityDefaults(): SecurityDefaults

    fun searchUrlOverride(): SearchUrlTestOverride

    companion object {
        fun from(context: Context): DebugHooks =
            EntryPointAccessors.fromApplication(context.applicationContext, DebugHooks::class.java)
    }
}
