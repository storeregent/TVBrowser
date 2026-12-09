package dev.tvbrowse.browser.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * How a feature shows the engine's content without knowing the engine (TECH_SPEC §3.3 rule 2).
 * `:engine:webview` provides the implementation in W1.2.
 */
interface EngineSurface {
    /** True only while the live page, rather than browser chrome, owns focus. */
    fun hasPageFocus(): Boolean

    /** Block page focus while a browser-owned error panel is visible. */
    fun setPageFocusable(focusable: Boolean)

    /** Return focus to the live page after browser chrome or a dialog closes. */
    fun requestPageFocus()

    @Composable
    fun Content(modifier: Modifier)
}
