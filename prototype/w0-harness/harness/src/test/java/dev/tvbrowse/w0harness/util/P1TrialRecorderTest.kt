package dev.tvbrowse.w0harness.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class P1TrialRecorderTest {

    private fun armAt(t: Long = 1_000L): P1TrialRecorder.State =
        P1TrialRecorder.onPassiveMediaState(P1TrialRecorder.arm(t), playing = true)

    @Test
    fun exact120SecondBoundaryTriggersAt120000MsNot119999Ms() {
        // 119_999 ms elapsed -> must NOT trigger a P1_TRIAL, and must reset the idle window.
        val armed = armAt(1_000L)
        val beforeBoundary = P1TrialRecorder.onKeyEvent(
            state = armed,
            nowMs = 120_999L,
            keyCode = 22,
            action = 0,
            repeat = 0,
            source = 769,
            deviceId = 4,
            variant = "locked",
            cursorOn = false,
            fullscreen = true,
        )
        assertNull(beforeBoundary.completed)
        assertNull(beforeBoundary.state.pending)
        assertEquals(120_999L, beforeBoundary.state.lastKeyMs)

        // Release at 121_020 ms updates lastKeyMs as well.
        val afterUp = P1TrialRecorder.onKeyEvent(
            state = beforeBoundary.state,
            nowMs = 121_020L,
            keyCode = 22,
            action = 1,
            repeat = 0,
            source = 769,
            deviceId = 4,
            variant = "locked",
            cursorOn = false,
            fullscreen = true,
        )
        assertNull(afterUp.state.pending)

        // Exact 120_000 ms after 121_020 ms (= 241_020 ms) -> MUST start trial 1 with idleS = 120.
        val atBoundary = P1TrialRecorder.onKeyEvent(
            state = afterUp.state,
            nowMs = 241_020L,
            keyCode = 22,
            action = 0,
            repeat = 0,
            source = 769,
            deviceId = 4,
            variant = "locked",
            cursorOn = false,
            fullscreen = true,
        )
        assertNotNull(atBoundary.state.pending)
        assertEquals(1, atBoundary.state.pending?.trial)
        assertEquals(120L, atBoundary.state.pending?.idleS)

        val routed = P1TrialRecorder.onFullscreenRoute(atBoundary.state, 22, "forward", null, fullscreen = true)
        val media = P1TrialRecorder.onFullscreenMedia(routed.state, 22, "forward", found = true, error = null, fullscreen = true)
        val done = P1TrialRecorder.completePending(media.state, fullscreen = true)
        val record = done.completed!!
        assertEquals(1, record.trial)
        assertEquals(120L, record.idleS)
        assertEquals(22, record.keyCode)
        assertEquals(769, record.source)
        assertEquals(4, record.deviceId)
        assertEquals("locked", record.variant)
        assertEquals("off", record.cursor)
        assertTrue(record.fullscreenBefore)
        assertTrue(record.fullscreenAfter)
        assertTrue(record.playingBefore)
        assertTrue(record.playingAfter)
        assertFalse(record.activityRecreated)
        assertFalse(record.customViewHidden)
        assertTrue(record.configChanged.isEmpty())
        assertTrue(record.firstKeyReachedApp)
        assertEquals("forward", record.firstKeyResult)
        assertFalse(record.drop)
        assertEquals(0, record.drops)
        assertEquals("P1 trial 1 · drops 0", P1TrialRecorder.counterLabel(done.state))
    }

    @Test
    fun keyDuringWindowResetsIdleTimerAndIdleTransientFlags() {
        var state = armAt(0L)
        // Transient config/hide at 50 s, then a key at 60 s resets the idle window.
        state = P1TrialRecorder.onConfigurationChanged(state, mapOf("keyboard" to ("1" to "2")))
        state = P1TrialRecorder.onFullscreenHidden(state)
        state = P1TrialRecorder.onPassiveMediaState(state, playing = true)
        state = P1TrialRecorder.onKeyEvent(state, 60_000L, 22, 0, 0, 769, 1, "locked", false, true).state
        state = P1TrialRecorder.onKeyEvent(state, 60_050L, 22, 1, 0, 769, 1, "locked", false, true).state

        // 130 s after original arm (= 130_000 ms), only ~70 s since the 60 s key -> no trial.
        val mid = P1TrialRecorder.onKeyEvent(state, 130_000L, 22, 0, 0, 769, 1, "locked", false, true)
        assertNull(mid.state.pending)
        assertNull(mid.completed)
        val midUp = P1TrialRecorder.onKeyEvent(mid.state, 130_040L, 22, 1, 0, 769, 1, "locked", false, true)

        // 125 s after 130_040 ms (= 255_040 ms) -> triggers clean trial 1 without stale pre-reset flags.
        val wake = P1TrialRecorder.onKeyEvent(midUp.state, 255_040L, 22, 0, 0, 769, 1, "locked", false, true)
        assertNotNull(wake.state.pending)
        assertFalse(wake.state.pending!!.customViewHidden)
        assertTrue(wake.state.pending!!.configChanged.isEmpty())
    }

    @Test
    fun dropClassificationCoversEachCauseIndependently() {
        // 1. Fullscreen lost via customViewHidden during idle
        run {
            var s = armAt(0L)
            s = P1TrialRecorder.onFullscreenHidden(s)
            s = P1TrialRecorder.onPassiveMediaState(s, playing = true)
            s = P1TrialRecorder.onKeyEvent(s, 125_000L, 22, 0, 0, 769, 1, "locked", false, fullscreen = true).state
            s = P1TrialRecorder.onFullscreenRoute(s, 22, "forward", null, fullscreen = true).state
            s = P1TrialRecorder.onFullscreenMedia(s, 22, "forward", found = true, error = null, fullscreen = true).state
            val rec = P1TrialRecorder.completePending(s, fullscreen = true).completed!!
            assertTrue(rec.drop)
            assertEquals(listOf("fullscreen_lost"), rec.dropReasons)
        }

        // 2. Fullscreen lost after key (fullscreenAfter = false)
        run {
            var s = armAt(0L)
            s = P1TrialRecorder.onKeyEvent(s, 125_000L, 22, 0, 0, 769, 1, "locked", false, fullscreen = true).state
            s = P1TrialRecorder.onFullscreenRoute(s, 22, "forward", null, fullscreen = true).state
            s = P1TrialRecorder.onFullscreenMedia(s, 22, "forward", found = true, error = null, fullscreen = false).state
            val rec = P1TrialRecorder.completePending(s, fullscreen = false).completed!!
            assertTrue(rec.drop)
            assertEquals(listOf("fullscreen_lost"), rec.dropReasons)
        }

        // 3. Playback stopped (playingAfter = false)
        run {
            var s = armAt(0L)
            s = P1TrialRecorder.onKeyEvent(s, 125_000L, 22, 0, 0, 769, 1, "locked", false, fullscreen = true).state
            s = P1TrialRecorder.onFullscreenRoute(s, 22, "forward", null, fullscreen = true).state
            s = P1TrialRecorder.onFullscreenMedia(s, 22, "forward", found = true, error = null, fullscreen = true).state
            s = P1TrialRecorder.onPassiveMediaState(s, playing = false)
            val rec = P1TrialRecorder.completePending(s, fullscreen = true).completed!!
            assertTrue(rec.drop)
            assertEquals(listOf("playback_stopped"), rec.dropReasons)
        }

        // 4. Activity recreated since arming / previous trial
        run {
            var s = armAt(0L)
            s = P1TrialRecorder.onActivityCreated(s)
            s = P1TrialRecorder.onPassiveMediaState(s, playing = true)
            s = P1TrialRecorder.onKeyEvent(s, 125_000L, 22, 0, 0, 769, 1, "unlocked", false, fullscreen = true).state
            s = P1TrialRecorder.onFullscreenRoute(s, 22, "forward", null, fullscreen = true).state
            s = P1TrialRecorder.onFullscreenMedia(s, 22, "forward", found = true, error = null, fullscreen = true).state
            val rec = P1TrialRecorder.completePending(s, fullscreen = true).completed!!
            assertTrue(rec.drop)
            assertTrue(rec.activityRecreated)
            assertEquals(listOf("activity_recreated"), rec.dropReasons)
        }

        // 5. First key dropped by router (orphan_up) or ignored (none)
        run {
            var s = armAt(0L)
            s = P1TrialRecorder.onKeyEvent(s, 125_000L, 22, 1, 0, 769, 1, "locked", false, fullscreen = true).state
            val routed = P1TrialRecorder.onFullscreenRoute(s, 22, null, "orphan_up", fullscreen = true)
            val rec = routed.completed!!
            assertTrue(rec.drop)
            assertEquals("drop:orphan_up", rec.firstKeyResult)
            assertEquals(listOf("first_key_dropped"), rec.dropReasons)
        }

        run {
            var s = armAt(0L)
            s = P1TrialRecorder.onKeyEvent(s, 125_000L, 19, 0, 0, 769, 1, "locked", false, fullscreen = true).state
            s = P1TrialRecorder.onKeyEvent(s, 125_030L, 19, 1, 0, 769, 1, "locked", false, fullscreen = true).state
            val done = P1TrialRecorder.onUnhandledKeyRelease(s, 19, fullscreen = true)
            val rec = done.completed!!
            assertTrue(rec.drop)
            assertEquals("none", rec.firstKeyResult)
            assertEquals(listOf("first_key_dropped"), rec.dropReasons)
        }
    }

    @Test
    fun lockedVsUnlockedAndCursorAndConfigChangeWithoutDrop() {
        var s = armAt(0L)
        // Locked swallows config change: configChanged is recorded, but NOT classified as a drop!
        s = P1TrialRecorder.onConfigurationChanged(
            s,
            mapOf("keyboard" to ("1" to "2"), "keyboardHidden" to ("2" to "1")),
        )
        s = P1TrialRecorder.onKeyEvent(s, 130_000L, 22, 0, 0, 769, 7, "locked", cursorOn = false, fullscreen = true).state
        s = P1TrialRecorder.onKeyEvent(s, 130_020L, 22, 1, 0, 769, 7, "locked", cursorOn = false, fullscreen = true).state
        s = P1TrialRecorder.onFullscreenRoute(s, 22, "forward", null, fullscreen = true).state
        s = P1TrialRecorder.onFullscreenMedia(s, 22, "forward", found = true, error = null, fullscreen = true).state
        val firstStep = P1TrialRecorder.completePending(s, fullscreen = true)
        val first = firstStep.completed!!
        assertEquals("locked", first.variant)
        assertEquals("off", first.cursor)
        assertFalse(first.drop)
        assertEquals("1", first.configChanged["keyboard"]?.from)
        assertEquals("2", first.configChanged["keyboard"]?.to)
        assertEquals("P1 trial 1 · drops 0", P1TrialRecorder.counterLabel(firstStep.state))

        // Second trial in unlocked variant with cursor on, recreating during idle -> drop count increments to 1.
        s = P1TrialRecorder.onActivityCreated(firstStep.state)
        s = P1TrialRecorder.onKeyEvent(s, 260_000L, 22, 0, 0, 769, 7, "unlocked", cursorOn = true, fullscreen = false).state
        s = P1TrialRecorder.onKeyEvent(s, 260_020L, 22, 1, 0, 769, 7, "unlocked", cursorOn = true, fullscreen = false).state
        val secondStep = P1TrialRecorder.onUnhandledKeyRelease(s, 22, fullscreen = false)
        val second = secondStep.completed!!
        assertEquals(2, second.trial)
        assertEquals("unlocked", second.variant)
        assertEquals("on", second.cursor)
        assertTrue(second.drop)
        assertEquals(1, second.drops)
        assertEquals("P1 trial 2 · drops 1", P1TrialRecorder.counterLabel(secondStep.state))
    }
}
