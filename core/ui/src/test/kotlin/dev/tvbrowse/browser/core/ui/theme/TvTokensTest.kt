package dev.tvbrowse.browser.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

/** Baseline values are kept in core UI so every browser control uses the same tokens. */
class TvTokensTest {
    @Test
    fun focusAndSurfaceTokensMatchTheBaseline() {
        assertEquals(Color(0xFF253041), TvColors.Raised)
        assertEquals(Color(0xFF080A0F), TvColors.Sunken)
        assertEquals(Color(0xFF263041), TvColors.Stroke)
        assertEquals(Color(0xFFFFB020), TvColors.Warning)
        assertEquals(180, TvMotion.FocusMillis)
        assertEquals(1.02f, TvMotion.FocusScale)
    }

    @Test
    fun layoutAndTypeTokensMatchTheBaseline() {
        assertEquals(800.dp, TvLayout.ColumnMaxWidth)
        assertEquals(4.dp, TvLayout.Space1)
        assertEquals(24.dp, TvLayout.RadiusDialog)
        assertEquals(36.sp, TvType.Display.fontSize)
        assertEquals(16.sp, TvType.Caption.fontSize)
    }
}
