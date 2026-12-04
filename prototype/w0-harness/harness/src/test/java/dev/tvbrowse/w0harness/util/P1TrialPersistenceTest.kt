package dev.tvbrowse.w0harness.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** M2.11.1 F1: recorder state survives process death; a cold start while armed is a drop. */
class P1TrialPersistenceTest {

    private fun cleanTrial(state: P1TrialRecorder.State, atMs: Long): P1TrialRecorder.Step {
        var s = P1TrialRecorder.onPassiveMediaState(state, playing = true)
        s = P1TrialRecorder.onKeyEvent(s, atMs, 22, 0, 0, 769, 4, s.variant, false, fullscreen = true).state
        s = P1TrialRecorder.onFullscreenRoute(s, 22, "forward", null, fullscreen = true).state
        s = P1TrialRecorder.onFullscreenMedia(s, 22, "forward", found = true, error = null, fullscreen = true).state
        return P1TrialRecorder.completePending(s, fullscreen = true)
    }

    @Test
    fun coldStartWhileArmedLogsProcessRestartedDropAndContinuesNumbering() {
        val persisted = P1TrialRecorder.Persisted(
            armed = true, variant = "locked", cursor = "off", trials = 3, drops = 0, session = "s-before",
        )
        val restored = P1TrialRecorder.restoreAfterProcessStart(persisted, nowMs = 5_000L)
        val drop = restored.restartDrop
        assertNotNull(drop)
        assertEquals(4, drop!!.trial)
        assertEquals(1, drop.drops)
        assertEquals("locked", drop.variant)
        assertEquals("off", drop.cursor)
        assertEquals("s-before", drop.previousSession)
        assertEquals(listOf(P1TrialRecorder.DROP_PROCESS_RESTARTED), drop.dropReasons)
        assertEquals("process_restarted", P1TrialRecorder.DROP_PROCESS_RESTARTED)

        val s = restored.state
        assertTrue(s.armed)
        assertEquals(4, s.trials)
        assertEquals(1, s.drops)
        assertEquals("locked", s.variant)
        assertEquals(5_000L, s.lastKeyMs)
        assertEquals("P1 trial 4 · drops 1", P1TrialRecorder.counterLabel(s))

        // The idle clock restarts at process start: the next clean trial is #5 and keeps the drop.
        val next = cleanTrial(s, 5_000L + P1TrialRecorder.IDLE_THRESHOLD_MS).completed!!
        assertEquals(5, next.trial)
        assertFalse(next.drop)
        assertEquals(1, next.drops)
    }

    @Test
    fun coldStartWithoutArmedStateIsNotADrop() {
        val none = P1TrialRecorder.restoreAfterProcessStart(null, nowMs = 1L)
        assertNull(none.restartDrop)
        assertFalse(none.state.armed)

        val disarmed = P1TrialRecorder.Persisted(
            armed = false, variant = "locked", cursor = "off", trials = 10, drops = 0, session = "s-x",
        )
        val restored = P1TrialRecorder.restoreAfterProcessStart(disarmed, nowMs = 1L)
        assertNull(restored.restartDrop)
        assertFalse(restored.state.armed)
    }

    @Test
    fun persistedSnapshotTracksArmTrialsDropsVariantAndDisarm() {
        val armed = P1TrialRecorder.arm(nowMs = 0L, variant = "unlocked", cursorOn = true)
        val afterTrial = cleanTrial(armed, P1TrialRecorder.IDLE_THRESHOLD_MS).state
        val p = P1TrialRecorder.toPersisted(afterTrial, session = "s-1")
        assertEquals(P1TrialRecorder.Persisted(true, "unlocked", "on", 1, 0, "s-1"), p)

        val off = P1TrialRecorder.toPersisted(P1TrialRecorder.disarm(afterTrial), session = "s-1")
        assertFalse(off.armed)
        assertNull(P1TrialRecorder.restoreAfterProcessStart(off, nowMs = 9L).restartDrop)
    }

    @Test
    fun reopeningSameVariantResumesButOtherVariantStartsFresh() {
        val locked = cleanTrial(P1TrialRecorder.arm(0L, "locked", cursorOn = false), 130_000L).state
        assertEquals(1, locked.trials)

        val resumed = P1TrialRecorder.armOrResume(locked, nowMs = 200_000L, variant = "locked", cursorOn = false)
        assertTrue(resumed.resumed)
        assertEquals(1, resumed.state.trials)
        assertTrue(resumed.state.armed)

        val other = P1TrialRecorder.armOrResume(locked, nowMs = 200_000L, variant = "unlocked", cursorOn = false)
        assertFalse(other.resumed)
        assertEquals(0, other.state.trials)
        assertEquals("unlocked", other.state.variant)
        assertEquals(200_000L, other.state.lastKeyMs)

        val fresh = P1TrialRecorder.armOrResume(P1TrialRecorder.State(), nowMs = 7L, variant = "locked", cursorOn = false)
        assertFalse(fresh.resumed)
        assertTrue(fresh.state.armed)
        assertEquals(0, fresh.state.trials)
    }
}
