package dev.tvbrowse.browser.core.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import dev.tvbrowse.browser.core.ui.theme.TvColors
import dev.tvbrowse.browser.core.ui.theme.TvLayout
import dev.tvbrowse.browser.core.ui.theme.TvMotion

/**
 * FD-14 for focusable surfaces: a brighter fill and a small lift, never a focus ring. Compose's motion-duration
 * scale suppresses the animation when the system's animator duration scale is zero. Apply before the focus target.
 */
@Composable
fun Modifier.tvFocus(): Modifier {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) TvMotion.FocusScale else 1f,
        animationSpec = tween(TvMotion.FocusMillis),
        label = "tvFocus",
    )
    return this
        .onFocusChanged { focused = it.hasFocus }
        .sizeIn(minWidth = TvLayout.MinFocusable, minHeight = TvLayout.MinFocusable)
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .background(
            color = if (focused) TvColors.Raised else TvColors.Surface,
            shape = RoundedCornerShape(TvLayout.RadiusRow),
        )
}
