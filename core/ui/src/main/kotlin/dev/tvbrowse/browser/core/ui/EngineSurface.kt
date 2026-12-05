package dev.tvbrowse.browser.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * How a feature shows the engine's content without knowing the engine (TECH_SPEC §3.3 rule 2).
 * `:engine:webview` provides the implementation in W1.2.
 */
interface EngineSurface {
    @Composable
    fun Content(modifier: Modifier)
}
