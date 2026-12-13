package dev.tvbrowse.browser.feature.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.ui.EngineSurface
import dev.tvbrowse.browser.core.ui.TvSafeArea
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvMotion
import dev.tvbrowse.browser.core.ui.theme.TvType
import kotlinx.coroutines.delay

/** The WebView remains mounted; an opaque loading panel prevents stale pixels from being mistaken for a new page. */
@Composable
@Suppress("LongParameterList")
internal fun PageContent(
    state: UiState,
    currentState: () -> UiState,
    engineSurface: EngineSurface,
    inputController: InputController,
    onIntent: (BrowserIntent) -> Unit,
    onSubmit: (String) -> Unit,
    onSettings: () -> Unit,
    onToggleInputMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var overlayOrigin by remember { mutableStateOf(Offset.Unspecified) }
    val focusManager = LocalFocusManager.current
    val pageAttached = remember { mutableStateOf(true) }
    DisposableEffect(pageAttached) {
        pageAttached.value = true
        onDispose { pageAttached.value = false }
    }
    val focusAllowed = { pageAttached.value && pageFocusAllowed(currentState()) }
    ConfigureCursorPage(state, engineSurface, inputController, overlayOrigin)
    Box(
        modifier = modifier.fillMaxSize().background(TvColors.BgBase)
            .onGloballyPositioned { overlayOrigin = it.positionOnScreen() },
    ) {
        engineSurface.Content(modifier = Modifier.fillMaxSize())
        if (state.loading) {
            Box(
                modifier = Modifier.fillMaxSize().background(TvColors.Surface).testTag(BrowserTestTags.LOADING_PANEL),
                contentAlignment = Alignment.Center,
            ) {
                val host = state.pageUrl?.toUri()?.host ?: state.pageUrl.orEmpty()
                Text(stringResource(R.string.loading_host, host), color = TvColors.TextPrimary, style = TvType.Caption)
            }
        }
        inputController.focusRect?.let { rect ->
            val pageBounds = engineSurface.pageState.value.bounds
            if (overlayOrigin.isSpecified && pageBounds != null) FocusIndication(rect, pageBounds, overlayOrigin)
        }
        if (inputController.cursorVisible) {
            CursorOverlay(position = inputController::cursorOverlayPosition)
        }
        TvSafeArea {
            Column(modifier = Modifier.align(Alignment.TopCenter)) {
                if (state.hudVisible) {
                    Hud(state, onIntent, onSubmit, onSettings, inputController::trace) {
                        onToggleInputMode()
                        // A second MENU can arrive before Compose observes the intermediate HUD state.
                        if (focusAllowed()) {
                            inputController.trace("page:toggle-clear")
                            focusManager.clearFocus(force = true)
                            requestPageFocus(engineSurface, focusAllowed, inputController)
                        }
                    }
                }
                PageModeLabels(state)
                state.message?.let { message ->
                    Spacer(modifier = Modifier.height(TvLayout.Gap))
                    PageLabel(text = stringResource(message.textRes()), tag = BrowserTestTags.MESSAGE)
                }
            }
        }
    }
    LaunchedEffect(state.hudFocused, state.signInDialog, state.externalTarget, state.pageError, state.pendingSearch) {
        requestPageFocus(engineSurface, focusAllowed, inputController)
    }
}

/** Recheck live state both before requesting and when an engine-posted request runs. */
private fun requestPageFocus(
    surface: EngineSurface,
    stillAllowed: () -> Boolean,
    input: InputController,
) {
    input.trace("page:request allowed=${stillAllowed()}")
    if (stillAllowed()) {
        surface.requestPageFocus {
            val current = stillAllowed()
            input.trace("page:execute allowed=$current")
            current
        }
    }
}

internal fun pageFocusAllowed(state: UiState): Boolean =
    state.screen == Screen.Page && !state.hudFocused && !state.hasBlockingModal()

@Composable
private fun ConfigureCursorPage(
    state: UiState,
    engineSurface: EngineSurface,
    inputController: InputController,
    overlayOrigin: Offset,
) {
    DisposableEffect(engineSurface, inputController) {
        engineSurface.setPageGeometryListener(inputController::onPageGeometryChanged)
        onDispose { engineSurface.setPageGeometryListener(null) }
    }
    val density = LocalDensity.current
    val minimumInset = with(density) { TvLayout.CursorWallInset.toPx() }
    // Read during composition: a delegated read inside SideEffect would not subscribe to focus/fullscreen updates.
    val surfaceState = engineSurface.pageState.value
    LaunchedEffect(surfaceState.focused, surfaceState.fullscreen) {
        inputController.trace("page:focus=${surfaceState.focused} fullscreen=${surfaceState.fullscreen}")
    }
    val imeVisible = inputController.imeVisible
    SideEffect {
        val page = surfaceState.bounds
        val geometry = if (page == null || !overlayOrigin.isSpecified) {
            null
        } else {
            CursorPageGeometry(
                CursorScreenRect(
                    page.left.toDouble(),
                    page.top.toDouble(),
                    page.right.toDouble(),
                    page.bottom.toDouble(),
                ),
                0.0,
                minimumInset.toDouble(),
                CursorPoint(overlayOrigin.x.toDouble(), overlayOrigin.y.toDouble()),
            )
        }
        val modalVisible = state.signInDialog || state.externalTarget != null ||
            state.pageError != null || state.pendingSearch != null
        val active = !state.loading && !state.hudFocused && !modalVisible &&
            surfaceState.focused && !imeVisible
        inputController.updateCursorPage(
            engineSurface,
            geometry,
            active,
            state.pageInputMode,
            PageTargetContext(surfaceState.fullscreen, state.navigationId),
        )
    }
    DisposableEffect(inputController) {
        onDispose { inputController.endCursorPage() }
    }
}

@Composable
private fun PageModeLabels(state: UiState) {
    var showScrollLabel by remember { mutableStateOf(false) }
    var showFocusFallbackLabel by remember { mutableStateOf(false) }
    LaunchedEffect(state.focusFallbackNotice) {
        if (state.focusFallbackNotice > 0) {
            showFocusFallbackLabel = true
            delay(TvMotion.ScrollModeLabelMillis)
            showFocusFallbackLabel = false
        }
    }
    LaunchedEffect(state.pageInputMode) {
        showScrollLabel = state.pageInputMode == PageInputMode.Scroll
        if (showScrollLabel) {
            delay(TvMotion.ScrollModeLabelMillis)
            showScrollLabel = false
        }
    }
    if (showFocusFallbackLabel) {
        PageLabel(stringResource(R.string.focus_fallback_label), BrowserTestTags.FOCUS_FALLBACK_LABEL)
    }
    if (showScrollLabel) PageLabel(stringResource(R.string.scroll_mode_label), BrowserTestTags.SCROLL_MODE_LABEL)
}

@Composable
private fun PageLabel(text: String, tag: String) {
    Text(
        text = text,
        style = TvType.Caption,
        color = TvColors.TextPrimary,
        modifier = Modifier
            .testTag(tag)
            .background(TvColors.Surface)
            .padding(TvLayout.SurfacePadding),
    )
}
