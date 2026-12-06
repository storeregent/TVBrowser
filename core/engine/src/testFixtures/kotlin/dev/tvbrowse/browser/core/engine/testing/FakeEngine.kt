package dev.tvbrowse.browser.core.engine.testing

import dev.tvbrowse.browser.core.engine.BrowserEngine
import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * Test double for [BrowserEngine]: records every command and lets a test emit engine events.
 * Lives in `testFixtures` only; the P-10 check proves it never reaches a `releaseLike` APK.
 */
class FakeEngine : BrowserEngine {
    private val recorded = mutableListOf<EngineCommand>()
    private val mutableEvents = MutableSharedFlow<EngineEvent>()

    /** Commands received so far, oldest first. */
    val commands: List<EngineCommand> get() = recorded.toList()

    override val events: Flow<EngineEvent> = mutableEvents

    override fun execute(command: EngineCommand) {
        recorded += command
    }

    /** Emits [event] to the current collectors; suspends until they have received it. */
    suspend fun emit(event: EngineEvent) {
        mutableEvents.emit(event)
    }
}
