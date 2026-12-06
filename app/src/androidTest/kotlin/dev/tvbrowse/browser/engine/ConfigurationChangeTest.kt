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
 * is out of W1.2 scope (FR-14). Each test reads the current value first and switches to a different one, so the
 * configuration really changes (a TV image that already runs in night mode would not change for "night yes").
 */
@RunWith(AndroidJUnit4::class)
class ConfigurationChangeTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)

    /** The command that puts back the device value a test changed; null until a test changed one. */
    private var restore: String? = null

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    /**
     * Puts back only what this test changed, to the value it had before. A skipped test (unsupported WebView,
     * API 26) changes nothing on the device (Lead review R-2 of #62: these resets used to run after every skipped
     * test and switched the whole emulator to light mode).
     */
    @After
    fun restoreDeviceSetting() {
        restore?.let(robot::shell)
    }

    private fun keepsWebViewAndPage(change: DeviceChange) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            robot.typeAddress(robot.pageUrl("a.html"))
            robot.waitForPageText(PAGE_A_TEXT)
            val loadId = robot.evaluate("window.loadId")
            val webViewId = robot.liveWebViewId()
            val activity = AtomicReference<MainActivity>()
            scenario.onActivity(activity::set)
            assertNotNull(webViewId)

            restore = change.restore
            robot.shell(change.apply)
            compose.waitForIdle()
            robot.waitForPageText(PAGE_A_TEXT)

            scenario.onActivity { assertSame("the Activity was recreated", activity.get(), it) }
            assertEquals("the WebView was recreated", webViewId, robot.liveWebViewId())
            assertEquals("the page loaded again", loadId, robot.evaluate("window.loadId"))
        }
    }

    @Test
    fun t7DensityChangeKeepsTheWebView() = keepsWebViewAndPage(DeviceChange.density(robot.shell("wm density")))

    @Test
    fun t7FontScaleChangeKeepsTheWebView() =
        keepsWebViewAndPage(DeviceChange.fontScale(robot.shell("settings get system font_scale")))

    @Test
    fun t7UiModeChangeKeepsTheWebView() = keepsWebViewAndPage(DeviceChange.nightMode(robot.shell("cmd uimode night")))

    @Test
    fun t7ScreenSizeChangeKeepsTheWebView() = keepsWebViewAndPage(DeviceChange.screenSize(robot.shell("wm size")))
}

/**
 * One device configuration change for T-7: [apply] switches to a value that differs from the current one (so
 * the configuration really changes), and [restore] puts back the value the device had before.
 */
internal data class DeviceChange(val apply: String, val restore: String) {
    companion object {
        private fun value(output: String, label: String): String? =
            Regex("$label: *(\\S+)").find(output)?.groupValues?.get(1)

        /** From `wm density`: "Physical density: 320" and maybe "Override density: 240". */
        fun density(output: String): DeviceChange {
            val override = value(output, "Override density")
            val current = override ?: checkNotNull(value(output, "Physical density")) { "wm density: '$output'" }
            val target = if (current == "200") "240" else "200"
            return DeviceChange("wm density $target", override?.let { "wm density $it" } ?: "wm density reset")
        }

        /** From `settings get system font_scale`: "null" when never set, else for example "1.0". */
        fun fontScale(output: String): DeviceChange {
            val current = output.trim()
            val target = if (current == "1.3") "1.15" else "1.3"
            val restore = if (current == "null" || current.isEmpty()) {
                "settings delete system font_scale"
            } else {
                "settings put system font_scale $current"
            }
            return DeviceChange("settings put system font_scale $target", restore)
        }

        /** From `cmd uimode night`: "Night mode: yes", "no" or "auto". TV images often start in night mode. */
        fun nightMode(output: String): DeviceChange {
            val current = checkNotNull(value(output, "Night mode")) { "cmd uimode night: '$output'" }
            val target = if (current == "yes") "no" else "yes"
            return DeviceChange("cmd uimode night $target", "cmd uimode night $current")
        }

        /** From `wm size`: "Physical size: 1920x1080" and maybe "Override size: 1280x720". */
        fun screenSize(output: String): DeviceChange {
            val override = value(output, "Override size")
            val current = override ?: checkNotNull(value(output, "Physical size")) { "wm size: '$output'" }
            val target = if (current == "1280x720") "1920x1080" else "1280x720"
            return DeviceChange("wm size $target", override?.let { "wm size $it" } ?: "wm size reset")
        }
    }
}
