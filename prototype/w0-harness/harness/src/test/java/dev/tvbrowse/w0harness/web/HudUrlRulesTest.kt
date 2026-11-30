package dev.tvbrowse.w0harness.web

import org.junit.Assert.*
import org.junit.Test

class HudUrlRulesTest {
    @Test fun requestBeatsPreviousUntilStart() {
        assertEquals("Loading · B", HudUrlRules.display("B", "A").text)
        assertTrue(HudUrlRules.display("B", "A").pending)
    }
    @Test fun startOrCommitClearsRequestAndRedirectWins() {
        assertEquals("redirect", HudUrlRules.display(null, "redirect").url)
        assertFalse(HudUrlRules.display(null, "redirect").pending)
    }
    @Test fun retrySameUrlStillPending() { assertTrue(HudUrlRules.display("A", "A").pending) }
    @Test fun newerRequestWins() { assertEquals("C", HudUrlRules.display("C", "B").url) }
    @Test fun stackTargetAndBlankTab() {
        assertEquals("stack", HudUrlRules.display("stack", "other tab").url)
        assertEquals("(no page loaded)", HudUrlRules.display(null, null).text)
    }
}
