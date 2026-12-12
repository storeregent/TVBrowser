package dev.tvbrowse.browser.core.engine

import dev.tvbrowse.browser.core.engine.testing.FakeEngine
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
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

        assertEquals(
            listOf(EngineCommand.LoadUrl("https://example.com/"), EngineCommand.GoBack, EngineCommand.Reload),
            fake.commands,
        )
    }

    @Test
    fun eventsReachCollectorsInOrder() = runTest {
        val engine = FakeEngine()
        val collected = async { engine.events.take(9).toList() }
        // Let the collector subscribe before the engine emits (virtual time, no sleep).
        yield()

        val sent = listOf(
            EngineEvent.PageStarted("https://example.com/", 0),
            EngineEvent.PageFinished("https://example.com/", 0),
            EngineEvent.HistoryChanged(canGoBack = true, currentUrl = "https://example.com/"),
            EngineEvent.RendererRecovered(count = 1, reloading = true),
            EngineEvent.RecoveryLimitReached,
            EngineEvent.EngineUnavailable(EngineUnavailableReason.WebViewTooOld),
            EngineEvent.NonWebSchemeBlocked,
            EngineEvent.SslErrorCancelled,
            EngineEvent.EngineUnavailable(EngineUnavailableReason.WebViewMissing),
        )
        sent.forEach { engine.emit(it) }

        assertEquals(sent, collected.await())
    }

    @Test
    fun navigationAndPermissionEventsPreserveTheirData() = runTest {
        val engine = FakeEngine()
        val events = listOf(
            EngineEvent.PageVisualCommit("https://example.com", 1),
            EngineEvent.NavigationError(2, NetworkFailure.Dns, "https://example.com"),
            EngineEvent.NavigationError(3),
            EngineEvent.SslFailure(4, "example.com", CertificateFailure.Expired),
            EngineEvent.NavigationCancelled(5),
            EngineEvent.ExternalNavigationRequested("tel:123"),
            EngineEvent.NoExternalApp,
            EngineEvent.LocationUnsupported("https://example.com"),
            EngineEvent.LocationUnsupported(null),
            EngineEvent.MediaPermissionUnsupported,
            EngineEvent.BackLandingReturnCancelled,
            EngineEvent.UnhandledUp,
            EngineEvent.UnhandledDirection(PageDirection.Right, navigationId = 1L, downTime = 123L),
            EngineEvent.SignInBlocked,
        )
        val collected = async { engine.events.take(events.size).toList() }
        yield()
        events.forEach { engine.emit(it) }
        assertEquals(events, collected.await())
        assertEquals("https://example.com", (events[7] as EngineEvent.LocationUnsupported).origin)
        assertEquals(NetworkFailure.Dns, (events[1] as EngineEvent.NavigationError).failure)
        assertEquals(CertificateFailure.Expired, (events[3] as EngineEvent.SslFailure).errorType)
    }
}
