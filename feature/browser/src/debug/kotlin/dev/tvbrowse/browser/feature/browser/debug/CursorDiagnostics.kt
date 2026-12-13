package dev.tvbrowse.browser.feature.browser.debug

import dev.tvbrowse.browser.core.engine.CursorBounds

/** Main-thread snapshot for instrumented failure diagnostics. */
data class CursorDiagnostics(
    val x: Double,
    val y: Double,
    val active: Boolean,
    val visible: Boolean,
    val pageMode: String,
    val held: Boolean,
    val walls: CursorBounds? = null,
)
