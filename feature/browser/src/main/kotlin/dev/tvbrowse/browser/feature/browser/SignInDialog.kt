package dev.tvbrowse.browser.feature.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.ui.TvAction
import dev.tvbrowse.browser.core.ui.TvSafeArea
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvType

/** FR-56: one informational button, never an OAuth workaround or proceed action. */
@Composable
internal fun SignInDialog(onDismiss: () -> Unit) {
    val focus = remember { FocusRequester() }
    Box(
        Modifier.fillMaxSize().background(TvColors.Scrim).testTag(BrowserTestTags.SIGN_IN_DIALOG),
    ) {
        TvSafeArea {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = TvLayout.ColumnMaxWidth)
                    .background(TvColors.SurfaceElevated, RoundedCornerShape(TvLayout.RadiusDialog))
                    .padding(TvLayout.Space6),
            ) {
                Text(stringResource(R.string.sign_in_title), style = TvType.Title, color = TvColors.TextPrimary)
                Spacer(Modifier.height(TvLayout.Space4))
                Text(stringResource(R.string.sign_in_body), style = TvType.Caption, color = TvColors.TextSecondary)
                Spacer(Modifier.height(TvLayout.Space6))
                TvAction(
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(focus).testTag(BrowserTestTags.SIGN_IN_OK),
                ) { Text(stringResource(R.string.sign_in_ok), style = TvType.Body, color = TvColors.TextPrimary) }
            }
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}
