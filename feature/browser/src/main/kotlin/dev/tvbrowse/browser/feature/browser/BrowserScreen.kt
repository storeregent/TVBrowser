package dev.tvbrowse.browser.feature.browser

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.tvbrowse.browser.core.ui.EngineSurface

/**
 * The browser feature entry point: Home with the temporary address field, or the page full screen. The engine
 * is reached only through [engineSurface] and the view model (TECH_SPEC §3.3 rule 2).
 */
@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    engineSurface: EngineSurface,
    inputController: InputController,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel, inputController) {
        viewModel.unhandledDirections.collect { event -> inputController.onUnhandledDirection(event) }
    }
    SideEffect {
        inputController.render(BrowserReducer.backDecision(state))
        engineSurface.setPageFocusable(!state.hasBlockingModal())
    }

    Box(modifier = modifier.fillMaxSize()) {
        when {
            state.pendingSearch != null -> SearchPicker(onSelect = viewModel::selectSearchEngine)
            // Alone on screen, so the D-pad cannot leave it before it is dismissed.
            state.recoveryLimitShown -> RecoveryLimitMessage(
                onDismiss = { viewModel.onIntent(BrowserIntent.DismissRecoveryLimit) },
            )
            state.screen == Screen.Home -> HomeContent(
                state = state,
                onSubmit = viewModel::onAddressSubmitted,
                onSettings = onSettings,
            )
            else -> PageContent(
                state = state,
                currentState = { viewModel.state.value },
                engineSurface = engineSurface,
                inputController = inputController,
                onIntent = viewModel::onIntent,
                onSubmit = viewModel::onAddressSubmitted,
                onSettings = onSettings,
                onToggleInputMode = viewModel::togglePageInputMode,
            )
        }
        state.pageError?.takeIf { state.pendingSearch == null }?.let { error ->
            ErrorPanel(error, onIntent = viewModel::onIntent)
        }
        if (state.externalTarget != null && state.pendingSearch == null) {
            ExternalDialog(
                onCancel = { viewModel.onIntent(BrowserIntent.CancelExternal) },
                onOpen = { viewModel.onIntent(BrowserIntent.ConfirmExternal) },
            )
        }
        if (state.signInDialog && state.pendingSearch == null) {
            SignInDialog(onDismiss = { viewModel.onIntent(BrowserIntent.DismissSignIn) })
        }
    }
}

/** A browser-owned modal must win focus over both page and HUD. */
internal fun UiState.hasBlockingModal(): Boolean =
    pageError != null || pendingSearch != null || signInDialog || externalTarget != null || recoveryLimitShown
