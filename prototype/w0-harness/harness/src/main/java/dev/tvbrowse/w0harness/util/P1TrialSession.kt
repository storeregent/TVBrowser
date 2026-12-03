package dev.tvbrowse.w0harness.util

import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.p1.P1DebugHook

/**
 * Application-scoped passive observer wrapping [P1TrialRecorder] so armed state
 * and `activityRecreated` survive `BrowserActivityUnlocked` config-change recreation.
 */
class P1TrialSession {

    private var state = P1TrialRecorder.State()
    var onCounterChanged: ((armed: Boolean, label: String) -> Unit)? = null

    val isArmed: Boolean
        get() = state.armed

    val hasPendingTrial: Boolean
        get() = state.pending != null

    fun counterLabel(): String = P1TrialRecorder.counterLabel(state)

    fun arm(variant: String, cursorOn: Boolean) {
        val normalizedVariant = if (variant == "unlocked") "unlocked" else "locked"
        val cursorLabel = if (cursorOn) "on" else "off"
        state = P1TrialRecorder.arm(P1DebugHook.nowMs())
        SessionLog.log(
            "P1_ARMED",
            jsonObject(
                "variant" to normalizedVariant,
                "cursor" to cursorLabel,
            ),
        )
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
        notifyUi()
    }

    private fun notifyUi() {
        onCounterChanged?.invoke(state.armed, P1TrialRecorder.counterLabel(state))
    }
}
