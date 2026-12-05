package dev.tvbrowse.browser

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import dagger.hilt.android.AndroidEntryPoint
import dev.tvbrowse.browser.core.ui.theme.TvBrowseTheme
import dev.tvbrowse.browser.feature.browser.BrowserScreen
import dev.tvbrowse.browser.feature.browser.BrowserViewModel

/**
 * The single Activity. It is the launcher entry point and the only exported component: it reads no
 * intent extras and runs no hooks (P-10). Back is handled by the feature's InputController (FD-7).
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Hilt's default factory of this @AndroidEntryPoint Activity creates the @HiltViewModel.
        val viewModel = ViewModelProvider(this)[BrowserViewModel::class.java]
        setContent {
            TvBrowseTheme {
                BrowserScreen(viewModel = viewModel)
            }
        }
    }
}
