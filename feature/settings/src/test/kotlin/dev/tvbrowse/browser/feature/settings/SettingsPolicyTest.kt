package dev.tvbrowse.browser.feature.settings

import dev.tvbrowse.browser.core.engine.Distribution
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsPolicyTest {
    @Test
    fun safeBrowsingIsUnavailableOnNogms() {
        assertFalse(safeBrowsingAvailable(Distribution.Nogms))
        assertTrue(safeBrowsingAvailable(Distribution.Gms))
    }
}
