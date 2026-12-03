package dev.tvbrowse.w0harness.p1

import android.content.Context
import android.os.SystemClock

/** No-op in release builds: debug clock hook does not exist outside debug. */
object P1DebugHook {
    fun nowMs(): Long = SystemClock.elapsedRealtime()
    fun register(context: Context, onArmRequested: () -> Unit): Any? = null
    fun unregister(context: Context, token: Any?) = Unit
}
