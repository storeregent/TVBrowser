package dev.tvbrowse.w0harness.util

import org.junit.Assert.*
import org.junit.Test

class LongOkPolicyTest {
    private fun down(code: Int = 23, browser: Boolean = true) = LongOkPolicy.reduce(null, code, 0, 0, 100, 100, browser)
    private fun up(code: Int, duration: Long, browser: Boolean = true, canceled: Boolean = false) =
        LongOkPolicy.reduce(down(code, browser).press, code, 1, 0, 100, 100 + duration, browser, canceled)

    @Test fun `all three OK codes buffer browser down and replay short press with exact 600ms boundary`() {
        for (code in listOf(23, 66, 160)) {
            assertTrue(LongOkPolicy.isOkKey(code))
            assertEquals(LongOkPolicy.Action.BUFFER_DOWN, down(code).action)
            for (ms in listOf(-1L, 0L, 599L)) assertEquals(LongOkPolicy.Action.REPLAY_SHORT_PRESS, up(code, ms).action)
            for (ms in listOf(600L, 601L, 1500L)) {
                val result = up(code, ms)
                assertEquals(LongOkPolicy.Action.TOGGLE_HUD, result.action)
                assertEquals(ms, result.durationMs)
                assertNull(result.press)
            }
        }
    }
    @Test fun `toggle is independent of visibility and works repeatedly in both directions`() {
        for (code in listOf(23, 66, 160)) {
            for (initial in listOf(false, true)) {
                var visible = initial
                repeat(4) {
                    if (up(code, 600).action == LongOkPolicy.Action.TOGGLE_HUD) visible = !visible
                    assertEquals(if (it % 2 == 0) !initial else initial, visible)
                }
            }
        }
    }
    @Test fun `all held DOWN repeats consumed without toggle then stale adb UP toggles once`() {
        for (code in listOf(23, 66, 160)) {
            var press = down(code).press
            for (repeat in listOf(1, 2, 20)) {
                val result = LongOkPolicy.reduce(press, code, 0, repeat, 100, 750, true)
                assertEquals(LongOkPolicy.Action.CONSUME_REPEAT, result.action)
                press = result.press
            }
            val release = LongOkPolicy.reduce(press, code, 1, 0, 100, 100, true)
            assertEquals(LongOkPolicy.Action.TOGGLE_HUD, release.action)
            assertEquals(650L, release.durationMs)
            assertEquals(LongOkPolicy.Action.PASS, LongOkPolicy.reduce(release.press, code, 1, 0, 100, 100, true).action)
        }
    }
    @Test fun `stray or mismatched repeat cannot manufacture a held press`() {
        assertEquals(LongOkPolicy.Action.CONSUME_REPEAT, LongOkPolicy.reduce(null, 23, 0, 1, 100, 1000, true).action)
        assertEquals(LongOkPolicy.Action.PASS, LongOkPolicy.reduce(null, 23, 1, 0, 100, 1000, true).action)
        val press = down().press
        assertEquals(LongOkPolicy.Action.PASS, LongOkPolicy.reduce(press, 66, 1, 0, 100, 1000, true).action)
        assertEquals(LongOkPolicy.Action.PASS, LongOkPolicy.reduce(press, 23, 1, 0, 101, 1000, true).action)
        val repeat = LongOkPolicy.reduce(press, 66, 0, 1, 100, 1000, true)
        assertEquals(press, repeat.press)
    }
    @Test fun `canceled long UP consumed without toggling and non-browser short presses unchanged`() {
        for (code in listOf(23, 66, 160)) {
            assertEquals(LongOkPolicy.Action.CONSUME_UP, up(code, 600, canceled = true).action)
            assertEquals(LongOkPolicy.Action.PASS, up(code, 600, browser = false).action)
            assertEquals(LongOkPolicy.Action.CONSUME_UP, up(code, 599, canceled = true).action)
        }
    }
    @Test fun `short press replays once and outside-browser keys never buffered`() {
        for (code in listOf(23, 66, 160)) {
            val released = up(code, 100)
            assertEquals(LongOkPolicy.Action.REPLAY_SHORT_PRESS, released.action)
            assertNull(released.press)
            assertEquals(LongOkPolicy.Action.PASS, LongOkPolicy.reduce(released.press, code, 1, 0, 100, 200, true).action)
            assertEquals(LongOkPolicy.Action.PASS, down(code, browser = false).action)
            assertEquals(LongOkPolicy.Action.PASS, up(code, 100, browser = false).action)
            assertEquals(LongOkPolicy.Action.CONSUME_UP,
                LongOkPolicy.reduce(down(code).press, code, 1, 0, 100, 200, false).action)
        }
    }
    @Test fun `other keys and actions never toggle or consume`() {
        for (code in listOf(4, 19, 20, 62, 82)) {
            assertFalse(LongOkPolicy.isOkKey(code))
            for (action in listOf(0, 1, 2)) assertEquals(LongOkPolicy.Action.PASS,
                LongOkPolicy.reduce(null, code, action, 5, 100, 1000, true).action)
        }
        assertEquals(LongOkPolicy.Action.PASS, LongOkPolicy.reduce(down().press, 23, 2, 1, 100, 1000, true).action)
    }
}
