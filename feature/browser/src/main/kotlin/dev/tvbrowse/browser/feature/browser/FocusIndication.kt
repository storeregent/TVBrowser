package dev.tvbrowse.browser.feature.browser

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import dev.tvbrowse.browser.core.ui.PageFocusRect
import dev.tvbrowse.browser.core.ui.PageFocusResult
import dev.tvbrowse.browser.core.ui.PageScreenBounds
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvMotion
import kotlin.math.roundToInt

/** Fill only; Compose honors the system motion-duration scale for the fade. */
@Composable
internal fun FocusIndication(geometry: PageFocusResult.Visible, page: PageScreenBounds, origin: Offset) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, tween(TvMotion.FocusMillis)) }
    val density = LocalDensity.current
    val rect = with(density) {
        focusIndicationRect(
            geometry,
            PageFocusRect(page.left.toFloat(), page.top.toFloat(), page.right.toFloat(), page.bottom.toFloat()),
            TvLayout.PageFocusPadding.toPx(),
            TvLayout.PageFocusMinimumWidth.toPx(),
            TvLayout.PageFocusMinimumHeight.toPx(),
        )
    }
    val width = with(density) { (rect.right - rect.left).toDp() }
    val height = with(density) { (rect.bottom - rect.top).toDp() }
    Box(
        Modifier
            .offset { IntOffset((rect.left - origin.x).roundToInt(), (rect.top - origin.y).roundToInt()) }
            .size(width, height)
            .testTag(BrowserTestTags.FOCUS_INDICATION)
            .graphicsLayer { this.alpha = alpha.value }
            .background(
                TvColors.Accent.copy(alpha = TvColors.PageFocusAlpha),
                RoundedCornerShape(TvLayout.PageFocusRadius),
            ),
    )
}
