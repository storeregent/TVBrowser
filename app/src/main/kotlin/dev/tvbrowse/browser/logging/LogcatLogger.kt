package dev.tvbrowse.browser.logging

import android.util.Log
import dev.tvbrowse.browser.core.engine.LogLevel
import dev.tvbrowse.browser.core.engine.LogRedactor
import dev.tvbrowse.browser.core.engine.Logger

/**
 * The Android implementation of the one app [Logger] (TECH_SPEC §5.4). [redactor] decides what may be printed
 * (P-7); this class only writes the result to logcat. The source policy allows `android.util.Log` nowhere else.
 */
class LogcatLogger(private val redactor: LogRedactor) : Logger {
    override fun log(level: LogLevel, tag: String, message: String, sensitive: Map<String, String>, error: Throwable?) {
        val text = redactor.format(level, message, sensitive, error) ?: return
        Log.println(priorityOf(level), tag, text)
    }

    private fun priorityOf(level: LogLevel): Int = when (level) {
        LogLevel.Debug -> Log.DEBUG
        LogLevel.Info -> Log.INFO
        LogLevel.Warn -> Log.WARN
        LogLevel.Error -> Log.ERROR
    }
}
