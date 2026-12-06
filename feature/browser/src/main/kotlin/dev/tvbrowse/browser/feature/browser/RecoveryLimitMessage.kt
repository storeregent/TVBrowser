package dev.tvbrowse.browser.feature.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvType

/** FR-43: the renderer crashed a third time inside 60 s. OK (or Back) dismisses the message. */
@Composable
internal fun RecoveryLimitMessage(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val focusRequester = remember { FocusRequester() }
    Box(
        modifier = modifier.fillMaxSize().background(TvColors.BgBase).testTag(BrowserTestTags.RECOVERY_LIMIT),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = TvLayout.ColumnMaxWidth)
                .background(TvColors.Surface)
                .padding(TvLayout.Gap),
        ) {
            Text(
                text = stringResource(R.string.recovery_limit_title),
                style = TvType.Title,
                color = TvColors.TextPrimary,
            )
            Spacer(modifier = Modifier.height(TvLayout.Gap))
            Text(
                text = stringResource(R.string.recovery_limit_body),
                style = TvType.Body,
                color = TvColors.TextSecondary,
            )
            Spacer(modifier = Modifier.height(TvLayout.Gap))
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = TvLayout.MinFocusable)
                    .focusRequester(focusRequester)
                    .testTag(BrowserTestTags.RECOVERY_LIMIT_DISMISS),
            ) {
                Text(text = stringResource(R.string.recovery_limit_dismiss))
            }
        }
    }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}
