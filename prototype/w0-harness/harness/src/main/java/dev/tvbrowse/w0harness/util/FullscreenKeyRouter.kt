package dev.tvbrowse.w0harness.util

/** Pure fullscreen-only reducer. Stage is deliberately NOT part of event identity. */
object FullscreenKeyRouter {
    data class Event(val key: Int, val action: Int, val repeat: Int, val downTime: Long,
        val time: Long, val source: Int, val deviceId: Int, val canceled: Boolean = false,
        val longPress: Boolean = false)
    data class Press(val downTime: Long, val long: Boolean = false)
    data class State(val presses: Map<Int, Press> = emptyMap(), val seen: List<Event> = emptyList())
    data class Result(val state: State, val handled: Boolean, val submit: FullscreenMediaKeys.Action? = null,
        val drop: String? = null, val heldMs: Long = 0, val record: Boolean = false, val duplicate: Boolean = false)
    fun reduce(state: State, event: Event, fullscreen: Boolean, controller: Boolean): Result {
        val action = FullscreenMediaKeys.action(event.key)
        if (!fullscreen || action == null) return Result(state, false)
        if (event in state.seen) return Result(state, true, duplicate = true)
        val next = state.copy(seen = (state.seen + event).takeLast(64))
        val press = state.presses[event.key]
        val held = (event.time - (press?.downTime ?: event.downTime)).coerceAtLeast(0)
        if (event.action == 0) {
            val p = if (event.repeat == 0) Press(event.downTime) else {
                val previous = press ?: return Result(next, true)
                previous.copy(long = previous.long || event.longPress || held >= 600)
            }
            return Result(next.copy(presses = next.presses + (event.key to p)), true)
        }
        if (event.action != 1) return Result(next, true)
        val drop = when {
            event.canceled -> "canceled"
            press == null || press.downTime != event.downTime -> "orphan_up"
            event.key in listOf(23,66,160) && (held >= 600 || press.long) -> "long_ok"
            !controller -> "no_controller"
            else -> null
        }
        return Result(next.copy(presses = next.presses - event.key), true,
            submit = if (drop == null) action else null, drop = drop, heldMs = held, record = true)
    }
}
