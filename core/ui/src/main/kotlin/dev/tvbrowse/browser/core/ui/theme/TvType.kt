package dev.tvbrowse.browser.core.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Type scale from TV_UI_BASELINE.md §2 (size in sp / weight). */
object TvType {
    val Hero = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
    val Title = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
    val Body = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Normal)
    val Caption = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal)
    val Micro = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal)
}
