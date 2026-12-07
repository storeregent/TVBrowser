package dev.tvbrowse.browser.engine

import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.webview.debug.TestHistorySnapshot
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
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
        robot.typeAddress(robot.pageUrl("i1-push.html"))
        robot.waitForPageText("Timer history entry added")
        check(robot.historySnapshot()?.historySize?.let { it >= 3 } == true) {
            "pushState fixture did not add both entries"
        }
        walkBack()
    }

    @Test
    fun scriptHrefRedirectOnReturn() = observe("href") {
        openLink("href")
        robot.waitForPageText("I-1 redirect destination")
        walkBack()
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
        walkBack()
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
        robot.focusPageElementWithDpad("to-next")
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
    }

    private fun currentState(): String = if (robot.exists(BrowserTestTags.ADDRESS_FIELD)) {
        "Home"
    } else {
        describe(robot.historySnapshot())
    }

    private fun describe(snapshot: TestHistorySnapshot?): String {
        if (snapshot == null) return "no WebView"
        val uri = snapshot.url?.let(Uri::parse)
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
