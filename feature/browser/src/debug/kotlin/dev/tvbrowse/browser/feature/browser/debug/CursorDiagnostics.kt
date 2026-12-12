package dev.tvbrowse.browser.feature.browser.debug

/** Main-thread snapshot for instrumented failure diagnostics. */
data class CursorDiagnostics(
    val x: Double,
    val y: Double,
    val active: Boolean,
    val visible: Boolean,
    val pageMode: String,
    val held: Boolean,
)
