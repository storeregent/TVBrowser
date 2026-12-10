package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserPreferencesTest {
    @Test
    fun firstRunDefaultsAreFlavorSpecificAndNeverPreselectAnEngine() {
        val gms = BrowserPreferenceValues.defaults(Distribution.Gms)
        assertFalse(gms.firstRunComplete)
        assertNull(gms.engine)
        assertTrue(gms.suggestionsEnabled)
        assertTrue(gms.safeBrowsingEnabled)
        val nogms = BrowserPreferenceValues.defaults(Distribution.Nogms)
        assertFalse(nogms.firstRunComplete)
        assertNull(nogms.engine)
        assertTrue(nogms.suggestionsEnabled)
        assertFalse(nogms.safeBrowsingEnabled)
        assertEquals(gms.copy(safeBrowsingEnabled = false), nogms)
    }
}
