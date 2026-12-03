package dev.tvbrowse.w0harness.p1

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.SystemClock
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.util.jsonObject

/**
 * Debug-only reducer clock hook for CI emulator testing of P1 >=120 s idle window.
 * Compiled ONLY in `debug` builds; `release` and `benchmark` compile the no-op stub.
 */
object P1DebugHook {

    private const val ACTION = "dev.tvbrowse.w0harness.DEBUG_P1_CLOCK"
    private const val PERMISSION = "android.permission.DUMP"

    @Volatile
    private var offsetMs: Long = 0L

    fun nowMs(): Long = SystemClock.elapsedRealtime() + offsetMs

    fun register(context: Context, onArmRequested: () -> Unit): Any {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.getBooleanExtra("reset", false)) {
                    offsetMs = 0L
                }
                if (intent.getBooleanExtra("arm", false)) {
                    onArmRequested()
                }
                val advance = intent.getLongExtra("advance_ms", 0L)
                    .takeIf { it != 0L }
                    ?: intent.getStringExtra("advance_ms")?.toLongOrNull()
                    ?: 0L
                if (advance != 0L) {
                    offsetMs += advance
                }
                SessionLog.log(
                    "P1_DEBUG_CLOCK",
                    jsonObject("offsetMs" to offsetMs, "advanceMs" to advance),
                )
            }
        }
        val filter = IntentFilter(ACTION)
        val flags = if (Build.VERSION.SDK_INT >= 33) Context.RECEIVER_EXPORTED else 0
        context.registerReceiver(receiver, filter, PERMISSION, null, flags)
        return receiver
    }

    fun unregister(context: Context, token: Any?) {
        val receiver = token as? BroadcastReceiver ?: return
        runCatching { context.unregisterReceiver(receiver) }
    }
}
