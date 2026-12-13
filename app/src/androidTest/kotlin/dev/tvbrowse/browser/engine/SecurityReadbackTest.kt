package dev.tvbrowse.browser.engine

import android.security.NetworkSecurityPolicy
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.core.engine.desktopUserAgent
import dev.tvbrowse.browser.debug.DebugHooks
import dev.tvbrowse.browser.engine.BrowserRobot.Companion.PAGE_A_TEXT
import dev.tvbrowse.browser.engine.webview.debug.DesktopSettingsReadback
import dev.tvbrowse.browser.engine.webview.debug.SecurityReadback
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

/**
 * T-6 (brief §4.4, M-2): every TECH_SPEC §5.1 value that has a getter, read back from a real WebView that
 * `WebViewFactory` created, plus the cleartext row (P-6). Geolocation and web-contents debugging have no getter
 * and are covered by `SecurityDefaultsTest` on the JVM.
 */
@RunWith(AndroidJUnit4::class)
class SecurityReadbackTest {
    @get:Rule
    val compose = engineComposeRule()

    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun t6FactoryAppliesEverySecurityDefault() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val hooks = DebugHooks.from(instrumentation.targetContext)
        val defaults = hooks.securityDefaults()
        val readback = AtomicReference<SecurityReadback>()

        instrumentation.runOnMainSync {
            readback.set(hooks.webViewTestHooks().readBackSecuritySettings(instrumentation.targetContext))
        }

        val expected = SecurityReadback(
            javaScriptEnabled = defaults.javaScriptEnabled,
            domStorageEnabled = defaults.domStorageEnabled,
            allowFileAccess = defaults.allowFileAccess,
            allowContentAccess = defaults.allowContentAccess,
            allowFileAccessFromFileUrls = defaults.allowFileAccessFromFileUrls,
            allowUniversalAccessFromFileUrls = defaults.allowUniversalAccessFromFileUrls,
            mixedContentNeverAllow = true,
            javaScriptCanOpenWindowsAutomatically = defaults.javaScriptCanOpenWindowsAutomatically,
            supportMultipleWindows = defaults.supportMultipleWindows,
            mediaPlaybackRequiresUserGesture = defaults.mediaPlaybackRequiresUserGesture,
            safeBrowsingEnabled = defaults.safeBrowsingEnabled,
            acceptThirdPartyCookies = defaults.acceptThirdPartyCookies,
        )
        assertEquals(expected, readback.get())
    }

    @Test
    fun domStorageWorksAndSurvivesReloadInSameSession() {
        ActivityScenario.launch(MainActivity::class.java).use {
            robot.typeAddress(robot.pageUrl("dom-storage.html"))
            robot.waitForPageText("DOM storage test")
            val written = robot.evaluate(
                "localStorage.setItem('d5','local-value');sessionStorage.setItem('d5','session-value');" +
                    "localStorage.getItem('d5')+':'+sessionStorage.getItem('d5')",
            )
            assertEquals("\"local-value:session-value\"", written)
            robot.evaluate("location.reload()")
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                robot.evaluate("performance.getEntriesByType('navigation')[0].type") == "\"reload\""
            }
            val restored = robot.evaluate("localStorage.getItem('d5')+':'+sessionStorage.getItem('d5')")
            assertEquals("\"local-value:session-value\"", restored)
            robot.evaluate("localStorage.removeItem('d5');sessionStorage.removeItem('d5')")
        }
    }

    @Test
    fun factoryUsesInstalledChromeVersionAndKeepsDeviceViewportDefaults() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val readback = AtomicReference<DesktopSettingsReadback>()
        instrumentation.runOnMainSync {
            val hooks = DebugHooks.from(instrumentation.targetContext).webViewTestHooks()
            readback.set(hooks.readDesktopSettings(instrumentation.targetContext))
        }
        val settings = readback.get()
        assertEquals(desktopUserAgent(settings.defaultUserAgent), settings.appliedUserAgent)
        assertTrue(settings.appliedUserAgent.contains("X11; Linux x86_64"))
        assertFalse(settings.wideViewport)
        assertFalse(settings.overviewMode)
        assertEquals(100, settings.textZoom)
    }

    @Test
    fun t6CleartextIsPermittedAndAnHttpPageShowsNotSecure() {
        assertTrue(NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted)
        ActivityScenario.launch(MainActivity::class.java).use {
            val url = robot.pageUrl("a.html")
            assertTrue("the test page server must serve http://", url.startsWith("http://"))

            robot.typeAddress(url)

            robot.waitForPageText(PAGE_A_TEXT)
            if (!robot.exists(BrowserTestTags.NOT_SECURE)) {
                robot.shell("input keyevent --longpress DPAD_CENTER")
                compose.waitUntil(PAGE_TIMEOUT_MS) { robot.exists(BrowserTestTags.NOT_SECURE) }
            }
            compose.onNodeWithTag(BrowserTestTags.NOT_SECURE).assertIsDisplayed()
        }
    }
}
