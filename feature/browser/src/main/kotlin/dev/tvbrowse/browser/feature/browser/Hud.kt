package dev.tvbrowse.browser.feature.browser

import android.view.KeyEvent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.core.ui.TvAction
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvMotion
import dev.tvbrowse.browser.core.ui.theme.TvType
import dev.tvbrowse.browser.core.ui.tvFocus
import kotlinx.coroutines.flow.first
import dev.tvbrowse.browser.core.ui.R as UiR

/** Passive until explicitly focused; opening the menu moves focus to Home. */
@Composable
@Suppress("LongParameterList") // The HUD owns callbacks for both chrome actions and debug focus observations.
internal fun Hud(
    state: UiState,
    onIntent: (BrowserIntent) -> Unit,
    onSubmit: (String) -> Unit,
    onSettings: () -> Unit,
    trace: (String) -> Unit,
    onToggleInputMode: () -> Unit,
) {
    val backFocus = remember { FocusRequester() }
    var hadFocus by remember { mutableStateOf(false) }
    val homeFocus = remember { FocusRequester() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(BrowserTestTags.HUD)
            .hudFocusExit(state, onIntent)
            .onFocusChanged { focus ->
                hadFocus = focus.hasFocus
                trace("hud:focus=${focus.hasFocus}")
            }
            .background(TvColors.SurfaceElevated, RoundedCornerShape(TvLayout.RadiusTile))
            .padding(TvLayout.Space2),
    ) {
        HudRow(state, onIntent, onSubmit, backFocus)
        HudStatus(state)
        if (state.hudMenuOpen) HudMenu(state, homeFocus, onIntent, onSettings, onToggleInputMode)
    }
    val modalVisible = state.hasBlockingModal()
    LaunchedEffect(state.hudFocused, state.hudMenuOpen, state.hudFocusRequest, modalVisible) {
        if (state.hudFocused && !modalVisible) {
            val request = state.hudFocusRequest
            trace("hud:request=${if (state.hudMenuOpen) "home" else "back"} token=$request")
            if (state.hudMenuOpen) homeFocus.requestFocus() else backFocus.requestFocus()
            // Do not interpret the previous HUD's focus loss as a loss of this new request.
            withFrameNanos { _ -> Unit }
            snapshotFlow { hadFocus }.first { it }
            snapshotFlow { hadFocus }.first { !it }
            withFrameNanos { _ -> Unit }
            if (!hadFocus) {
                trace("hud:loss-dispatch")
                onIntent(BrowserIntent.HudFocusLost(request))
            }
        }
    }
}

private fun Modifier.hudFocusExit(state: UiState, onIntent: (BrowserIntent) -> Unit): Modifier =
    onPreviewKeyEvent { event ->
        val native = event.nativeKeyEvent
        if (native.keyCode == KeyEvent.KEYCODE_DPAD_DOWN && !state.hudMenuOpen && state.hudFocused) {
            if (native.action == KeyEvent.ACTION_DOWN && native.repeatCount == 0) {
                onIntent(BrowserIntent.CloseHud)
            }
            true
        } else {
            false
        }
    }

@Composable
private fun HudStatus(state: UiState) {
    if (state.loading) {
        Box(Modifier.fillMaxWidth().height(TvLayout.ProgressThickness).background(TvColors.Accent))
    }
    if (state.notSecure) {
        Text(
            stringResource(R.string.label_not_secure),
            color = TvColors.Warning,
            style = TvType.Caption,
            modifier = Modifier.testTag(BrowserTestTags.NOT_SECURE),
        )
    }
    if (state.hudRevealCount <= MAX_HINT_REVEALS) {
        Text(
            stringResource(R.string.hud_hint),
            color = TvColors.TextSecondary,
            style = TvType.Caption,
            modifier = Modifier.testTag(BrowserTestTags.HUD_HINT),
        )
    }
}

@Composable
private fun HudMenu(
    state: UiState,
    homeFocus: FocusRequester,
    onIntent: (BrowserIntent) -> Unit,
    onSettings: () -> Unit,
    onToggleInputMode: () -> Unit,
) {
    TvAction(
        onClick = { onIntent(BrowserIntent.GoHome) },
        modifier = Modifier.focusRequester(homeFocus).testTag(BrowserTestTags.HUD_HOME),
    ) { Text(stringResource(R.string.hud_home), color = TvColors.TextPrimary, style = TvType.Body) }
    TvAction(onToggleInputMode, Modifier.testTag("hud_input_mode")) {
        val label = when (state.pageInputMode) {
            PageInputMode.Cursor -> R.string.hud_switch_to_focus
            PageInputMode.Focus -> R.string.hud_switch_to_scroll
            PageInputMode.Scroll -> R.string.hud_switch_to_cursor
        }
        Text(stringResource(label), color = TvColors.TextPrimary, style = TvType.Body)
    }
    TvAction(onSettings, Modifier.testTag("hud_settings")) {
        Text(stringResource(R.string.hud_settings), color = TvColors.TextPrimary, style = TvType.Body)
    }
}

@Composable
private fun HudRow(
    state: UiState,
    onIntent: (BrowserIntent) -> Unit,
    onSubmit: (String) -> Unit,
    backFocus: FocusRequester,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TvLayout.Space2),
    ) {
        HudIcon(
            HudIconSpec(UiR.drawable.ic_back, R.string.hud_back, BrowserTestTags.HUD_BACK),
            state.hudFocused,
            true,
            Modifier.focusRequester(backFocus),
        ) { onIntent(BrowserIntent.NavigateBack) }
        HudIcon(
            HudIconSpec(UiR.drawable.ic_forward, R.string.hud_forward, BrowserTestTags.HUD_FORWARD),
            state.hudFocused,
            state.canGoForward,
        ) { onIntent(BrowserIntent.Forward) }
        if (state.loading) HudSpinner()
        HudAddress(state.pageUrl.orEmpty(), state.hudFocused, onSubmit, Modifier.weight(1f))
        HudIcon(
            HudIconSpec(UiR.drawable.ic_reload, R.string.hud_reload, "hud_reload"),
            state.hudFocused,
            true,
        ) { onIntent(BrowserIntent.Reload) }
        HudIcon(
            HudIconSpec(UiR.drawable.ic_menu, R.string.hud_menu, BrowserTestTags.HUD_MENU),
            state.hudFocused,
            true,
        ) { onIntent(BrowserIntent.OpenHudMenu) }
    }
}

private data class HudIconSpec(val icon: Int, val description: Int, val tag: String)

@Composable
private fun HudIcon(
    spec: HudIconSpec,
    chromeFocused: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    TvAction(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .testTag(spec.tag)
            .focusProperties { canFocus = chromeFocused && enabled }
            .onFocusChanged { focused = it.isFocused },
    ) {
        Image(
            painter = painterResource(spec.icon),
            contentDescription = stringResource(spec.description),
            colorFilter = ColorFilter.tint(if (focused) TvColors.Accent else TvColors.TextSecondary),
            modifier = Modifier.size(TvLayout.IconSize),
        )
    }
}

@Composable
private fun HudAddress(url: String, chromeFocused: Boolean, onSubmit: (String) -> Unit, modifier: Modifier = Modifier) {
    val text = rememberTextFieldState(initialText = url)
    var focused by remember { mutableStateOf(false) }
    var keyboardOpened by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val act: (AddressKeyAction) -> Boolean = { action ->
        when (action) {
            AddressKeyAction.OpenKeyboard -> if (keyboardOpened) keyboard?.show() else keyboardOpened = true
            AddressKeyAction.Submit -> onSubmit(text.text.toString())
            AddressKeyAction.Consume, AddressKeyAction.PassThrough -> Unit
        }
        action != AddressKeyAction.PassThrough
    }
    LaunchedEffect(url, focused) {
        if (!focused && text.text.toString() != url) text.edit { replace(0, length, url) }
    }
    BasicTextField(
        state = text,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = TvType.Body.copy(color = TvColors.TextPrimary),
        cursorBrush = SolidColor(TvColors.Accent),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Uri,
            imeAction = ImeAction.Go,
            autoCorrectEnabled = false,
            showKeyboardOnFocus = keyboardOpened,
        ),
        onKeyboardAction = { act(AddressFieldKeys.decide(AddressInput.KeyboardAction, keyboardOpened)) },
        modifier = modifier
            .testTag(BrowserTestTags.HUD_URL)
            .focusProperties { canFocus = chromeFocused }
            .onPreviewKeyEvent { act(AddressFieldKeys.decide(it.toAddressInput(), keyboardOpened)) }
            .onFocusChanged { focused = it.isFocused }
            .tvFocus()
            .heightIn(min = TvLayout.MinFocusable)
            .padding(TvLayout.SurfacePadding),
    )
}

@Composable
private fun HudSpinner() {
    val transition = rememberInfiniteTransition(label = "loading")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(TvMotion.SpinnerMillis), RepeatMode.Restart),
        label = "loadingRotation",
    )
    Canvas(Modifier.size(TvLayout.IconSize).graphicsLayer { rotationZ = rotation }) {
        drawArc(
            TvColors.Accent,
            0f,
            TvMotion.SpinnerSweepDegrees,
            useCenter = false,
            style = Stroke(TvLayout.ProgressThickness.toPx()),
        )
    }
}

private const val MAX_HINT_REVEALS = 3
