package dev.tvbrowse.w0harness.util

import android.content.Context
import android.content.SharedPreferences
import dev.tvbrowse.w0harness.log.LogIo
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.p1.P1DebugHook

/**
 * Application-scoped passive observer wrapping [P1TrialRecorder] so armed state
 * and `activityRecreated` survive `BrowserActivityUnlocked` config-change recreation.
 *
 * M2.11.1 F1: armed/variant/cursor/trials/drops are persisted in the `w0_p1`
 * prefs (written on the LogIo thread, never on main). A cold start while armed
 * logs one `P1_TRIAL` drop `process_restarted` and resumes the series.
 */
class P1TrialSession {

    private var state = P1TrialRecorder.State()
    private var prefs: SharedPreferences? = null
    private var sessionId: String = ""
    var onCounterChanged: ((armed: Boolean, label: String) -> Unit)? = null

    val isArmed: Boolean
        get() = state.armed

    val hasPendingTrial: Boolean
        get() = state.pending != null

    fun counterLabel(): String = P1TrialRecorder.counterLabel(state)

    /** Call once from Application.onCreate AFTER SessionLog.init (logs into the new session). */
    fun restoreAfterProcessStart(context: Context, session: String) {
        sessionId = session
        val store = context.getSharedPreferences("w0_p1", Context.MODE_PRIVATE)
        prefs = store
        val persisted = if (!store.getBoolean(KEY_ARMED, false)) null else P1TrialRecorder.Persisted(
            armed = true,
            variant = store.getString(KEY_VARIANT, "locked") ?: "locked",
            cursor = store.getString(KEY_CURSOR, "off") ?: "off",
            trials = store.getInt(KEY_TRIALS, 0),
            drops = store.getInt(KEY_DROPS, 0),
            session = store.getString(KEY_SESSION, "") ?: "",
        )
        val restored = P1TrialRecorder.restoreAfterProcessStart(persisted, P1DebugHook.nowMs())
        state = restored.state
        val drop = restored.restartDrop ?: return
        SessionLog.log(
            "P1_TRIAL",
            jsonObject(
                "trial" to drop.trial,
                "idleS" to null,
                "keyCode" to null,
                "source" to null,
                "deviceId" to null,
                "variant" to drop.variant,
                "cursor" to drop.cursor,
                "fullscreenBefore" to null,
                "fullscreenAfter" to false,
                "playingBefore" to null,
                "playingAfter" to false,
                "activityRecreated" to true,
                "customViewHidden" to null,
                "configChanged" to jsonObject(),
                "firstKeyReachedApp" to null,
                "firstKeyResult" to null,
                "drop" to true,
                "drops" to drop.drops,
                "dropReasons" to drop.dropReasons,
                "previousSession" to drop.previousSession,
            ),
        )
        persist()
    }

    fun arm(variant: String, cursorOn: Boolean) {
        val result = P1TrialRecorder.armOrResume(state, P1DebugHook.nowMs(), variant, cursorOn)
        state = result.state
        SessionLog.log(
            if (result.resumed) "P1_RESUMED" else "P1_ARMED",
            jsonObject(
                "variant" to state.variant,
                "cursor" to state.cursor,
                "trials" to state.trials,
                "drops" to state.drops,
            ),
        )
        persist()
        notifyUi()
    }

    /** Clean exit (last activity finished): a later cold start is NOT a process death. */
    fun disarm(reason: String) {
        if (!state.armed) return
        state = P1TrialRecorder.disarm(state)
        SessionLog.log(
            "P1_DISARMED",
            jsonObject("reason" to reason, "variant" to state.variant, "trials" to state.trials, "drops" to state.drops),
        )
        persist()
        notifyUi()
    }

    fun onActivityCreated() {
        state = P1TrialRecorder.onActivityCreated(state)
    }

    fun onFullscreenHidden() {
        state = P1TrialRecorder.onFullscreenHidden(state)
    }

    fun onConfigurationChanged(changed: Map<String, Pair<String, String>>) {
        state = P1TrialRecorder.onConfigurationChanged(state, changed)
    }

    fun onPassiveMediaState(playing: Boolean) {
        state = P1TrialRecorder.onPassiveMediaState(state, playing)
    }

    fun onKeyEvent(
        keyCode: Int,
        action: Int,
        repeat: Int,
        source: Int,
        deviceId: Int,
        variant: String,
        cursorOn: Boolean,
        fullscreen: Boolean,
    ): Boolean {
        val hadPending = state.pending != null
        val step = P1TrialRecorder.onKeyEvent(
            state = state,
            nowMs = P1DebugHook.nowMs(),
            keyCode = keyCode,
            action = action,
            repeat = repeat,
            source = source,
            deviceId = deviceId,
            variant = variant,
            cursorOn = cursorOn,
            fullscreen = fullscreen,
        )
        applyStep(step)
        return !hadPending && state.pending != null
    }

    fun onFullscreenRoute(keyCode: Int, actionJs: String?, drop: String?, fullscreen: Boolean) {
        applyStep(P1TrialRecorder.onFullscreenRoute(state, keyCode, actionJs, drop, fullscreen))
    }

    fun onFullscreenMedia(keyCode: Int, actionJs: String, found: Boolean?, error: String?, fullscreen: Boolean) {
        applyStep(P1TrialRecorder.onFullscreenMedia(state, keyCode, actionJs, found, error, fullscreen))
    }

    fun onUnhandledKeyRelease(keyCode: Int, fullscreen: Boolean) {
        applyStep(P1TrialRecorder.onUnhandledKeyRelease(state, keyCode, fullscreen))
    }

    fun completePending(fullscreen: Boolean) {
        applyStep(P1TrialRecorder.completePending(state, fullscreen))
    }

    private fun applyStep(step: P1TrialRecorder.Step) {
        state = step.state
        val rec = step.completed ?: return
        val cfgJson = jsonObject(
            rec.configChanged.map { (k, v) -> k to jsonObject("from" to v.from, "to" to v.to) },
        )
        SessionLog.log(
            "P1_TRIAL",
            jsonObject(
                "trial" to rec.trial,
                "idleS" to rec.idleS,
                "keyCode" to rec.keyCode,
                "source" to rec.source,
                "deviceId" to rec.deviceId,
                "variant" to rec.variant,
                "cursor" to rec.cursor,
                "fullscreenBefore" to rec.fullscreenBefore,
                "fullscreenAfter" to rec.fullscreenAfter,
                "playingBefore" to rec.playingBefore,
                "playingAfter" to rec.playingAfter,
                "activityRecreated" to rec.activityRecreated,
                "customViewHidden" to rec.customViewHidden,
                "configChanged" to cfgJson,
                "firstKeyReachedApp" to rec.firstKeyReachedApp,
                "firstKeyResult" to rec.firstKeyResult,
                "drop" to rec.drop,
                "drops" to rec.drops,
                "dropReasons" to rec.dropReasons,
            ),
        )
        persist()
        notifyUi()
    }

    private fun persist() {
        val store = prefs ?: return
        val p = P1TrialRecorder.toPersisted(state, sessionId)
        LogIo.execute {
            store.edit()
                .putBoolean(KEY_ARMED, p.armed)
                .putString(KEY_VARIANT, p.variant)
                .putString(KEY_CURSOR, p.cursor)
                .putInt(KEY_TRIALS, p.trials)
                .putInt(KEY_DROPS, p.drops)
                .putString(KEY_SESSION, p.session)
                .commit()
        }
    }

    private companion object {
        const val KEY_ARMED = "armed"
        const val KEY_VARIANT = "variant"
        const val KEY_CURSOR = "cursor"
        const val KEY_TRIALS = "trials"
        const val KEY_DROPS = "drops"
        const val KEY_SESSION = "session"
    }

    private fun notifyUi() {
        onCounterChanged?.invoke(state.armed, P1TrialRecorder.counterLabel(state))
    }
}
