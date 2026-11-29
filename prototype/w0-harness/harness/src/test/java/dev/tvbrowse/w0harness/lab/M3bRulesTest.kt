package dev.tvbrowse.w0harness.lab

import dev.tvbrowse.w0harness.app.AdbAction
import dev.tvbrowse.w0harness.app.AdbExtras
import org.junit.Assert.*
import org.junit.Test

/** Pure rules only; not WebView/provider/input runtime evidence. */
class M3bRulesTest {
    @Test fun `blocklist is off by default and exact host only`() {
        val list = TestBlocklist("# fake only\nads.w0-test.invalid\nmetrics.w0-test.invalid")
        assertFalse(list.enabled)
        assertFalse(list.matches("https://ads.w0-test.invalid/a"))
        list.enabled = true
        assertTrue(list.matches("https://ADS.w0-test.invalid/a"))
        assertTrue(list.matches("http://ads.w0-test.invalid:80/a"))
        for (url in listOf("https://sub.ads.w0-test.invalid", "https://ads.w0-test.invalid.evil.invalid",
            "https://ads.w0-test.invalid@safe.invalid", "file://ads.w0-test.invalid/a", "not a url",
            "https://adblock.turtlecute.org")) assertFalse(url, list.matches(url))
        list.enabled = false
        assertFalse(list.matches("https://ads.w0-test.invalid"))
    }
    @Test fun `only tiny reserved fake lists allowed`() {
        for (text in listOf("ads.example.com", "https://ads.test.invalid", (0..20).joinToString("\n") { "test$it.invalid" })) {
            assertTrue(runCatching { TestBlocklist(text) }.isFailure)
        }
        assertEquals(setOf("a.invalid"), TestBlocklist("a.invalid\nA.invalid # duplicate").hosts)
    }
    @Test fun `cursor fixed step accelerates and clamps`() {
        assertEquals(16f, CursorRules.step(0), 0f)
        assertEquals(16f, CursorRules.step(3), 0f)
        assertEquals(32f, CursorRules.step(4), 0f)
        assertEquals(64f, CursorRules.step(10), 0f)
        assertEquals(CursorRules.Point(0f, 0f), CursorRules.move(CursorRules.Point(1f, 0f), 21, 10, 100, 100))
        assertEquals(CursorRules.Point(99f, 99f), CursorRules.move(CursorRules.Point(99f, 99f), 22, 10, 100, 100))
        assertEquals(CursorRules.Point(0f, 0f), CursorRules.move(CursorRules.Point(0f, 0f), 20, 0, 0, 0))
        assertEquals(CursorRules.Point(50f, 34f), CursorRules.move(CursorRules.Point(50f, 50f), 19, 0, 100, 100))
    }
    @Test fun `frame distribution is bounded nearest rank with truthful empty sample`() {
        assertEquals(0, CursorRules.distribution(emptyList())["samples"])
        val result = CursorRules.distribution(listOf(50.0, 10.0, 20.0, 16.7, 33.3))
        assertEquals(20.0, result["p50Ms"])
        assertEquals(50.0, result["p95Ms"])
        assertEquals(1, result["under16_7"])
        assertEquals(3, result["from16_7to33_3"])
        assertEquals(1, result["over33_3"])
    }
    @Test fun `all M3b hooks parse without widening unknown action handling`() {
        for (name in listOf("set_test_blocklist", "blocklist_snapshot", "sw_probe", "sw_run", "sw_stop",
            "cursor_page", "set_cursor", "cursor_mode", "cursor_center", "cursor_move")) {
            val parsed = AdbExtras.parse(mapOf(AdbExtras.KEY_ACTION to name, AdbExtras.KEY_VALUE to "22:10"))
            assertEquals(AdbAction.valueOf(name.uppercase()), parsed.action)
            assertEquals("22:10", parsed.value)
            assertTrue(parsed.ignored.isEmpty())
        }
        assertNull(AdbExtras.parse(mapOf(AdbExtras.KEY_ACTION to "sw_remote_url")).action)
    }
}
