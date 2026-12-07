package dev.tvbrowse.browser.feature.browser

import android.view.InputDevice
import androidx.activity.compose.ReportDrawn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.ui.TvSafeArea
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvType
import dev.tvbrowse.browser.core.ui.R as UiR

/** Width of the temporary address field: room for a long address at the Body size. */
private val AddressFieldMaxWidth = 960.dp

/** Home: the wordmark and the temporary address field (brief §4.2). */
@Composable
internal fun HomeContent(state: UiState, onSubmit: (String) -> Unit, modifier: Modifier = Modifier) {
    // NFR-03: Home is the first frame the user can use.
    ReportDrawn()
    Box(modifier = modifier.fillMaxSize().background(TvColors.BgBase)) {
        TvSafeArea {
            Column(modifier = Modifier.align(Alignment.CenterStart).widthIn(max = TvLayout.ColumnMaxWidth)) {
                Text(
                    text = stringResource(UiR.string.home_wordmark),
                    style = TvType.Hero,
                    color = TvColors.TextPrimary,
                )
                Spacer(modifier = Modifier.height(TvLayout.Gap))
                AddressField(onSubmit = onSubmit)
                state.message?.let { message ->
                    Spacer(modifier = Modifier.height(TvLayout.Gap))
                    Text(
                        text = stringResource(message.textRes()),
                        style = TvType.Body,
                        color = TvColors.TextPrimary,
                        modifier = Modifier.testTag(BrowserTestTags.MESSAGE),
                    )
                }
            }
        }
    }
}

/**
 * One focusable text field. Focus makes its surface brighter; there is no focus ring (FD-14). The keys follow
 * [AddressFieldKeys]: OK on the remote opens the TV keyboard; its Go key, or Enter from a keyboard, submits.
 *
 * How OK opens the keyboard (W1.2.1 H-1): with `showKeyboardOnFocus = false` the state-based `BasicTextField`
 * starts no input session on focus, only on a tap, so its own OK handling (`keyboardController.show()`) has
 * nothing to show on a TV. Home therefore opens with the flag false (the focused field shows no keyboard), and OK
 * turns it true. A focused field restarts its input session when its `KeyboardOptions` change, and starting a
 * session shows the keyboard (androidx `TextFieldDecoratorModifier.updateNode` / `startInputSession`). Later OK
 * presses, for example after Back hid the keyboard, use the running session through the keyboard controller.
 */
@Composable
private fun AddressField(onSubmit: (String) -> Unit) {
    val text = rememberTextFieldState()
    var focused by remember { mutableStateOf(false) }
    var keyboardOpened by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val act: (AddressKeyAction) -> Boolean = { action ->
        when (action) {
            AddressKeyAction.OpenKeyboard -> if (keyboardOpened) keyboard?.show() else keyboardOpened = true
            AddressKeyAction.Submit -> onSubmit(text.text.toString())
            AddressKeyAction.Consume, AddressKeyAction.PassThrough -> Unit
        }
        action != AddressKeyAction.PassThrough
    }
    Text(text = stringResource(R.string.address_label), style = TvType.Caption, color = TvColors.TextSecondary)
    Spacer(modifier = Modifier.height(TvLayout.Gap))
    BasicTextField(
        state = text,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = TvType.Body.copy(color = TvColors.TextPrimary),
        cursorBrush = SolidColor(TvColors.Accent),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Uri,
            imeAction = ImeAction.Go,
            autoCorrectEnabled = false,
            // False until OK: Home gives the field focus without covering itself with the keyboard.
            showKeyboardOnFocus = keyboardOpened,
        ),
        onKeyboardAction = { act(AddressFieldKeys.decide(AddressInput.KeyboardAction, keyboardOpened)) },
        modifier = Modifier
            .testTag(BrowserTestTags.ADDRESS_FIELD)
            // Before the text field's own key handling, so OK and Enter follow AddressFieldKeys only.
            .onPreviewKeyEvent { event -> act(AddressFieldKeys.decide(event.toAddressInput(), keyboardOpened)) }
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .widthIn(max = AddressFieldMaxWidth)
            .fillMaxWidth()
            .heightIn(min = TvLayout.MinFocusable)
            .background(if (focused) TvColors.SurfaceElevated else TvColors.Surface)
            .padding(TvLayout.SurfacePadding),
        decorator = TextFieldDecorator { innerTextField ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (text.text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.address_hint),
                        style = TvType.Body,
                        color = TvColors.TextSecondary,
                    )
                }
                innerTextField()
            }
        },
    )
    // Home opens with the field focused, so the first OK opens the keyboard.
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}

/**
 * The key as [AddressFieldKeys] sees it. An alphabetic keyboard is a phone, Bluetooth or USB keyboard; a remote
 * reports a non-alphabetic one. The virtual device (id -1, `KeyCharacterMap.VIRTUAL_KEYBOARD`) injects `adb input`
 * and instrumentation keys and is a full keyboard by definition.
 */
private fun KeyEvent.toAddressInput(): AddressInput.Key {
    val native = nativeKeyEvent
    val device = native.device
    return AddressInput.Key(
        keyCode = native.keyCode,
        down = native.action == android.view.KeyEvent.ACTION_DOWN,
        repeatCount = native.repeatCount,
        fromAlphabeticKeyboard = device != null &&
            (device.isVirtual || device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC),
    )
}
