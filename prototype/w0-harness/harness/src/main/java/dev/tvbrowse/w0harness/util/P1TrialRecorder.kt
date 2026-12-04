package dev.tvbrowse.w0harness.util

/**
 * Pure JVM reducer for M2.11 P1 sleep/wake trial recording (no Android imports).
 *
 * Tracks time since the last key (any source) while armed, triggers a trial on
 * the first key after >=120 s of no keys, and classifies drops per protocols.md P1:
 * fullscreen lost, playback stopped, activity recreated, or first key ignored/dropped.
 */
object P1TrialRecorder {

    const val IDLE_THRESHOLD_MS: Long = 120_000L

    /** M2.11.1 F1: a cold start while armed means the process died during the series. */
    const val DROP_PROCESS_RESTARTED = "process_restarted"
    private const val ACTION_DOWN: Int = 0
    private const val ACTION_UP: Int = 1

    val VALID_MEDIA_OUTCOMES: Set<String> = setOf("forward", "rewind", "toggle", "play", "pause")

    data class ConfigDiffEntry(val from: String, val to: String)

    data class PendingTrial(
        val trial: Int,
        val idleS: Long,
        val keyCode: Int,
        val source: Int,
        val deviceId: Int,
        val variant: String,
        val cursor: String,
        val fullscreenBefore: Boolean,
        val playingBefore: Boolean,
        val activityRecreated: Boolean,
        val customViewHidden: Boolean,
        val configChanged: Map<String, ConfigDiffEntry>,
        val awaitingMedia: Boolean = false,
        val pendingOutcome: String? = null,
    )

    data class TrialRecord(
        val trial: Int,
        val idleS: Long,
        val keyCode: Int,
        val source: Int,
        val deviceId: Int,
        val variant: String,
        val cursor: String,
        val fullscreenBefore: Boolean,
        val fullscreenAfter: Boolean,
        val playingBefore: Boolean,
        val playingAfter: Boolean,
        val activityRecreated: Boolean,
        val customViewHidden: Boolean,
        val configChanged: Map<String, ConfigDiffEntry>,
        val firstKeyReachedApp: Boolean,
        val firstKeyResult: String,
        val drop: Boolean,
        val drops: Int,
        val dropReasons: List<String>,
    )

    data class State(
        val armed: Boolean = false,
        val lastKeyMs: Long = 0L,
        val trials: Int = 0,
        val drops: Int = 0,
        val passivePlaying: Boolean = false,
        val activityRecreated: Boolean = false,
        val customViewHidden: Boolean = false,
        val configChanged: Map<String, ConfigDiffEntry> = emptyMap(),
        val pending: PendingTrial? = null,
        val variant: String = "locked",
        val cursor: String = "off",
    )

    data class Step(val state: State, val completed: TrialRecord? = null)

    /** Snapshot persisted outside the process (prefs) so process death is visible (F1). */
    data class Persisted(
        val armed: Boolean,
        val variant: String,
        val cursor: String,
        val trials: Int,
        val drops: Int,
        val session: String,
    )

    /** The drop recorded on a cold start while armed; no key was involved. */
    data class RestartDrop(
        val trial: Int,
        val drops: Int,
        val variant: String,
        val cursor: String,
        val previousSession: String,
        val dropReasons: List<String> = listOf(DROP_PROCESS_RESTARTED),
    )

    data class Restore(val state: State, val restartDrop: RestartDrop?)

    data class ArmResult(val state: State, val resumed: Boolean)

    fun arm(nowMs: Long): State = State(armed = true, lastKeyMs = nowMs)

    fun arm(nowMs: Long, variant: String, cursorOn: Boolean): State =
        State(armed = true, lastKeyMs = nowMs, variant = normalizeVariant(variant), cursor = cursorLabel(cursorOn))

    /**
     * Re-opening the P1 entry for the variant that is already armed resumes the
     * series (trial numbers and drops kept). Any other variant starts a new series.
     */
    fun armOrResume(state: State, nowMs: Long, variant: String, cursorOn: Boolean): ArmResult {
        val v = normalizeVariant(variant)
        if (state.armed && state.variant == v) {
            return ArmResult(state.copy(cursor = cursorLabel(cursorOn)), resumed = true)
        }
        return ArmResult(arm(nowMs, v, cursorOn), resumed = false)
    }

    /** Clean end of the series (last activity finished): the next cold start is not a drop. */
    fun disarm(state: State): State = State(trials = state.trials, drops = state.drops, variant = state.variant, cursor = state.cursor)

    fun toPersisted(state: State, session: String): Persisted =
        Persisted(state.armed, state.variant, state.cursor, state.trials, state.drops, session)

    fun restoreAfterProcessStart(persisted: Persisted?, nowMs: Long): Restore {
        if (persisted == null || !persisted.armed) return Restore(State(), null)
        val drop = RestartDrop(
            trial = persisted.trials + 1,
            drops = persisted.drops + 1,
            variant = normalizeVariant(persisted.variant),
            cursor = persisted.cursor,
            previousSession = persisted.session,
        )
        val state = State(
            armed = true,
            lastKeyMs = nowMs,
            trials = drop.trial,
            drops = drop.drops,
            variant = drop.variant,
            cursor = drop.cursor,
        )
        return Restore(state, drop)
    }

    private fun normalizeVariant(variant: String): String = if (variant == "unlocked") "unlocked" else "locked"

    private fun cursorLabel(cursorOn: Boolean): String = if (cursorOn) "on" else "off"

    fun counterLabel(state: State): String = "P1 trial ${state.trials} · drops ${state.drops}"

    fun onActivityCreated(state: State): State =
        if (!state.armed) state else state.copy(activityRecreated = true, passivePlaying = false)

    fun onFullscreenHidden(state: State): State =
        if (!state.armed) state else state.copy(customViewHidden = true, passivePlaying = false)

    fun onConfigurationChanged(state: State, changed: Map<String, Pair<String, String>>): State {
        if (!state.armed || changed.isEmpty()) return state
        val merged = LinkedHashMap(state.configChanged)
        for ((k, pair) in changed) {
            val prev = merged[k]
            merged[k] = ConfigDiffEntry(from = prev?.from ?: pair.first, to = pair.second)
        }
        return state.copy(configChanged = merged)
    }

    fun onPassiveMediaState(state: State, playing: Boolean): State =
        if (!state.armed) state else state.copy(passivePlaying = playing)

    fun onKeyEvent(
        state: State,
        nowMs: Long,
        keyCode: Int,
        action: Int,
        repeat: Int,
        source: Int,
        deviceId: Int,
        variant: String,
        cursorOn: Boolean,
        fullscreen: Boolean,
    ): Step {
        if (!state.armed) return Step(state)
        val currentPending = state.pending
        if (currentPending != null) {
            val samePressContinuation =
                keyCode == currentPending.keyCode &&
                    (action == ACTION_UP || (action == ACTION_DOWN && repeat > 0))
            if (samePressContinuation) {
                return Step(state.copy(lastKeyMs = nowMs))
            }
            return finalizePending(
                state.copy(lastKeyMs = nowMs),
                fullscreenAfter = fullscreen,
                outcome = currentPending.pendingOutcome ?: "none",
            )
        }

        val idleMs = nowMs - state.lastKeyMs
        if (idleMs < IDLE_THRESHOLD_MS) {
            return Step(
                state.copy(
                    lastKeyMs = nowMs,
                    customViewHidden = false,
                    configChanged = emptyMap(),
                ),
            )
        }

        val normalizedVariant = if (variant == "unlocked") "unlocked" else "locked"
        val cursorLabel = if (cursorOn) "on" else "off"
        val pending = PendingTrial(
            trial = state.trials + 1,
            idleS = idleMs / 1000L,
            keyCode = keyCode,
            source = source,
            deviceId = deviceId,
            variant = normalizedVariant,
            cursor = cursorLabel,
            fullscreenBefore = fullscreen,
            playingBefore = state.passivePlaying,
            activityRecreated = state.activityRecreated,
            customViewHidden = state.customViewHidden,
            configChanged = state.configChanged,
        )
        return Step(
            state.copy(
                lastKeyMs = nowMs,
                activityRecreated = false,
                customViewHidden = false,
                configChanged = emptyMap(),
                pending = pending,
            ),
        )
    }

    fun onFullscreenRoute(
        state: State,
        keyCode: Int,
        actionJs: String?,
        drop: String?,
        fullscreen: Boolean,
    ): Step {
        val p = state.pending ?: return Step(state)
        if (p.keyCode != keyCode) return Step(state)
        if (drop != null) {
            return finalizePending(state, fullscreenAfter = fullscreen, outcome = "drop:$drop")
        }
        if (actionJs != null) {
            return Step(state.copy(pending = p.copy(awaitingMedia = true, pendingOutcome = actionJs)))
        }
        return finalizePending(state, fullscreenAfter = fullscreen, outcome = "none")
    }

    fun onFullscreenMedia(
        state: State,
        keyCode: Int,
        actionJs: String,
        found: Boolean?,
        error: String?,
        fullscreen: Boolean,
    ): Step {
        val p = state.pending ?: return Step(state)
        if (p.keyCode != keyCode) return Step(state)
        val outcome = when {
            error != null -> "error:$error"
            found == false -> "no_video"
            else -> actionJs
        }
        return Step(state.copy(pending = p.copy(awaitingMedia = false, pendingOutcome = outcome))).also {
            // Actual completion runs in completePending after passive M29_STATE delivery.
            @Suppress("UNUSED_EXPRESSION")
            fullscreen
        }
    }

    fun onUnhandledKeyRelease(state: State, keyCode: Int, fullscreen: Boolean): Step {
        val p = state.pending ?: return Step(state)
        if (p.keyCode != keyCode || p.awaitingMedia || p.pendingOutcome != null) return Step(state)
        return finalizePending(state, fullscreenAfter = fullscreen, outcome = "none")
    }

    fun completePending(state: State, fullscreen: Boolean): Step {
        val p = state.pending ?: return Step(state)
        return finalizePending(state, fullscreenAfter = fullscreen, outcome = p.pendingOutcome ?: "none")
    }

    fun classifyDropReasons(
        fullscreenBefore: Boolean,
        fullscreenAfter: Boolean,
        customViewHidden: Boolean,
        playingBefore: Boolean,
        playingAfter: Boolean,
        activityRecreated: Boolean,
        firstKeyReachedApp: Boolean,
        firstKeyResult: String,
    ): List<String> {
        val reasons = mutableListOf<String>()
        if (!fullscreenBefore || !fullscreenAfter || customViewHidden) reasons.add("fullscreen_lost")
        if (!playingBefore || !playingAfter) reasons.add("playback_stopped")
        if (activityRecreated) reasons.add("activity_recreated")
        if (!firstKeyReachedApp || firstKeyResult !in VALID_MEDIA_OUTCOMES) reasons.add("first_key_dropped")
        return reasons
    }

    private fun finalizePending(state: State, fullscreenAfter: Boolean, outcome: String): Step {
        val p = state.pending ?: return Step(state)
        val playingAfter = state.passivePlaying
        val reasons = classifyDropReasons(
            fullscreenBefore = p.fullscreenBefore,
            fullscreenAfter = fullscreenAfter,
            customViewHidden = p.customViewHidden,
            playingBefore = p.playingBefore,
            playingAfter = playingAfter,
            activityRecreated = p.activityRecreated,
            firstKeyReachedApp = true,
            firstKeyResult = outcome,
        )
        val isDrop = reasons.isNotEmpty()
        val nextDrops = state.drops + if (isDrop) 1 else 0
        val record = TrialRecord(
            trial = p.trial,
            idleS = p.idleS,
            keyCode = p.keyCode,
            source = p.source,
            deviceId = p.deviceId,
            variant = p.variant,
            cursor = p.cursor,
            fullscreenBefore = p.fullscreenBefore,
            fullscreenAfter = fullscreenAfter,
            playingBefore = p.playingBefore,
            playingAfter = playingAfter,
            activityRecreated = p.activityRecreated,
            customViewHidden = p.customViewHidden,
            configChanged = p.configChanged,
            firstKeyReachedApp = true,
            firstKeyResult = outcome,
            drop = isDrop,
            drops = nextDrops,
            dropReasons = reasons,
        )
        return Step(
            state = state.copy(
                trials = p.trial,
                drops = nextDrops,
                pending = null,
            ),
            completed = record,
        )
    }
}
