package dev.tvbrowse.browser.engine

import android.content.Intent
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * T-5 (brief §4.6, M-9, W0 L1): JavaScript timers run again after a Back exit and a relaunch from the launcher.
 * The relaunch uses the launcher intent, as the TV home screen does: Android 12+ brings back the stopped Activity
 * (the `onStart` → `resumeTimers()` path that W0 L1 broke); Android 8 creates a new one.
 */
@RunWith(AndroidJUnit4::class)
class TimerResumeTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @After
    fun finishRelaunchedActivity() {
        instrumentation.runOnMainSync {
            ActivityLifecycleMonitorRegistry.getInstance()
                .getActivitiesInStage(Stage.RESUMED)
                .forEach { it.finish() }
        }
    }

    private fun ticks(): Int = robot.evaluate("window.ticks || 0")?.toIntOrNull() ?: 0

    private fun relaunchFromLauncher() {
        val context = instrumentation.targetContext
        val intent = checkNotNull(context.packageManager.getLeanbackLaunchIntentForPackage(context.packageName)) {
            "no LEANBACK_LAUNCHER entry"
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    @Test
    fun t5TimerAdvancesAfterBackExitAndRelaunch() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.typeAddress(robot.pageUrl("timer.html"))
            compose.waitUntil(PAGE_TIMEOUT_MS) { ticks() > 0 }

            // Exit with Back: the page (the first page) → Home → the system takes the app off the screen.
            robot.pressKey("BACK")
            robot.waitForHome()
            robot.pressKey("BACK")
            compose.waitUntil(PAGE_TIMEOUT_MS) { !scenario.state.isAtLeast(Lifecycle.State.STARTED) }

            relaunchFromLauncher()
            robot.typeAddress(robot.pageUrl("timer.html"))
            compose.waitUntil(PAGE_TIMEOUT_MS) { ticks() > 0 }
            val before = ticks()
            compose.waitUntil(PAGE_TIMEOUT_MS) { ticks() >= before + MIN_TICKS }
        }
    }

    @Test
    fun timersResumeAfterHomeAndNewPageInTheSameActivity() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("timer.html"))
            compose.waitUntil(PAGE_TIMEOUT_MS) { ticks() > 0 }
            robot.shell("input keyevent --longpress DPAD_CENTER")
            robot.waitUntilFocused(BrowserTestTags.HUD_HOME)
            robot.pressKey("DPAD_CENTER")
            robot.waitForHome()
            robot.typeAddress(robot.pageUrl("timer.html"))
            compose.waitUntil(PAGE_TIMEOUT_MS) { ticks() > 0 }
            val before = ticks()
            compose.waitUntil(PAGE_TIMEOUT_MS) { ticks() >= before + MIN_TICKS }
        }
    }

    private companion object {
        /** The test page ticks every 100 ms; 5 more ticks prove that the timer runs, not only that it ran once. */
        const val MIN_TICKS = 5
    }
}
