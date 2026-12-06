package dev.tvbrowse.browser.engine

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

/**
 * T-7 (brief §4.6, TECH_SPEC §3.4 P-4): a configuration change the Activity handles keeps the same Activity, the
 * same WebView instance and the same page, with no new load. Only the changes a shell command can trigger on the
 * emulator are here: `density`, `fontScale`, `uiMode` (night mode) and `screenSize` (`wm size`, which also
 * changes `smallestScreenSize` and `screenLayout`). NOT TESTED: `keyboard`, `keyboardHidden` and `navigation`
 * (they need a hardware keyboard or remote to be plugged in), `locale` and `layoutDirection` (changing the
 * system locale needs CHANGE_CONFIGURATION, which the shell user cannot grant to the test). A fullscreen video
 * is out of W1.2 scope (FR-14).
 */
@RunWith(AndroidJUnit4::class)
class ConfigurationChangeTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @After
    fun restore() {
        RESETS.forEach(robot::shell)
    }

    private fun keepsWebViewAndPage(change: String) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(PAGE_A_TEXT)
            val loadId = robot.evaluate("window.loadId")
            val webViewId = robot.liveWebViewId()
            val activity = AtomicReference<MainActivity>()
            scenario.onActivity(activity::set)
            assertNotNull(webViewId)

            robot.shell(change)
            compose.waitForIdle()
            robot.waitForPageText(PAGE_A_TEXT)

            scenario.onActivity { assertSame("the Activity was recreated", activity.get(), it) }
            assertEquals("the WebView was recreated", webViewId, robot.liveWebViewId())
            assertEquals("the page loaded again", loadId, robot.evaluate("window.loadId"))
        }
    }

    @Test
    fun t7DensityChangeKeepsTheWebView() = keepsWebViewAndPage("wm density 200")

    @Test
    fun t7FontScaleChangeKeepsTheWebView() = keepsWebViewAndPage("settings put system font_scale 1.3")

    @Test
    fun t7UiModeChangeKeepsTheWebView() = keepsWebViewAndPage("cmd uimode night yes")

    @Test
    fun t7ScreenSizeChangeKeepsTheWebView() = keepsWebViewAndPage("wm size 1280x720")

    private companion object {
        val RESETS = listOf(
            "wm density reset",
            "settings put system font_scale 1.0",
            "cmd uimode night no",
            "wm size reset",
        )
    }
}
