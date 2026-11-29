package dev.tvbrowse.w0harness.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import dev.tvbrowse.w0harness.web.WebViewPool

/** Cross-origin FR-45 consent, even with a recent OK. Back/default focus = Block. */
@Composable
fun PopupConsent(url: String, pool: WebViewPool) {
    val blockFocus = remember { FocusRequester() }
    BackHandler { pool.popupLab.confirm(false) }
    LaunchedEffect(url) { withFrameNanos { }; blockFocus.requestFocus() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
        Surface(colors = TvFocus.surfaceColorsStatic()) {
            Column(Modifier.widthIn(max = 650.dp).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Site wants to open a different origin")
                Text(url)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    TvButton(onClick = { pool.popupLab.confirm(false) }, focusRequester = blockFocus) { Text("Block") }
                    TvButton(onClick = { pool.popupLab.confirm(true) }) { Text("Allow") }
                }
            }
        }
    }
}
