package dev.tvbrowse.browser.core.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeBrowsingPolicyTest {
    @Test
    fun preferenceOverridesGmsButCannotEnableNogms() {
        assertTrue(SafeBrowsingPolicy.effective(true, true))
        assertFalse(SafeBrowsingPolicy.effective(true, false))
        assertFalse(SafeBrowsingPolicy.effective(false, true))
        assertFalse(SafeBrowsingPolicy.effective(false, false))
    }
}
