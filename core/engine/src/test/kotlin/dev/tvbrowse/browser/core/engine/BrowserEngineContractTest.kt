package dev.tvbrowse.browser.core.engine

import dev.tvbrowse.browser.core.engine.testing.FakeEngine
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** The engine contract, exercised through [FakeEngine] (TECH_SPEC §3.3 rule 3). */
class BrowserEngineContractTest {
    @Test
    fun commandsArriveInOrder() {
        val fake = FakeEngine()
        val engine: BrowserEngine = fake

        engine.execute(EngineCommand.LoadUrl("https://example.com/"))
        engine.execute(EngineCommand.GoBack)
        engine.execute(EngineCommand.Reload)

        val commands = fake.commands
        assertEquals(3, commands.size)
        assertEquals("https://example.com/", (commands[0] as EngineCommand.LoadUrl).url)
        assertSame(EngineCommand.GoBack, commands[1])
        assertSame(EngineCommand.Reload, commands[2])
    }

    @Test
    fun eventsReachCollectorsInOrder() = runTest {
        val engine = FakeEngine()
        val received = mutableListOf<EngineEvent>()
        val collector = launch(UnconfinedTestDispatcher(testScheduler)) {
            engine.events.take(4).toList(received)
        }

        engine.emit(EngineEvent.PageStarted("https://example.com/"))
        engine.emit(EngineEvent.PageFinished("https://example.com/"))
        engine.emit(EngineEvent.HistoryChanged(canGoBack = true))
        engine.emit(EngineEvent.RendererGone)
        collector.join()

        assertEquals("https://example.com/", (received[0] as EngineEvent.PageStarted).url)
        assertEquals("https://example.com/", (received[1] as EngineEvent.PageFinished).url)
        assertEquals(true, (received[2] as EngineEvent.HistoryChanged).canGoBack)
        assertSame(EngineEvent.RendererGone, received[3])
    }
}
