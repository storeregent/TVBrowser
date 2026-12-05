package dev.tvbrowse.probe

/** Fail-first probe: the unused variable is a compiler warning, so allWarningsAsErrors must fail the build. */
fun kotlinWarningProbe(): Int {
    val unused = "unused"
    return 0
}
