package dev.tvbrowse.browser.feature.browser

/** The action the input owner should take after an OK key event or deadline. */
enum class OkPressResult {
    /** Do not forward the event, but leave the pending press intact. */
    Consume,

    /** Replay one native down/up pair to the page. */
    Replay,

    /** Reveal the HUD menu; the page must not see the press. */
    OpenMenu,

    /** No pending press needs an action. */
    Ignore,
}

/**
 * Classifies one held OK key using caller-provided monotonic milliseconds. Repeated downs never change the
 * deadline. The caller schedules [timeout] at the system long-press deadline and calls [cancel] if focus is lost.
 */
class OkPressClassifier(private val timeoutMillis: Long) {
    private var startedAt: Long? = null
    private var menuOpened = false

    init {
        require(timeoutMillis > 0)
    }

    fun down(nowMillis: Long): OkPressResult {
        if (startedAt == null) {
            startedAt = nowMillis
            menuOpened = false
        }
        return OkPressResult.Consume
    }

    fun timeout(nowMillis: Long): OkPressResult {
        val start = startedAt ?: return OkPressResult.Ignore
        return if (!menuOpened && nowMillis - start >= timeoutMillis) {
            menuOpened = true
            OkPressResult.OpenMenu
        } else {
            OkPressResult.Ignore
        }
    }

    fun up(nowMillis: Long): OkPressResult {
        val start = startedAt ?: return OkPressResult.Ignore
        val result = when {
            menuOpened -> OkPressResult.Consume
            nowMillis - start >= timeoutMillis -> OkPressResult.OpenMenu
            else -> OkPressResult.Replay
        }
        cancel()
        return result
    }

    fun cancel() {
        startedAt = null
        menuOpened = false
    }
}
