package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.PageDirection
import dev.tvbrowse.browser.core.ui.PageFocusResult

internal enum class UnhandledDirectionAction { Hud, Query }

/** An unhandled UP is reserved for chrome, never for page fallback. */
internal fun unhandledDirectionAction(direction: PageDirection): UnhandledDirectionAction =
    if (direction == PageDirection.Up) UnhandledDirectionAction.Hud else UnhandledDirectionAction.Query

/** A missing callback (timeout) or invalid result never authorizes a fallback. */
internal fun shouldFallbackForFocus(unhandled: Boolean, result: PageFocusResult?): Boolean =
    unhandled && result == PageFocusResult.None
