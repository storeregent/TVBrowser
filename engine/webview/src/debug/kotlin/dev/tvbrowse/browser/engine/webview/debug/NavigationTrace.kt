package dev.tvbrowse.browser.engine.webview.debug

import android.webkit.WebResourceRequest
import android.webkit.WebView
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tvbrowse.browser.engine.webview.NavigationEventKind
import dev.tvbrowse.browser.engine.webview.NavigationObserver
import javax.inject.Inject
import javax.inject.Singleton

/** Debug-only bounded in-memory event trace for I-1; never logs to logcat or changes navigation. */
@Singleton
class NavigationTrace @Inject constructor() : NavigationObserver {
    private val events = ArrayDeque<NavigationTraceEvent>()

    override fun onEvent(kind: NavigationEventKind, view: WebView, url: String?, request: WebResourceRequest?) {
        val history = view.copyBackForwardList()
        if (events.size == MAX_EVENTS) events.removeFirst()
        events.addLast(
            NavigationTraceEvent(
                kind = kind,
                url = url,
                index = history.currentIndex,
                size = history.size,
                isMainFrame = request?.isForMainFrame,
                hasGesture = request?.hasGesture(),
                isRedirect = request?.isRedirect,
            ),
        )
    }

    fun clear() = events.clear()

    fun snapshot(): List<NavigationTraceEvent> = events.toList()

    private companion object {
        const val MAX_EVENTS = 64
    }
}

/** One callback, including WebView's history index at that instant. */
data class NavigationTraceEvent(
    val kind: NavigationEventKind,
    val url: String?,
    val index: Int,
    val size: Int,
    val isMainFrame: Boolean?,
    val hasGesture: Boolean?,
    val isRedirect: Boolean?,
)

@Module
@InstallIn(SingletonComponent::class)
interface NavigationTraceModule {
    @Binds
    fun bindNavigationObserver(trace: NavigationTrace): NavigationObserver
}
