package dev.tvbrowse.browser.engine.webview

import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.LogLevel
import dev.tvbrowse.browser.core.engine.Logger
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The engine's event stream. Every producer (WebView callbacks, [WebViewProcessOwner]) runs on the main
 * thread, so events keep their order. Events are values, never shared mutable state (M-4).
 */
@Singleton
class EngineEventBus @Inject constructor(private val logger: Logger) {
    private val mutableEvents = MutableSharedFlow<EngineEvent>(extraBufferCapacity = BUFFER)

    val events: SharedFlow<EngineEvent> = mutableEvents.asSharedFlow()

    fun emit(event: EngineEvent) {
        if (!mutableEvents.tryEmit(event)) {
            logger.log(LogLevel.Warn, TAG, "Engine event dropped: the collectors are $BUFFER events behind")
        }
    }

    private companion object {
        const val TAG = "EngineEventBus"
        const val BUFFER = 64
    }
}
