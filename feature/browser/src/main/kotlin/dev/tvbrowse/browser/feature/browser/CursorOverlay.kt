package dev.tvbrowse.browser.feature.browser

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import dev.tvbrowse.browser.core.engine.CursorState
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.R as UiR

/** The graphic's hot spot is its top-left tip; translation affects only this layer, never the WebView. */
@Composable
internal fun CursorOverlay(position: () -> CursorState, modifier: Modifier = Modifier) {
    val sizePx = with(LocalDensity.current) { TvLayout.CursorSize.toPx() }
    Image(
        painter = painterResource(UiR.drawable.ic_cursor),
        contentDescription = null,
        modifier = modifier
            .graphicsLayer {
                val state = position()
                translationX = state.x.toFloat() - sizePx * TIP_X_FRACTION
                translationY = state.y.toFloat() - sizePx * TIP_Y_FRACTION
            }
            .testTag(BrowserTestTags.CURSOR)
            .size(TvLayout.CursorSize),
    )
}

// Hot spot from the source glyph's 24 × 24 viewport (M5.5 3.8).
private const val TIP_X_FRACTION = 5.5f / 24f
private const val TIP_Y_FRACTION = 3.8f / 24f
