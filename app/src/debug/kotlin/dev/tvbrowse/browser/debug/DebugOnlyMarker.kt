package dev.tvbrowse.browser.debug

/**
 * Marker for the P-10 check: it exists only in the debug source set. CI proves that the dex check finds it
 * in the gmsDebug APK (fail-first proof) and that no class of this package is in a releaseLike APK.
 */
object DebugOnlyMarker {
    const val ID = "tvbrowse-debug-only"
}
