package dev.tvbrowse.browser.engine

import android.os.ParcelFileDescriptor
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.debug.DebugHooks
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** T-24's app-side path. The runner supplies fresh data, a proxy, packet capture, and UID evidence. */
@FreshProcessFirstRun
@RunWith(AndroidJUnit4::class)
class P5ProbeTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Test
    fun idleOnWelcomeAndHomeWithoutConstructingWebView() {
        robot.assumeSupportedWebView()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val hooks = DebugHooks.from(instrumentation.targetContext).webViewTestHooks()
        val count = AtomicInteger(-1)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists("welcome") }
            robot.waitUntilFocused("welcome_engine_bing")
            instrumentation.runOnMainSync { count.set(hooks.constructionCount()) }
            assertEquals(0, count.get())
            idleForObservation()
            snapshot("welcome")
            repeat(6) { robot.pressKey("DPAD_DOWN") }
            robot.waitUntilFocused("welcome_continue")
            robot.pressKey("DPAD_CENTER")
            robot.waitForHome()
            instrumentation.runOnMainSync { count.set(hooks.constructionCount()) }
            assertEquals(0, count.get())
            idleForObservation()
            snapshot("home")
            instrumentation.runOnMainSync { count.set(hooks.constructionCount()) }
            assertEquals(0, count.get())
            // Only after Home was measured: this request runs in the instrumented app UID, not adb's shell UID.
            positiveControl()
        }
    }

    private fun positiveControl() {
        val dir = InstrumentationRegistry.getInstrumentation().targetContext.filesDir
        val response = try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(CONTROL_HOST, CONTROL_PORT), CONTROL_TIMEOUT_MS)
                socket.soTimeout = CONTROL_TIMEOUT_MS
                socket.getOutputStream().write(
                    "GET /p5-control HTTP/1.1\r\nHost: $CONTROL_HOST\r\nConnection: close\r\n\r\n".toByteArray(),
                )
                socket.getInputStream().bufferedReader().readLine().orEmpty()
            }
        } catch (error: IOException) {
            "request failed: ${error.javaClass.simpleName}: ${error.message}"
        }
        dir.resolve("p5-control-response.txt").writeText(response)
        // Failure to poll must leave missing evidence, so the host reports BLOCKED, not a zero-byte PASS.
        runCatching { snapshot("control") }
            .onFailure { dir.resolve("p5-control-error.txt").writeText(it.toString()) }
    }

    /** Force a shell-owned netstats poll, then retain its full UID history for the host-side delta parser. */
    private fun snapshot(phase: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val automation = instrumentation.uiAutomation
        fun command(value: String): String = ParcelFileDescriptor.AutoCloseInputStream(
            automation.executeShellCommand(value),
        ).use { it.readBytes().decodeToString() }
        val poll = command("dumpsys netstats --poll")
        check(poll.contains("Forced poll")) { "netstats did not acknowledge a forced poll: $poll" }
        val output = command("dumpsys netstats --full --uid")
        check(output.contains("UID stats:")) { "netstats UID history missing" }
        val dir = instrumentation.targetContext.filesDir
        dir.resolve("p5-$phase-netstats.txt").writeText(output)
        dir.resolve("p5-$phase-time.txt").writeText((System.currentTimeMillis() / 1000.0).toString())
    }

    /** The P5 protocol explicitly observes each idle state for 60 seconds. */
    private fun idleForObservation() {
        CountDownLatch(1).await(IDLE_SECONDS, TimeUnit.SECONDS)
    }

    private companion object {
        const val IDLE_SECONDS = 60L
        const val CONTROL_HOST = "203.0.113.10"
        const val CONTROL_PORT = 80
        const val CONTROL_TIMEOUT_MS = 10_000
    }
}
