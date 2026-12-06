package dev.tvbrowse.browser.core.engine

/** Log levels, lowest first. */
enum class LogLevel { Debug, Info, Warn, Error }

/**
 * The one app logger (TECH_SPEC §5.4, P-7, brief M-7). [sensitive] carries URLs, page titles and search text:
 * only debug builds print those values. The Android implementation lives in a `logging` package of `:app`.
 */
interface Logger {
    fun log(
        level: LogLevel,
        tag: String,
        message: String,
        sensitive: Map<String, String> = emptyMap(),
        error: Throwable? = null,
    )
}

/**
 * Decides what a log line contains (P-7). In a release-like or release build ([releaseBuild] = true) it keeps
 * warnings and errors only, replaces every sensitive value with [REDACTED] and prints only the class of an
 * exception (its message may contain a URL). Debug builds print everything.
 */
class LogRedactor(private val releaseBuild: Boolean) {
    /** The text to print, or null when the line is dropped. */
    fun format(level: LogLevel, message: String, sensitive: Map<String, String>, error: Throwable?): String? {
        if (releaseBuild && level < LogLevel.Warn) return null
        val fields = sensitive.entries.joinToString(separator = "") { (key, value) ->
            " $key=" + if (releaseBuild) REDACTED else value
        }
        val failure = when {
            error == null -> ""
            releaseBuild -> " (${error.javaClass.name})"
            else -> "\n" + error.stackTraceToString()
        }
        return message + fields + failure
    }

    companion object {
        const val REDACTED = "<redacted>"
    }
}
