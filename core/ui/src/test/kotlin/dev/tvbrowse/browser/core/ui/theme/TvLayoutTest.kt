package dev.tvbrowse.browser.core.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class TvLayoutTest {
    @Test
    fun insetIsFivePercentOnLargeScreens() {
        assertEquals(96.dp, TvLayout.safeAreaInset(1920.dp))
    }

    @Test
    fun insetNeverDropsBelowMinimum() {
        assertEquals(TvLayout.SafeAreaMinimum, TvLayout.safeAreaInset(540.dp))
    }
}
