package dev.tvbrowse.browser.engine

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.core.engine.SearchEngine
import dev.tvbrowse.browser.debug.DebugHooks
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

/** T-21: the test-only search template sends traffic only to the local CI host. */
@RunWith(AndroidJUnit4::class)
class SearchIntegrationTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun selectedEngineSearchRequestsTheEncodedLocalTemplate() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val hooks = DebugHooks.from(instrumentation.targetContext)
        val engine = SearchEngine.Bing
        runBlocking { hooks.preferences().setSearchEngine(engine) }
        assertEquals(engine, runBlocking { hooks.preferences().values.first().engine })
        val base = robot.pageUrl("a.html").removeSuffix("/a.html")
        instrumentation.runOnMainSync { hooks.searchUrlOverride().testPageBase = base }
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                robot.typeAddress("weather lahore")
                robot.waitForPageText("Test search results")
                val currentUrl = AtomicReference<String?>()
                instrumentation.runOnMainSync { currentUrl.set(hooks.webViewTestHooks().historySnapshot()?.url) }
                assertEquals("$base/w13-search?engine=${engine.id}&q=weather%20lahore", currentUrl.get())
            }
        } finally {
            instrumentation.runOnMainSync { hooks.searchUrlOverride().testPageBase = null }
        }
    }
}
