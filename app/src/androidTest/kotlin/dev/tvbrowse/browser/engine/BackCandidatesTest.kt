package dev.tvbrowse.browser.engine

import android.os.Bundle
import android.os.SystemClock
import androidx.core.net.toUri
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.core.engine.GuardReason
import dev.tvbrowse.browser.engine.webview.NavigationEventKind
import dev.tvbrowse.browser.engine.webview.debug.TestHistorySnapshot
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URL

private const val MAX_BACK_PRESSES = 8
private const val QUIET_PERIOD_MS = 1_000L
private const val HTTP_TIMEOUT_MS = 2_000

/** I-1 investigation only: report observations, not a guessed pass/fail navigation policy. */
@RunWith(AndroidJUnit4::class)
class BackCandidatesTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun pushStateOnLoadAndTimer() = observe("pushState") {
        robot.clearNavigationTrace()
        try {
            robot.typeAddress(robot.pageUrl("i1-push.html"))
            robot.waitForPageText("Timer history entry added")
            val history = checkNotNull(robot.historySnapshot()) { "no history snapshot" }
            val expectedRoot = robot.pageUrl("i1-push.html")
            val entries = history.entryUrls
            val paths = entries.joinToString { entry ->
                val uri = entry.toUri()
                "${uri.path}${uri.query?.let { "?$it" }.orEmpty()}"
            }
            reportObservation("pushStateHistory", "size=${history.historySize}, index=${history.currentIndex}, $paths")
            check(entries.isNotEmpty() && entries.first().substringBefore('?').substringBefore('#') == expectedRoot) {
                "first history entry is not the root document: $entries"
            }
            check(entries.any { it.toUri().getQueryParameter("step") == "timer" }) {
                "timer history entry is missing: $entries"
            }
            val walk = walkBack()
            check(walk.startsWith("reached Home after 1 Back presses")) { walk }
            "$walk; root=${entries.first().toUri().path}, timer=present, historySize=${history.historySize}"
        } finally {
            reportTrace("pushStateSignals")
        }
    }

    @Test
    fun scriptHrefRedirectOnReturn() = observe("href") {
        openLink("href")
        robot.waitForPageText("I-1 redirect destination")
        waitForLoadingPanelToEnd()
        robot.clearNavigationTrace()
        try {
            walkBack()
        } finally {
            reportTrace("hrefSignals")
        }
    }

    @Test
    fun delayedHrefAfterTransientActivation() = observe("hrefDelayed") {
        openLink("delayed")
        robot.waitForPageText("I-1 redirect destination")
        val initial = robot.evaluate("sessionStorage.getItem('i1-delayed-on-load')")
        val before = robot.evaluate("sessionStorage.getItem('i1-delayed-before-redirect')")
        check(before == "\"false\"") { "delayed redirect activation is not confirmed inactive: $before" }
        "${walkBack()}; activation on load=$initial, before redirect=$before"
    }

    /** Fail-first I-1 rule: the href Back walk must move visibly on every press and reach Home. */
    @Test
    fun hrefBackAlwaysMovesAndReachesHome() {
        var result = "NOT TESTED (setup or observation did not finish)"
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                openLink("href")
                robot.waitForPageText("I-1 redirect destination")
                robot.clearNavigationTrace()
                result = visibleHrefWalk()
                assertBackKeyUpDoesNotDisarm()
                assertTrue(result, result.startsWith("PASS "))
            }
        } finally {
            val status = Bundle().apply { putString("i1_result", "hrefAssertion: $result") }
            InstrumentationRegistry.getInstrumentation().sendStatus(0, status)
        }
    }

    /** The Back key-up follows the arm and must not be treated as fresh input. */
    private fun assertBackKeyUpDoesNotDisarm() {
        val trace = robot.navigationTrace()
        val armed = trace.indexOfFirst { it.kind == NavigationEventKind.GuardArmed }
        val cancelled = trace.indexOfFirst { it.kind == NavigationEventKind.Cancelled }
        assertTrue("guard did not arm and cancel: ${robot.describeNavigationTrace()}", armed >= 0 && cancelled > armed)
        val between = trace.subList(armed + 1, cancelled)
        assertTrue(
            "Back key-up or other input disarmed guard: ${robot.describeNavigationTrace()}",
            between.none { it.kind == NavigationEventKind.GuardDisarmed && it.reason == GuardReason.Input },
        )
    }

    private fun visibleHrefWalk(): String {
        val trace = mutableListOf("start=${currentState()}")
        var presses = 0
        var violation: String? = null
        while (presses < MAX_BACK_PRESSES && !robot.exists(BrowserTestTags.ADDRESS_FIELD)) {
            val previousUrl = robot.historySnapshot()?.url
            val previousText = robot.evaluate(BrowserRobot.BODY_TEXT)
            robot.pressKey("BACK")
            presses++
            waitForSettledState()
            trace.add("$presses=${currentState()}")
            if (!robot.exists(BrowserTestTags.ADDRESS_FIELD)) {
                val currentUrl = robot.historySnapshot()?.url
                val currentText = robot.evaluate(BrowserRobot.BODY_TEXT)
                if (previousUrl == currentUrl && previousText == currentText) {
                    violation = "no visible change after Back press $presses"
                    break
                }
            }
        }
        val home = robot.exists(BrowserTestTags.ADDRESS_FIELD)
        return when {
            violation != null -> "FAIL $violation"
            home -> "PASS reached Home after $presses Back presses"
            else -> "FAIL Home not reached in $presses Back presses"
        } + "; ${trace.joinToString("; ")}"
    }

    @Test
    fun scriptReplaceRedirectOnReturn() = observe("replace") {
        openLink("replace")
        robot.waitForPageText("I-1 redirect destination")
        walkBack()
    }

    @Test
    fun serverRedirectChain() = observe("server302") {
        openLink("server")
        robot.waitForPageText("I-1 redirect destination")
        waitForLoadingPanelToEnd()
        "${walkBack()}; 302 loading panel ended"
    }

    @Test
    fun backWhileNavigationIsPending() = observe("pending") {
        serverGet("i1-reset")
        try {
            openLink("pending")
            compose.waitUntil(PAGE_TIMEOUT_MS) { serverGet("i1-pending-state") == "pending" }
            // The server has not returned a response and the WebView reports an incomplete load.
            compose.waitUntil(PAGE_TIMEOUT_MS) { (robot.historySnapshot()?.progress ?: 100) < 100 }
            val initial = describe(robot.historySnapshot())
            robot.pressKey("BACK")
            serverGet("i1-release")
            waitForSettledState()
            walkBack(initialPresses = 1, initialTrace = listOf("start=$initial", "1=${currentState()}"))
        } finally {
            serverGet("i1-release")
        }
    }

    /** Observe a real user-started navigation back to the page just left, not an automatic redirect. */
    @Test
    fun userForwardAfterBackRemainsOnTheChosenPage() {
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                robot.typeAddress(robot.pageUrl("i1-user-start.html"))
                robot.waitForPageText("I-1 user start")
                openFocusedLink()
                robot.waitForPageText("I-1 user intermediate")
                openFocusedLink()
                robot.waitForPageText("I-1 redirect destination")
                robot.clearNavigationTrace()
                robot.pressKey("BACK")
                robot.waitForPageText("I-1 user intermediate")
                openFocusedLink()
                robot.waitForPageText("I-1 redirect destination")
                waitForSettledState()
                assertTrue(
                    "user navigation was undone: ${currentState()}",
                    robot.historySnapshot()?.url?.endsWith("i1-final.html?via=user") == true,
                )
            }
        } finally {
            reportTrace("userSignals")
        }
    }

    /** A remote click may trigger a delayed page navigation after transient activation has expired. */
    @Test
    fun delayedUserForwardAfterBackRemainsOnTheChosenPage() {
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                robot.typeAddress(robot.pageUrl("i1-user-delayed-start.html"))
                robot.waitForPageText("I-1 delayed user start")
                openFocusedLink()
                robot.waitForPageText("I-1 delayed user intermediate")
                openFocusedLink()
                robot.waitForPageText("I-1 redirect destination")
                robot.clearNavigationTrace()
                robot.pressKey("BACK")
                robot.waitForPageText("I-1 delayed user intermediate")
                openFocusedLink()
                robot.waitForPageText("I-1 redirect destination")
                waitForSettledState()
                assertTrue(
                    "user navigation was undone: ${currentState()}",
                    robot.historySnapshot()?.url?.endsWith("i1-final.html?via=user-delayed") == true,
                )
                assertDelayedInputDisarmedGuard()
                val activation = robot.evaluate("sessionStorage.getItem('i1-user-delayed-before-redirect')")
                assertTrue("transient activation not confirmed inactive: $activation", activation == "\"false\"")
            }
        } finally {
            reportTrace("userDelayedSignals")
        }
    }

    private fun assertDelayedInputDisarmedGuard() {
        val trace = robot.navigationTrace()
        val armed = trace.indexOfFirst { it.kind == NavigationEventKind.GuardArmed }
        val input = trace.indexOfFirst {
            it.kind == NavigationEventKind.GuardDisarmed && it.reason == GuardReason.Input
        }
        val request = trace.indexOfFirst { it.kind == NavigationEventKind.Request }
        assertTrue(
            "user input did not disarm before delayed request: ${robot.describeNavigationTrace()}",
            armed >= 0 && input > armed && request > input,
        )
    }

    private fun openFocusedLink() {
        robot.moveCursorToElementWithDpad("to-next")
        robot.pressKey("DPAD_CENTER")
    }

    private fun reportTrace(name: String) {
        reportObservation(name, robot.describeNavigationTrace().ifEmpty { "no callbacks observed" })
    }

    private fun reportObservation(name: String, value: String) {
        val status = Bundle().apply { putString("i1_result", "$name: $value") }
        InstrumentationRegistry.getInstrumentation().sendStatus(0, status)
    }

    private fun observe(name: String, block: () -> String) {
        var result = "NOT TESTED (setup or observation did not finish)"
        try {
            ActivityScenario.launch(MainActivity::class.java).use { result = block() }
        } finally {
            val status = Bundle().apply { putString("i1_result", "$name: $result") }
            InstrumentationRegistry.getInstrumentation().sendStatus(0, status)
        }
    }

    private fun openLink(kind: String) {
        robot.typeAddress(robot.pageUrl("i1-start-$kind.html"))
        robot.waitForPageText("I-1 $kind start")
        robot.moveCursorToElementWithDpad("to-next")
        robot.pressKey("DPAD_CENTER")
    }

    private fun walkBack(initialPresses: Int = 0, initialTrace: List<String> = emptyList()): String {
        val trace = initialTrace.toMutableList()
        if (trace.isEmpty()) trace.add("start=${currentState()}")
        var presses = initialPresses
        while (presses < MAX_BACK_PRESSES && !robot.exists(BrowserTestTags.ADDRESS_FIELD)) {
            robot.pressKey("BACK")
            presses++
            waitForSettledState()
            trace.add("$presses=${currentState()}")
        }
        val outcome = if (robot.exists(BrowserTestTags.ADDRESS_FIELD)) {
            "reached Home after $presses Back presses"
        } else {
            "Home not reached in $presses Back presses"
        }
        return "$outcome; ${trace.joinToString("; ")}"
    }

    /** Wait for a stable observed history and completed progress, not a fixed sleep. */
    private fun waitForSettledState() {
        var previous: TestHistorySnapshot? = null
        var stableSince = SystemClock.elapsedRealtime()
        compose.waitUntil(PAGE_TIMEOUT_MS) {
            if (robot.exists(BrowserTestTags.ADDRESS_FIELD)) {
                true
            } else {
                val current = robot.historySnapshot()
                val now = SystemClock.elapsedRealtime()
                if (current != previous) {
                    previous = current
                    stableSince = now
                }
                current != null && current.progress == 100 && now - stableSince >= QUIET_PERIOD_MS
            }
        }
        if (!robot.exists(BrowserTestTags.ADDRESS_FIELD)) waitForLoadingPanelToEnd()
    }

    /** A finished page or Back restore must not remain hidden by the loading overlay. */
    private fun waitForLoadingPanelToEnd() {
        compose.waitUntil(PAGE_TIMEOUT_MS) { !robot.exists(BrowserTestTags.LOADING_PANEL) }
    }

    private fun currentState(): String = if (robot.exists(BrowserTestTags.ADDRESS_FIELD)) {
        "Home"
    } else {
        "${describe(robot.historySnapshot())},loading=${robot.exists(BrowserTestTags.LOADING_PANEL)}"
    }

    private fun describe(snapshot: TestHistorySnapshot?): String {
        if (snapshot == null) return "no WebView"
        val uri = snapshot.url?.toUri()
        val path = uri?.path ?: "?"
        val query = uri?.query?.let { "?$it" }.orEmpty()
        return "$path$query [${snapshot.currentIndex + 1}/${snapshot.historySize},back=${snapshot.canGoBack}]"
    }

    /** The CI fixture control endpoint, never an app or page request. */
    private fun serverGet(path: String): String {
        val connection = URL(robot.pageUrl(path)).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = HTTP_TIMEOUT_MS
            connection.readTimeout = HTTP_TIMEOUT_MS
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
