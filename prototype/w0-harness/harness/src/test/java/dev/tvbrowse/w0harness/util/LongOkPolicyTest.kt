package dev.tvbrowse.w0harness.util

import org.junit.Assert.*
import org.junit.Test

class LongOkPolicyTest {
    private val codes = listOf(23, 66, 160)
    private fun down(code: Int = 23, browser: Boolean = true) = LongOkPolicy.reduce(null, code, 0, 0, 100, 100, browser)
    private fun repeat(press: LongOkPolicy.Press?, code: Int, ms: Long, flag: Boolean = false) =
        LongOkPolicy.reduce(press, code, 0, 1, 100, 100 + ms, true, longPressFlag = flag)

    @Test fun `short press 599ms replays once for all OK codes`() {
        for (code in codes) {
            assertTrue(LongOkPolicy.isOkKey(code))
            assertEquals(LongOkPolicy.Action.BUFFER_DOWN, down(code).action)
            for (ms in listOf(-1L, 0L, 599L)) {
                val result = LongOkPolicy.reduce(down(code).press, code, 1, 0, 100, 100 + ms, true)
                assertEquals(LongOkPolicy.Action.REPLAY_SHORT_PRESS, result.action)
                assertNull(result.press)
            }
        }
    }
    @Test fun `first matching held DOWN at 600 toggles before release and 599 does not`() {
        for (code in codes) {
            val initial = down(code).press
            val early = repeat(initial, code, 599)
            assertEquals(LongOkPolicy.Action.CONSUME_REPEAT, early.action)
            val held = repeat(early.press, code, 600)
            assertEquals(LongOkPolicy.Action.TOGGLE_HUD, held.action)
            assertEquals(600L, held.durationMs)
            assertTrue(held.press!!.toggled)
        }
    }
    @Test fun `matching FLAG_LONG_PRESS repeat can toggle before timed threshold but never an initial or stray flag`() {
        for (code in codes) {
            val result = repeat(down(code).press, code, 500, flag = true)
            assertEquals(LongOkPolicy.Action.TOGGLE_HUD, result.action)
            assertEquals(500L, result.durationMs)
            assertEquals(LongOkPolicy.Action.CONSUME_REPEAT, repeat(null, code, 1000, flag = true).action)
            assertEquals(LongOkPolicy.Action.BUFFER_DOWN,
                LongOkPolicy.reduce(null, code, 0, 0, 100, 100, true, longPressFlag = true).action)
        }
    }
    @Test fun `remaining repeats and any UP after held toggle cannot toggle replay or click`() {
        for (code in codes) for (upDuration in listOf(0L, 599L, 600L, 1500L)) {
            var press = repeat(down(code).press, code, 600).press
            for (ms in listOf(601L, 700L, 1200L)) {
                val result = repeat(press, code, ms, flag = true)
                assertEquals(LongOkPolicy.Action.CONSUME_REPEAT, result.action)
                press = result.press
            }
            val released = LongOkPolicy.reduce(press, code, 1, 0, 100, 100 + upDuration, true)
            assertEquals(LongOkPolicy.Action.CONSUME_UP, released.action)
            assertNull(released.press)
        }
    }
    @Test fun `repeated holds toggle both ways regardless of HUD visibility`() {
        for (code in codes) for (initial in listOf(false, true)) {
            var visible = initial
            repeat(4) { n ->
                val result = repeat(down(code).press, code, 650)
                assertEquals(LongOkPolicy.Action.TOGGLE_HUD, result.action)
                visible = !visible
                assertEquals(if (n % 2 == 0) !initial else initial, visible)
                assertEquals(LongOkPolicy.Action.CONSUME_UP,
                    LongOkPolicy.reduce(result.press, code, 1, 0, 100, 100, true).action)
            }
        }
    }
    @Test fun `release alone never toggles or replays a long press`() {
        for (code in codes) for (ms in listOf(600L, 601L, 1500L)) {
            assertEquals(LongOkPolicy.Action.CONSUME_UP,
                LongOkPolicy.reduce(down(code).press, code, 1, 0, 100, 100 + ms, true).action)
        }
    }
    @Test fun `mismatched key time cancellation and leaving Browser cannot toggle`() {
        assertEquals(LongOkPolicy.Action.CONSUME_REPEAT, repeat(down(23).press, 66, 1000, true).action)
        assertEquals(LongOkPolicy.Action.CONSUME_REPEAT,
            LongOkPolicy.reduce(down().press, 23, 0, 1, 101, 1000, true, longPressFlag = true).action)
        assertEquals(LongOkPolicy.Action.CONSUME_REPEAT,
            LongOkPolicy.reduce(down().press, 23, 0, 1, 100, 1000, true, canceled = true).action)
        assertEquals(LongOkPolicy.Action.CONSUME_REPEAT,
            LongOkPolicy.reduce(down().press, 23, 0, 1, 100, 1000, false, longPressFlag = true).action)
        assertEquals(LongOkPolicy.Action.CONSUME_UP,
            LongOkPolicy.reduce(down().press, 23, 1, 0, 100, 200, true, canceled = true).action)
        assertNull(repeat(null, 66, 1000).press)
    }
    @Test fun `outside Browser and non OK keys preserve ordinary key behavior`() {
        for (code in codes) {
            assertEquals(LongOkPolicy.Action.PASS, down(code, false).action)
            assertEquals(LongOkPolicy.Action.PASS,
                LongOkPolicy.reduce(down(code, false).press, code, 1, 0, 100, 200, false).action)
        }
        for (code in listOf(4, 19, 20, 62, 82, 186)) {
            assertFalse(LongOkPolicy.isOkKey(code))
            for (action in listOf(0, 1, 2)) assertEquals(LongOkPolicy.Action.PASS,
                LongOkPolicy.reduce(null, code, action, 5, 100, 1000, true, longPressFlag = true).action)
        }
        assertEquals(LongOkPolicy.Action.PASS, LongOkPolicy.reduce(down().press, 23, 2, 1, 100, 1000, true).action)
    }
}
