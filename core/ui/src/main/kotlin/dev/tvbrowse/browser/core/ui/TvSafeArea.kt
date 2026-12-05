package dev.tvbrowse.browser.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.tvbrowse.browser.core.ui.theme.TvLayout

/** Places [content] inside the overscan safe area (TV_UI_BASELINE.md §1). */
@Composable
fun TvSafeArea(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    horizontal = TvLayout.safeAreaInset(maxWidth),
                    vertical = TvLayout.safeAreaInset(maxHeight),
                ),
            content = content,
        )
    }
}
