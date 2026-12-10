package dev.tvbrowse.browser.feature.browser

import android.view.Choreographer

/** Choreographer adapter for the one-shot, main-thread cursor frame driver. */
internal class ChoreographerCursorScheduler : CursorFrameScheduler {
    private var registered: Pair<(Long) -> Unit, Choreographer.FrameCallback>? = null

    override fun post(callback: (Long) -> Unit) {
        check(registered == null) { "A cursor frame is already pending" }
        val frame = Choreographer.FrameCallback { time ->
            registered = null
            callback(time)
        }
        registered = callback to frame
        Choreographer.getInstance().postFrameCallback(frame)
    }

    override fun remove(callback: (Long) -> Unit) {
        val entry = registered ?: return
        if (entry.first === callback) {
            Choreographer.getInstance().removeFrameCallback(entry.second)
            registered = null
        }
    }
}
