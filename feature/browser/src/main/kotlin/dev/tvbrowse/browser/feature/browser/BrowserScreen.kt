package dev.tvbrowse.browser.feature.browser

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.ui.TvSafeArea
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvType
import dev.tvbrowse.browser.core.ui.R as UiR

/** The browser feature entry point. W1.1 shows the empty Home. */
@Composable
fun BrowserScreen(viewModel: BrowserViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val dispatcherOwner = LocalOnBackPressedDispatcherOwner.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val inputController = remember(viewModel) {
        InputController(onBack = { viewModel.onIntent(BrowserIntent.Back) })
    }
    DisposableEffect(inputController, dispatcherOwner, lifecycleOwner) {
        dispatcherOwner?.let { inputController.attach(it.onBackPressedDispatcher, lifecycleOwner) }
        onDispose { inputController.detach() }
    }
    SideEffect { inputController.render(BrowserReducer.backDecision(state)) }

    when (state.screen) {
        Screen.Home -> HomeContent(modifier)
    }
}

@Composable
private fun HomeContent(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().background(TvColors.BgBase)) {
        TvSafeArea {
            Column(modifier = Modifier.align(Alignment.CenterStart).widthIn(max = TvLayout.ColumnMaxWidth)) {
                Text(
                    text = stringResource(UiR.string.home_wordmark),
                    style = TvType.Hero,
                    color = TvColors.TextPrimary,
                )
                Spacer(modifier = Modifier.height(TvLayout.Gap))
                Text(
                    text = stringResource(UiR.string.home_placeholder),
                    style = TvType.Body,
                    color = TvColors.TextSecondary,
                )
            }
        }
    }
}
