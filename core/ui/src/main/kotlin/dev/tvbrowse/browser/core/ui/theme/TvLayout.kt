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
    val ColumnMaxWidth: Dp = 800.dp

    val Space1 = 4.dp
    val Space2 = 8.dp
    val Space3 = 12.dp
    val Space4 = 16.dp
    val Space6 = 24.dp
    val Space8 = 32.dp
    val Space12 = 48.dp
    val Space18 = 72.dp
    val RadiusKey = 8.dp
    val RadiusRow = 14.dp
    val RadiusTile = 16.dp
    val RadiusDialog = 24.dp
    val ProgressThickness = 3.dp
    val IconSize = 24.dp

    /** The virtual page cursor, independent of the WebView layer. */
    val CursorSize = 32.dp

    /** Rounded fill drawn over the focused page element (FD-14). */
    val PageFocusRadius = 8.dp
    val PageFocusPadding = 3.dp
    val PageFocusMinimumWidth = 24.dp
    val PageFocusMinimumHeight = 20.dp

    /** Web-content cursor hot-spot wall; browser chrome retains the full safe area. */
    val CursorWallInset = 8.dp

    /** Vertical gap between a title and its text. */
    val Gap: Dp = 16.dp

    /** Smallest size of anything the D-pad can focus. */
    val MinFocusable: Dp = 56.dp

    /** Inner padding of a surface (field, label, message). */
    val SurfacePadding: Dp = 12.dp

    /** Safe-area inset for one edge of a screen that is [extent] wide (or high). */
    fun safeAreaInset(extent: Dp): Dp = maxOf(extent * SAFE_AREA_FRACTION, SafeAreaMinimum)
}
