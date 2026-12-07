package dev.tvbrowse.browser

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import dagger.hilt.android.AndroidEntryPoint
import dev.tvbrowse.browser.core.ui.EngineSurface
import dev.tvbrowse.browser.core.ui.theme.TvBrowseTheme
import dev.tvbrowse.browser.diagnostics.DiagnosticsOverlay
import dev.tvbrowse.browser.engine.webview.WebViewProcessOwner
import dev.tvbrowse.browser.feature.browser.BrowserScreen
import dev.tvbrowse.browser.feature.browser.BrowserViewModel
import java.util.Optional
import javax.inject.Inject

/**
 * The single Activity. It is the launcher entry point and the only exported component: it reads no
 * intent extras and runs no hooks (P-10, M-1). Back is handled by the feature's InputController (FD-7).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    // Hilt's default factory of this @AndroidEntryPoint Activity creates the @HiltViewModel.
    private val viewModel: BrowserViewModel by viewModels()

    @Inject
    lateinit var processOwner: WebViewProcessOwner

    @Inject
    lateinit var engineSurface: EngineSurface

    @Inject
    lateinit var diagnostics: Optional<DiagnosticsOverlay>

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The WebView is created later, on the first navigation, with this Activity as its context.
        processOwner.attachHost(this, lifecycle)
        val overlay = diagnostics.orElse(null)
        setContent {
            TvBrowseTheme {
                // Debug builds only (H-3): the strip records each key on its way to the focused element. The
                // root sees it first; returning false never consumes it. Release has no overlay, so no handler.
                val keys = if (overlay == null) {
                    Modifier
                } else {
                    Modifier.onPreviewKeyEvent { event ->
                        overlay.onKeyEvent(event.nativeKeyEvent)
                        false
                    }
                }
                Box(modifier = Modifier.fillMaxSize().then(keys)) {
                    BrowserScreen(viewModel = viewModel, engineSurface = engineSurface)
                    overlay?.Strip(modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}
