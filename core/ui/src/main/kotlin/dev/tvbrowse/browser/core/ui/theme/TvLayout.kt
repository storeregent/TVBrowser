package dev.tvbrowse.browser.core.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Layout tokens from TV_UI_BASELINE.md §1. */
object TvLayout {
    /** Overscan safe area: at least 5 % of the screen per edge. */
    const val SAFE_AREA_FRACTION = 0.05f

    /** ... and never less than 48 dp. */
    val SafeAreaMinimum: Dp = 48.dp

    /** Maximum width of the content column. */
    val ColumnMaxWidth: Dp = 1600.dp

    /** Vertical gap between a title and its text. */
    val Gap: Dp = 16.dp

    /** Smallest size of anything the D-pad can focus. */
    val MinFocusable: Dp = 56.dp

    /** Inner padding of a surface (field, label, message). */
    val SurfacePadding: Dp = 12.dp

    /** Safe-area inset for one edge of a screen that is [extent] wide (or high). */
    fun safeAreaInset(extent: Dp): Dp = maxOf(extent * SAFE_AREA_FRACTION, SafeAreaMinimum)
}
