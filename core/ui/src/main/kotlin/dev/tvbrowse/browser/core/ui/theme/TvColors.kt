package dev.tvbrowse.browser.core.ui.theme

import androidx.compose.ui.graphics.Color

/** Colour tokens from TV_UI_BASELINE.md §3. Dark theme only. */
object TvColors {
    val BgBase = Color(0xFF0B0E14)
    val Scrim = Color(0xBF0B0E14)
    val Surface = Color(0xFF141A24)

    /** A focused surface is brighter; there is no focus ring (FD-14). */
    val SurfaceElevated = Color(0xFF1C2430)
    val Raised = Color(0xFF253041)
    val Sunken = Color(0xFF080A0F)
    val Stroke = Color(0xFF263041)
    val Accent2 = Color(0xFF4DA3FF)
    val Warning = Color(0xFFFFB020)
    val Success = Color(0xFF4CD964)
    val Accent = Color(0xFFFFC83D)
    const val PageFocusAlpha = 0.32f
    val TextPrimary = Color(0xFFF5F7FA)
    val TextSecondary = Color(0xFFAEB6C2)
    val Error = Color(0xFFFF6B6B)
}
