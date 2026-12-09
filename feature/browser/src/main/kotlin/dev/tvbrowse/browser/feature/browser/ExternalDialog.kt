package dev.tvbrowse.browser.feature.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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

/** The safe default is Cancel; only a separate explicit Open action issues an external command. */
@Composable
internal fun ExternalDialog(onCancel: () -> Unit, onOpen: () -> Unit) {
    val cancelFocus = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(TvColors.Scrim).testTag(BrowserTestTags.EXTERNAL_DIALOG)) {
        TvSafeArea {
            Column(
                Modifier.align(Alignment.Center).widthIn(max = TvLayout.ColumnMaxWidth)
                    .background(TvColors.SurfaceElevated, RoundedCornerShape(TvLayout.RadiusDialog))
                    .padding(TvLayout.Space6),
            ) {
                Text(stringResource(R.string.external_title), style = TvType.Title, color = TvColors.TextPrimary)
                Spacer(Modifier.height(TvLayout.Space4))
                Text(stringResource(R.string.external_body), style = TvType.Caption, color = TvColors.TextSecondary)
                Spacer(Modifier.height(TvLayout.Space6))
                Row {
                    TvAction(
                        onClick = onCancel,
                        modifier = Modifier.focusRequester(cancelFocus).testTag(BrowserTestTags.EXTERNAL_CANCEL),
                    ) {
                        Text(
                            stringResource(R.string.external_cancel),
                            style = TvType.Body,
                            color = TvColors.TextPrimary,
                        )
                    }
                    TvAction(onClick = onOpen, modifier = Modifier.testTag(BrowserTestTags.EXTERNAL_OPEN)) {
                        Text(stringResource(R.string.external_open), style = TvType.Body, color = TvColors.TextPrimary)
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) { cancelFocus.requestFocus() }
}
