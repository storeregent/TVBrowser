package dev.tvbrowse.browser.engine.webview

import android.webkit.WebResourceRequest
import android.webkit.WebView
import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tvbrowse.browser.core.engine.GuardTransition

enum class NavigationEventKind {
    GoBack,
    RootCommand,
    RootHistoryCleared,
    Started,
    VisualCommit,
    Error,
    HistoryReload,
    Finished,
    History,
    Request,
    Cancelled,
    GuardArmed,
    GuardBlocked,
    GuardDisarmed,
}

/** The actual Android accessibility state when a Back transaction begins. */
data class AccessibilityState(val enabled: Boolean, val touchExploration: Boolean)

/** Optional diagnostics, bound only in debug builds. Never controls navigation. Main thread only. */
interface NavigationObserver {
    // The optional fields mirror distinct WebView callbacks in the debug-only trace.
    @Suppress("LongParameterList")
    fun onEvent(
        kind: NavigationEventKind,
        view: WebView,
        url: String?,
        request: WebResourceRequest? = null,
        accessibility: AccessibilityState? = null,
        errorCode: Int? = null,
    )

    fun onGuardTransition(transition: GuardTransition)
}

@Module
@InstallIn(SingletonComponent::class)
interface NavigationObserverModule {
    @BindsOptionalOf
    fun optionalNavigationObserver(): NavigationObserver
}
