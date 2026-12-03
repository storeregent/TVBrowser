package dev.tvbrowse.w0harness.p1

import android.content.Context
import android.os.SystemClock

/** No-op in benchmark builds: debug clock hook does not exist in benchmark APKs. */
object P1DebugHook {
    fun nowMs(): Long = SystemClock.elapsedRealtime()
    fun register(context: Context, onArmRequested: () -> Unit): Any? = null
    fun unregister(context: Context, token: Any?) = Unit
}
