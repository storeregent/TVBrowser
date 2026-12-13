package dev.tvbrowse.browser.diagnostics

import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * The debug diagnostics (TECH_SPEC §7.5): the strip and the JSONL journal. Only the `debug` source set binds an
 * implementation; `releaseLike` and `release` get an empty Optional, and the P-10 check proves that no
 * diagnostics class is in their APKs.
 */
interface DiagnosticsOverlay {
    /** Starts the journal. Called once from `Application.onCreate`; all file work runs off the main thread. */
    fun start()

    /**
     * Every key event on its way to the focused element, before that element handles it (W1.2.1 H-3: the strip
     * shows the last one, so a Haier check shows what a remote or a phone used as a keyboard really sends). Main
     * thread; cheap.
     */
    fun onKeyEvent(event: KeyEvent)

    /** Debug-only observer of the input owner's idle scheduler; release has no binding. */
    fun onCursorIdleTrace(event: String, deadline: Long?, posted: Boolean)

    /** Debug-only, bounded focus and intent observations; no page data. */
    fun onInputTrace(event: String)

    /** Debug-only latest edge-wheel observation. */
    fun onEdgeTrace(event: String)

    /** The strip. Plain text inside the safe area: it never takes focus from the page. */
    @Composable
    fun Strip(modifier: Modifier)
}

@Module
@InstallIn(SingletonComponent::class)
interface DiagnosticsBindings {
    @BindsOptionalOf
    fun optionalDiagnosticsOverlay(): DiagnosticsOverlay
}
