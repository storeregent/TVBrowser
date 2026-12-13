package dev.tvbrowse.browser.feature.browser

import dev.tvbrowse.browser.core.engine.EngineCommand
import dev.tvbrowse.browser.core.engine.EngineEvent
import dev.tvbrowse.browser.core.engine.EngineUnavailableReason
import dev.tvbrowse.browser.core.engine.PageDirection
import dev.tvbrowse.browser.core.engine.RefusalReason
import dev.tvbrowse.browser.core.engine.UrlDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrowserReducerTest {
    private val home = BrowserReducer.initialState(openTabs = 1)

    private fun UiState.after(vararg intents: BrowserIntent): UiState =
        intents.fold(this) { state, intent -> BrowserReducer.reduce(state, intent).state }

    private fun engine(event: EngineEvent) = BrowserIntent.Engine(event)

    private fun open(url: String) = BrowserIntent.SubmitAddress(UrlDecision.Allowed(url))

    @Test
    fun unhandledUpOpensHudButOtherDirectionsAndOldPagesDoNot() {
        val page = home.copy(screen = Screen.Page, navigationId = 7L)
        val up = page.after(engine(EngineEvent.UnhandledDirection(PageDirection.Up, 7L, 10L)))
        assertTrue(up.hudVisible)
        assertTrue(up.hudFocused)
        val loading = page.copy(loading = true)
        assertTrue(loading.after(engine(EngineEvent.UnhandledDirection(PageDirection.Up, 7L, 10L))).hudFocused)
        val modal = page.copy(signInDialog = true)
        assertEquals(modal, modal.after(engine(EngineEvent.UnhandledDirection(PageDirection.Up, 7L, 10L))))
        assertEquals(page, page.after(engine(EngineEvent.UnhandledDirection(PageDirection.Down, 7L, 10L))))
        assertEquals(page, page.after(engine(EngineEvent.UnhandledDirection(PageDirection.Up, 6L, 10L))))
    }

    @Test
    fun initialStateIsHomeWithOneTab() {
        assertEquals(UiState(screen = Screen.Home, openTabs = 1), home)
        assertEquals(BackDecision.SystemFinishes, BrowserReducer.backDecision(home))
    }

    @Test
    fun anAllowedAddressOpensThePageAndLoadsIt() {
        val reduction = BrowserReducer.reduce(home, open("https://example.com"))

        assertEquals(Screen.Page, reduction.state.screen)
        assertEquals(EngineCommand.LoadUrl("https://example.com", newRoot = true), reduction.command)
        assertEquals(BackDecision.AppHandles, BrowserReducer.backDecision(reduction.state))
    }

    @Test
    fun aRefusedAddressStaysOnHomeWithTheReason() {
        val refused = BrowserIntent.SubmitAddress(UrlDecision.Refused(RefusalReason.NeedsAddress))

        val reduction = BrowserReducer.reduce(home, refused)

        assertEquals(Screen.Home, reduction.state.screen)
        assertEquals(UserMessage.Refused(RefusalReason.NeedsAddress), reduction.state.message)
        assertNull(reduction.command)
    }

    @Test
    fun homePageBackWalksTheHistoryThenShowsHome() {
        val pageB = home.after(
            open("https://a.example/"),
            engine(EngineEvent.HistoryChanged(canGoBack = false, currentUrl = "https://a.example/")),
            engine(EngineEvent.HistoryChanged(canGoBack = true, currentUrl = "https://a.example/b")),
        )

        // §3.5 case 1: the engine goes back; the state waits for the engine's HistoryChanged.
        val backOnB = BrowserReducer.reduce(pageB, BrowserIntent.Back)
        assertEquals(EngineCommand.GoBack, backOnB.command)
        assertEquals(Screen.Page, backOnB.state.screen)

        // §3.5 case 2: on the first page Back shows Home; on Home the system finishes the Activity.
        val pageA = backOnB.state.after(engine(EngineEvent.HistoryChanged(false, "https://a.example/")))
        val backOnA = BrowserReducer.reduce(pageA, BrowserIntent.Back)
        assertEquals(EngineCommand.StopForHome, backOnA.command)
        assertEquals(Screen.Home, backOnA.state.screen)
        assertEquals(BackDecision.SystemFinishes, BrowserReducer.backDecision(backOnA.state))
    }

    @Test
    fun backOnHomeKeepsHome() {
        assertEquals(Reduction(home), BrowserReducer.reduce(home, BrowserIntent.Back))
    }

    @Test
    fun aRecoveryReloadsThePageAsTheFirstPage() {
        val page = home.after(
            open("https://a.example/"),
            engine(EngineEvent.HistoryChanged(canGoBack = true, currentUrl = "https://a.example/b")),
        )

        val recovered = page.after(engine(EngineEvent.RendererRecovered(count = 1, reloading = true)))

        // §3.5 case 4: the page reloads by itself and is now the first page, so Back shows Home.
        assertEquals(Screen.Page, recovered.screen)
        assertFalse(recovered.canGoBack)
        assertEquals(Screen.Home, recovered.after(BrowserIntent.Back).screen)
    }

    @Test
    fun aRecoveryWithoutARealPageShowsHome() {
        val page = home.after(open("https://a.example/"))

        assertEquals(Screen.Home, page.after(engine(EngineEvent.RendererRecovered(1, reloading = false))).screen)
    }

    @Test
    fun theRecoveryLimitMessageIsDismissedByOkOrBack() {
        val limit = home.after(open("https://a.example/"), engine(EngineEvent.RecoveryLimitReached))

        assertTrue(limit.recoveryLimitShown)
        assertEquals(BackDecision.AppHandles, BrowserReducer.backDecision(limit))
        val dismissedByOk = limit.after(BrowserIntent.DismissRecoveryLimit)
        val dismissedByBack = limit.after(BrowserIntent.Back)
        listOf(dismissedByOk, dismissedByBack).forEach { state ->
            assertFalse(state.recoveryLimitShown)
            assertEquals(Screen.Home, state.screen)
            assertEquals(BackDecision.SystemFinishes, BrowserReducer.backDecision(state))
        }
    }

    @Test
    fun anUnavailableWebViewShowsItsMessageOnHome() {
        fun unavailable(reason: EngineUnavailableReason) =
            home.after(open("https://a.example/"), engine(EngineEvent.EngineUnavailable(reason)))

        val missing = unavailable(EngineUnavailableReason.WebViewMissing)
        val tooOld = unavailable(EngineUnavailableReason.WebViewTooOld)

        assertEquals(Screen.Home to UserMessage.WebViewMissing, missing.screen to missing.message)
        assertEquals(Screen.Home to UserMessage.WebViewTooOld, tooOld.screen to tooOld.message)
    }

    @Test
    fun pageMessagesShowAndANewPageLoadClearsThem() {
        val page = home.after(open("https://a.example/"))

        val blocked = page.after(engine(EngineEvent.NonWebSchemeBlocked))
        val sslError = page.after(engine(EngineEvent.SslErrorCancelled))

        assertEquals(UserMessage.NonWebSchemeBlocked, blocked.message)
        assertEquals(UserMessage.SslError, sslError.message)
        assertNull(blocked.after(engine(EngineEvent.PageStarted("https://a.example/next", 0))).message)
    }

    @Test
    fun notSecureOnlyOnHttpPages() {
        val http = home.after(
            open("http://plain.example/"),
            engine(EngineEvent.PageFinished("http://plain.example/", 0)),
        )
        val https = home.after(open("https://a.example/"))

        assertTrue(http.notSecure)
        assertFalse(https.notSecure)
        assertFalse(http.after(BrowserIntent.Back).notSecure)
    }
}
