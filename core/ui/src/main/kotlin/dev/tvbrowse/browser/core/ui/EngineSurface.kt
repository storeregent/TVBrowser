package dev.tvbrowse.browser.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier

/** Result of a bounded hit-tested page scroll query. */
enum class PageScrollUp { Yes, No, Unknown }

/** Live input target bounds in physical screen pixels. */
data class PageScreenBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

/** A focused element's clipped rectangle in physical screen pixels. */
data class PageFocusRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

sealed interface PageFocusResult {
    data class Visible(val rect: PageFocusRect, val lines: List<PageFocusRect> = emptyList()) : PageFocusResult
    data object None : PageFocusResult
    data object Invalid : PageFocusResult
}

/** Layout and focus are observed independently of page loads and Compose recompositions. */
data class PageSurfaceState(
    val bounds: PageScreenBounds? = null,
    val focused: Boolean = false,
    val fullscreen: Boolean = false,
)

/**
 * How a feature shows the engine's content without knowing the engine (TECH_SPEC §3.3 rule 2).
 * `:engine:webview` provides the implementation in W1.2.
 */
// One boundary owns the page surface, its focus/fullscreen lifecycle, and direct input dispatch.
@Suppress("TooManyFunctions")
interface EngineSurface {
    /** Updates when the live WebView is laid out, moved, attached, detached, or changes focus. */
    val pageState: State<PageSurfaceState>

    /** Candidate C: send synthetic mouse hover to the active page input target, in local pixels. */
    fun cursorHover(x: Float, y: Float)

    /** Candidate C: send exactly one synthetic touchscreen tap directly to the active page input target. */
    fun cursorTap(x: Float, y: Float)

    /** Wheel axes are Android scroll units; coordinates are input-target-local pixels. */
    fun cursorScroll(x: Float, y: Float, horizontal: Float, vertical: Float)

    /** Hit-test in input-target-local physical pixels; callback is delivered on the main thread. */
    fun canScrollUpAt(x: Float, y: Float, callback: (PageScrollUp) -> Unit)

    /** Observe the focused element without changing the document. */
    fun focusedElementBounds(callback: (PageFocusResult) -> Unit)

    /** Observe native scroll and target geometry changes; null removes the listener. */
    fun setPageGeometryListener(listener: (() -> Unit)?)

    /** Scroll the outer page by approximately four fifths of its viewport. */
    fun scrollPage(horizontal: Boolean, direction: Int)

    /** Whether the outer input target can scroll in the requested direction (-1 or +1). */
    fun canScroll(horizontal: Boolean, direction: Int): Boolean

    /** Fullscreen custom views belong to the page and are dismissed before page navigation. */
    fun isFullscreen(): Boolean
    fun exitFullscreen()

    /** True only while the live page or its fullscreen view, rather than browser chrome, owns focus. */
    fun hasPageFocus(): Boolean

    /** Block page focus while a browser-owned error panel is visible. */
    fun setPageFocusable(focusable: Boolean)

    /** Return focus to the page only if [stillAllowed] remains true when the request executes. */
    fun requestPageFocus(stillAllowed: () -> Boolean = { true })

    @Composable
    fun Content(modifier: Modifier)
}
