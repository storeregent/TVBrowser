package dev.tvbrowse.w0harness.util

/** Stable Android key values, pure mapping. One action per completed press. */
object FullscreenMediaKeys {
    enum class Action(val js: String) { TOGGLE("toggle"), PLAY("play"), PAUSE("pause"), REWIND("rewind"), FORWARD("forward") }
    fun action(key: Int): Action? = when (key) {
        23, 66, 160, 85 -> Action.TOGGLE
        126 -> Action.PLAY
        127 -> Action.PAUSE
        21, 89 -> Action.REWIND
        22, 90 -> Action.FORWARD
        else -> null
    }
}
