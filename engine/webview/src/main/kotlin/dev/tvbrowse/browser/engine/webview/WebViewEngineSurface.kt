package dev.tvbrowse.browser.engine.webview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import dev.tvbrowse.browser.core.ui.EngineSurface
import javax.inject.Inject

/**
 * Shows the live WebView through `AndroidView` (TECH_SPEC §3.3 rule 2). The factory returns the WebView's
 * container, so recompositions and configuration changes never recreate or reparent the WebView (P-4).
 */
class WebViewEngineSurface @Inject constructor(private val owner: WebViewProcessOwner) : EngineSurface {
    override fun hasPageFocus(): Boolean = owner.liveWebView?.hasFocus() == true

    override fun setPageFocusable(focusable: Boolean) = owner.setPageFocusable(focusable)

    override fun requestPageFocus() = owner.focusPage()

    @Composable
    override fun Content(modifier: Modifier) {
        AndroidView(factory = { owner.surfaceContainer() }, modifier = modifier)
        DisposableEffect(owner) {
            owner.onSurfaceShown()
            onDispose { owner.onSurfaceHidden() }
        }
    }
}
