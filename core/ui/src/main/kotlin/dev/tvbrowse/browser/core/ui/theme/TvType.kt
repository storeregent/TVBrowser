package dev.tvbrowse.browser.core.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.tvbrowse.browser.core.ui.R

/** Bundled Figtree, sourced from the official Google Fonts repository under SIL OFL 1.1. */
private val Figtree = FontFamily(
    Font(R.font.figtree, FontWeight.Normal),
    Font(R.font.figtree, FontWeight.SemiBold),
)

/** Type scale from TV_UI_BASELINE.md §2 (size in sp / weight). */
object TvType {
    val Display = TextStyle(
        fontFamily = Figtree,
        fontSize = 36.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 48.sp,
        letterSpacing = (-0.015).em,
    )
    val Hero = TextStyle(
        fontFamily = Figtree,
        fontSize = 28.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 38.sp,
        letterSpacing = (-0.015).em,
    )
    val Title = TextStyle(fontFamily = Figtree, fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 32.sp)
    val Body = TextStyle(fontFamily = Figtree, fontSize = 20.sp, fontWeight = FontWeight.Normal, lineHeight = 28.sp)
    val Caption = TextStyle(fontFamily = Figtree, fontSize = 16.sp, fontWeight = FontWeight.Normal, lineHeight = 22.sp)
    val Micro = TextStyle(fontFamily = Figtree, fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 19.sp)
}
