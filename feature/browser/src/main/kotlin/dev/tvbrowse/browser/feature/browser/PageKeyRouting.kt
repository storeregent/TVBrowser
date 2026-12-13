package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.PageInputMode

internal enum class PageKey { Direction, ShortOk, LongOk, Menu, Back }
internal enum class PageKeyOwner { Cursor, NativePage, Scroll, CursorRestore, Hud, Back }

/** Page-only key ownership; browser modals, chrome and IME are gated before this table. */
internal fun pageKeyOwner(mode: PageInputMode, key: PageKey): PageKeyOwner = when (key) {
    PageKey.LongOk, PageKey.Menu -> PageKeyOwner.Hud
    PageKey.Back -> PageKeyOwner.Back
    PageKey.Direction -> when (mode) {
        PageInputMode.Cursor -> PageKeyOwner.Cursor
        PageInputMode.Focus -> PageKeyOwner.NativePage
        PageInputMode.Scroll -> PageKeyOwner.Scroll
    }
    PageKey.ShortOk -> when (mode) {
        PageInputMode.Cursor -> PageKeyOwner.Cursor
        PageInputMode.Focus -> PageKeyOwner.NativePage
        PageInputMode.Scroll -> PageKeyOwner.CursorRestore
    }
}

/** Page key capture does not depend on a transient Android or Compose focus owner. */
fun pageKeysAllowed(onPage: Boolean, blocked: Boolean): Boolean = onPage && !blocked

/** Opening HUD additionally requires the page not to be fullscreen. */
fun pageHudKeysAllowed(onPage: Boolean, blocked: Boolean, fullscreen: Boolean): Boolean =
    pageKeysAllowed(onPage, blocked) && !fullscreen
