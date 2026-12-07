package dev.tvbrowse.browser.core.ui.theme

import androidx.compose.ui.graphics.Color

/** Colour tokens from TV_UI_BASELINE.md §3. Dark theme only. */
object TvColors {
    val BgBase = Color(0xFF0B0E14)
    val Surface = Color(0xFF141A24)

    /** A focused surface is brighter; there is no focus ring (FD-14). */
    val SurfaceElevated = Color(0xFF1C2430)
    val Accent = Color(0xFFFFC83D)
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFFAEB6C2)
    val Error = Color(0xFFFF6B6B)
}
