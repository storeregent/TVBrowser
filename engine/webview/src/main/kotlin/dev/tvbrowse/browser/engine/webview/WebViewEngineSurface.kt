package dev.tvbrowse.browser.engine.webview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import dev.tvbrowse.browser.core.ui.EngineSurface
import dev.tvbrowse.browser.core.ui.PageFocusRect
import dev.tvbrowse.browser.core.ui.PageFocusResult
import dev.tvbrowse.browser.core.ui.PageScreenBounds
import dev.tvbrowse.browser.core.ui.PageScrollUp
import dev.tvbrowse.browser.core.ui.PageSurfaceState
import javax.inject.Inject

/**
 * Shows the live WebView through `AndroidView` (TECH_SPEC §3.3 rule 2). The factory returns the WebView's
 * container, so recompositions and configuration changes never recreate or reparent the WebView (P-4).
 */
// Bridges the page's focus, layout, fullscreen and event dispatch across the module boundary.
@Suppress("TooManyFunctions")
class WebViewEngineSurface @Inject constructor(private val owner: WebViewProcessOwner) : EngineSurface {
    private val mutablePageState = mutableStateOf(PageSurfaceState())
    override val pageState: State<PageSurfaceState> get() = mutablePageState
    private var geometryListener: (() -> Unit)? = null

    @Suppress("ReturnCount") // An absent, detached, or unmeasured page has no usable rectangle.
    private fun pageScreenBounds(): PageScreenBounds? {
        val view = owner.inputTargetView ?: return null
        if (view.width <= 0 || view.height <= 0 || !view.isAttachedToWindow) return null
        val point = IntArray(2)
        view.getLocationOnScreen(point)
        return PageScreenBounds(point[0], point[1], point[0] + view.width, point[1] + view.height)
    }

    override fun cursorHover(x: Float, y: Float) {
        owner.inputTargetView?.let { WebViewCursorInput.hover(it, x, y) }
    }

    override fun cursorTap(x: Float, y: Float) {
        owner.inputTargetView?.let { WebViewCursorInput.tap(it, x, y) }
    }

    override fun cursorScroll(x: Float, y: Float, horizontal: Float, vertical: Float) {
        owner.inputTargetView?.let { WebViewCursorInput.scroll(it, x, y, horizontal, vertical) }
    }

    @Suppress("DEPRECATION") // WebView's public scale converts physical input pixels and CSS pixels.
    private fun coordinateConverter(): PageCoordinateConverter? {
        val bounds = pageScreenBounds()
        val scale = owner.liveWebView?.scale
        return if (bounds == null || scale == null) {
            null
        } else {
            PageCoordinateConverter(
                bounds.left.toFloat(),
                bounds.top.toFloat(),
                (bounds.right - bounds.left).toFloat(),
                (bounds.bottom - bounds.top).toFloat(),
                scale,
            ).takeIf { it.valid }
        }
    }

    override fun canScrollUpAt(x: Float, y: Float, callback: (PageScrollUp) -> Unit) {
        val converter = coordinateConverter()
        val view = owner.liveWebView
        val point = converter?.cssPoint(x, y)
        if (view == null || point == null) {
            callback(PageScrollUp.Unknown)
            return
        }
        PageScript(view).canScrollUpAt(point.first, point.second) { result ->
            callback(
                when (result) {
                    ScrollUpResult.Yes -> PageScrollUp.Yes
                    ScrollUpResult.No -> PageScrollUp.No
                    else -> PageScrollUp.Unknown
                },
            )
        }
    }

    override fun focusedElementBounds(callback: (PageFocusResult) -> Unit) {
        val view = owner.liveWebView
        if (view == null || coordinateConverter() == null) {
            callback(PageFocusResult.Invalid)
            return
        }
        PageScript(view).focusedElementBounds { result ->
            val converter = coordinateConverter()
            val bounds = (result as? FocusBoundsResult.Visible)?.bounds?.let { converter?.screenBounds(it) }
            val lines = (result as? FocusBoundsResult.Visible)?.lines.orEmpty().mapNotNull {
                converter?.screenBounds(it)?.pageRect()
            }
            callback(
                when {
                    result == FocusBoundsResult.None -> PageFocusResult.None
                    bounds != null -> PageFocusResult.Visible(bounds.pageRect(), lines)
                    else -> PageFocusResult.Invalid
                },
            )
        }
    }

    private fun ScreenFocusRect.pageRect() = PageFocusRect(left, top, right, bottom)

    override fun setPageGeometryListener(listener: (() -> Unit)?) {
        geometryListener = listener
    }

    override fun scrollPage(horizontal: Boolean, direction: Int) {
        val view = owner.inputTargetView ?: return
        val distance = ((if (horizontal) view.width else view.height) * PAGE_FRACTION * direction).toInt()
        if (horizontal) view.scrollBy(distance, 0) else view.scrollBy(0, distance)
    }

    override fun canScroll(horizontal: Boolean, direction: Int): Boolean {
        val view = owner.inputTargetView ?: return false
        return if (horizontal) view.canScrollHorizontally(direction) else view.canScrollVertically(direction)
    }

    override fun isFullscreen(): Boolean = owner.isFullscreen

    override fun exitFullscreen() = owner.exitFullscreen()

    override fun hasPageFocus(): Boolean = owner.pageHasFocus

    override fun setPageFocusable(focusable: Boolean) = owner.setPageFocusable(focusable)

    override fun requestPageFocus(stillAllowed: () -> Boolean) = owner.focusPage(stillAllowed)

    private companion object {
        const val PAGE_FRACTION = 0.8f
    }

    @Composable
    override fun Content(modifier: Modifier) {
        var container by remember { mutableStateOf<android.view.View?>(null) }
        AndroidView(factory = { owner.surfaceContainer().also { container = it } }, modifier = modifier)
        DisposableEffect(owner) {
            owner.onSurfaceShown()
            onDispose { owner.onSurfaceHidden() }
        }
        DisposableEffect(container) {
            val update = {
                val previous = mutablePageState.value
                val next = PageSurfaceState(pageScreenBounds(), hasPageFocus(), owner.isFullscreen)
                mutablePageState.value = next
                if (previous.bounds != next.bounds || previous.fullscreen != next.fullscreen) geometryListener?.invoke()
            }
            val observer = container?.let { view -> SurfaceObserver(view, update) { geometryListener?.invoke() } }
            owner.onInputTargetChanged = update
            observer?.start()
            onDispose {
                owner.onInputTargetChanged = null
                observer?.stop()
                mutablePageState.value = PageSurfaceState()
            }
        }
    }
}
