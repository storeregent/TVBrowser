package dev.tvbrowse.probe

/*
 * Fail-first probe: this file compiles only with warnings, so allWarningsAsErrors must fail the build.
 * The call of a deprecated function is a DEPRECATION warning in every Kotlin compiler mode; the unused
 * variable is a second, independent warning.
 */
@Deprecated("Fail-first probe: calling this must produce a compiler warning")
fun deprecatedProbe(): Int = 1

fun kotlinWarningProbe(): Int {
    val unused = "unused"
    return deprecatedProbe()
}
