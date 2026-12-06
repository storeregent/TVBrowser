package dev.tvbrowse.browser.feature.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import dev.tvbrowse.browser.core.ui.EngineSurface
import dev.tvbrowse.browser.core.ui.TvSafeArea
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvType

/**
 * The page full screen. The labels are plain text: they never take focus, so the D-pad stays on the page.
 * The real security chip and the HUD come in W1.3.
 */
@Composable
internal fun PageContent(state: UiState, engineSurface: EngineSurface, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().background(TvColors.BgBase)) {
        engineSurface.Content(modifier = Modifier.fillMaxSize())
        if (state.notSecure || state.message != null) {
            TvSafeArea {
                Column(modifier = Modifier.align(Alignment.TopStart)) {
                    if (state.notSecure) {
                        PageLabel(text = stringResource(R.string.label_not_secure), tag = BrowserTestTags.NOT_SECURE)
                    }
                    state.message?.let { message ->
                        Spacer(modifier = Modifier.height(TvLayout.Gap))
                        PageLabel(text = stringResource(message.textRes()), tag = BrowserTestTags.MESSAGE)
                    }
                }
            }
        }
    }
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
