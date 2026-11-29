package dev.tvbrowse.w0harness.web

import org.junit.Assert.*
import org.junit.Test

class PopupRulesTest {
    private val a = PopupRules.BASE + "same.html"
    private val b = "https://${PopupRules.SECONDARY}/assets/m3/target.html"
    @Test fun `800ms own gesture boundary and cross origin consent`() {
        for (age in listOf(0L, 799L, 800L)) {
            assertEquals("allow", PopupRules.decision(a, a, age))
            assertEquals("confirm", PopupRules.decision(a, b, age))
        }
        for (age in listOf(-1L, 801L, 1200L)) {
            assertEquals("block_gesture_expired", PopupRules.decision(a, b, age))
            assertEquals("block_gesture_expired", PopupRules.decision(a, a, age))
        }
    }
    @Test fun `only two exact https local origins and assets paths are admitted`() {
        for (url in listOf("https://example.com/assets/x", "http://${PopupRules.PRIMARY}/assets/x",
            "https://${PopupRules.PRIMARY}.evil/assets/x", "https://user@${PopupRules.PRIMARY}/assets/x",
            "https://${PopupRules.PRIMARY}:444/assets/x", "https://${PopupRules.PRIMARY}/outside", "file:///etc/passwd")) {
            assertFalse(url, PopupRules.isLocal(url))
            assertEquals("block_nonlocal_or_unknown", PopupRules.decision(a, url, 0))
        }
        assertFalse(PopupRules.isLocal(null))
        assertTrue(PopupRules.isLocal(a)); assertTrue(PopupRules.isLocal(b))
    }
    @Test fun `only transient policy permits a third live instance`() {
        assertEquals(3, PopupRules.cap(1)); assertEquals(2, PopupRules.cap(2)); assertEquals(2, PopupRules.cap(3))
        assertEquals(7, PopupRules.scenarios.size)
    }
}
