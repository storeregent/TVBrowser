package dev.tvbrowse.browser.engine

import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.core.engine.CursorBounds
import dev.tvbrowse.browser.core.engine.CursorState
import dev.tvbrowse.browser.core.engine.PageInputMode
import dev.tvbrowse.browser.debug.ActivationDiagnostics
import dev.tvbrowse.browser.debug.BrowserInputDiagnostics
import dev.tvbrowse.browser.debug.DebugHooks
import dev.tvbrowse.browser.debug.HudDiagnostics
import dev.tvbrowse.browser.debug.KeyDiagnostics
import dev.tvbrowse.browser.debug.PageDiagnostics
import dev.tvbrowse.browser.feature.browser.BrowserViewModel
import dev.tvbrowse.browser.feature.browser.debug.CursorDiagnostics

/** Test-only access to our own unminified debug classes; never reflects on Android or WebView APIs. */
internal object CursorInputInspector {
    fun snapshot(activity: MainActivity, key: String, consumed: Boolean): BrowserInputDiagnostics {
        val input = (activity.field("inputController\$delegate") as Lazy<*>).value!!
        val cursor = (input.field("cursor\$delegate") as Lazy<*>).value!!
        val position = cursor.javaClass.getMethod("getPosition").invoke(cursor) as CursorState
        val details = CursorDiagnostics(
            x = position.x,
            y = position.y,
            active = cursor.javaClass.getMethod("getActive").invoke(cursor) as Boolean,
            visible = cursor.javaClass.getMethod("getVisible").invoke(cursor) as Boolean,
            pageMode = (input.field("pageMode") as PageInputMode).name,
            held = cursor.javaClass.getMethod("getHasHeldKeys").invoke(cursor) as Boolean,
            walls = runCatching {
                cursor.field("geometry")?.let { geometry ->
                    geometry.javaClass.getMethod("safeBounds").invoke(geometry) as CursorBounds
                }
            }.getOrNull(),
        )
        val state = ViewModelProvider(activity)[BrowserViewModel::class.java].state.value
        val observed = activity.engineSurface.pageState.value
        return BrowserInputDiagnostics(
            cursor = details,
            hud = HudDiagnostics(state.hudFocused, state.hudVisible, state.hudMenuOpen, state.loading),
            page = PageDiagnostics(activity.engineSurface.hasPageFocus(), activity.engineSurface.isFullscreen()),
            key = KeyDiagnostics(key, consumed),
            activation = ActivationDiagnostics(
                state.loading,
                state.hudFocused,
                state.signInDialog || state.externalTarget != null || state.recoveryLimitShown ||
                    state.pageError != null || state.pendingSearch != null,
                observed.focused,
                observed.fullscreen,
                input.javaClass.getMethod("getImeVisible").invoke(input) as Boolean,
            ),
            idle = DebugHooks.from(activity).diagnostics().cursorIdleTrace.copy(
                snapshotUptime = SystemClock.uptimeMillis(),
            ),
        )
    }

    private fun Any.field(name: String): Any? =
        javaClass.getDeclaredField(name).apply { isAccessible = true }.get(this)
}
