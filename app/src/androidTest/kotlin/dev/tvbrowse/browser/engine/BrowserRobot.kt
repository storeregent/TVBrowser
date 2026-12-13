package dev.tvbrowse.browser.engine

import android.graphics.Rect
import android.os.Bundle
import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.net.toUri
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.core.engine.WebViewStatus
import dev.tvbrowse.browser.core.engine.WebViewVersionPolicy
import dev.tvbrowse.browser.core.engine.horizontalWheelSign
import dev.tvbrowse.browser.core.engine.webViewMajor
import dev.tvbrowse.browser.debug.BrowserInputDiagnostics
import dev.tvbrowse.browser.debug.BrowserInputTestHooks
import dev.tvbrowse.browser.debug.DebugHooks
import dev.tvbrowse.browser.engine.webview.debug.NavigationTraceEvent
import dev.tvbrowse.browser.engine.webview.debug.TestHistorySnapshot
import dev.tvbrowse.browser.feature.browser.BrowserTestTags
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import java.lang.ref.WeakReference
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

/** Page loads on the emulator can be slow (W0 L8); every wait is for a condition, never a fixed time (M-6). */
internal const val PAGE_TIMEOUT_MS = 30_000L
private const val SCRIPT_TIMEOUT_S = 10L
private const val REQUIRED_HORIZONTAL_OVERFLOW_PX = 100
private const val MAX_CURSOR_STEPS = 200
private const val CURSOR_STEP_TOLERANCE_PX = 6.5f

/**
 * What a user does with the remote, for the instrumented engine tests (T-1…T-7). The test pages come from the
 * CI host's test-page server; the base URL is the `testPageBase` instrumentation argument
 * (config/ci/emulator_smoke.sh). Hooks are reached through [DebugHooks], never through an intent (M-1).
 */
internal class BrowserRobot(private val compose: ComposeTestRule) {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    val hooks: DebugHooks = DebugHooks.from(instrumentation.targetContext)
    private var inputHooks: BrowserInputTestHooks? = null
    private var edgeProbe: CursorEdgeProbe? = null
    private var inputHooksActivity: WeakReference<MainActivity>? = null

    val webViewVersion: String? get() = hooks.processOwner().currentWebViewVersion()

    /** The page tests need a supported WebView; on an older one the guard test covers the device instead. */
    fun assumeSupportedWebView() {
        val status = WebViewVersionPolicy.decide(webViewVersion)
        assumeTrue("WebView '$webViewVersion' is not supported here: $status", status is WebViewStatus.Supported)
    }

    fun pageUrl(name: String): String {
        val base = InstrumentationRegistry.getArguments().getString(TEST_PAGE_BASE)
        return "${checkNotNull(base) { "instrumentation argument '$TEST_PAGE_BASE' is missing" }}/$name"
    }

    /** A fresh crash-loop window and counter, and D-pad (non-touch) mode as on a TV. */
    fun resetEngine() {
        instrumentation.setInTouchMode(false)
        instrumentation.runOnMainSync { hooks.webViewTestHooks().resetRecoveryState() }
    }

    /** Enter an address through the same key path as the remote and keyboard (W1.3). */
    fun typeAddress(text: String) {
        if (text.endsWith("/cursor-horizontal.html")) {
            instrumentation.runOnMainSync {
                ensureInputHooks()
                val activity = inputHooksActivity?.get()
                if (activity != null) {
                    edgeProbe = CursorEdgeProbe(activity, hooks, instrumentation) { inputHooks?.snapshot() }
                }
            }
            val major = webViewMajor(webViewVersion)
            val message = "F-10 horizontal wheel WebView major=$major sign=${horizontalWheelSign(major)}"
            val status = Bundle().apply { putString("cursor_result", message) }
            instrumentation.sendStatus(0, status)
        }
        typeText(text)
        pressKey("ENTER")
    }

    /** Type into Home without submitting, using the input tool's %s encoding for spaces. */
    fun typeText(text: String) {
        waitForHome()
        waitUntilFocused(BrowserTestTags.ADDRESS_FIELD)
        // The input tool turns %s into a space. Type a literal % separately from its following s.
        val parts = text.split("%s")
        parts.forEachIndexed { index, part ->
            if (index > 0) shell("input text %")
            val chunk = if (index > 0) "s$part" else part
            if (chunk.isNotEmpty()) shell("input text ${chunk.replace(" ", "%s")}")
        }
        waitForAddressText(text)
        check(addressText() == text) { "Address text did not arrive through the input dispatcher" }
    }

    /** The text in the address field (its editable text), as the field shows it. */
    fun addressText(): String = compose.onNodeWithTag(BrowserTestTags.ADDRESS_FIELD).fetchSemanticsNode()
        .config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    /** Wait until the address field contains the expected text; a timeout reports the current focus. */
    fun waitForAddressText(text: String) {
        try {
            await("address text '$text'") { addressText() == text }
        } catch (error: AssertionError) {
            throw AssertionError("${error.message}; actual address text: '${addressText()}'", error)
        }
    }

    fun waitForHome() {
        await("Home address field") { exists(BrowserTestTags.ADDRESS_FIELD) }
    }

    fun exists(tag: String): Boolean = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    fun waitUntilFocused(tag: String, timeoutMillis: Long = PAGE_TIMEOUT_MS) {
        try {
            await("focus on '$tag'", timeoutMillis) {
                runCatching { compose.onNodeWithTag(tag).assertIsFocused() }.isSuccess
            }
        } catch (error: AssertionError) {
            val input = runCatching { cursorDiagnostics().toString() }.getOrElse { "unavailable: $it" }
            val trace = AtomicReference<List<String>>()
            instrumentation.runOnMainSync { trace.set(hooks.diagnostics().inputTraceSnapshot()) }
            throw AssertionError("${error.message}; input=$input; trace=${trace.get()}", error)
        }
    }

    private fun await(description: String, timeoutMillis: Long = PAGE_TIMEOUT_MS, condition: () -> Boolean) {
        try {
            compose.waitUntil(timeoutMillis, condition)
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("Timed out waiting for $description; focused: ${focusedDescription()}", timeout)
        }
    }

    private fun focusedDescription(): String = runCatching {
        compose.onAllNodes(isFocused()).fetchSemanticsNodes().joinToString { node ->
            node.config.getOrNull(SemanticsProperties.TestTag) ?: "untagged node ${node.id}"
        }.ifEmpty { "no focused Compose node" }
    }.getOrElse { "focus unavailable (${it.javaClass.simpleName})" }

    /** A real key event through the input pipeline, as from the remote ("BACK", "DPAD_CENTER", ...). */
    fun pressKey(name: String) {
        instrumentation.runOnMainSync { ensureInputHooks() }
        shell("input keyevent $name")
    }

    private fun ensureInputHooks() {
        val activities = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
        val activity = activities.filterIsInstance<MainActivity>().firstOrNull() ?: return
        if (activity !== inputHooksActivity?.get()) {
            val target = WeakReference(activity)
            inputHooks = BrowserInputTestHooks(
                activity,
                readSnapshot = { key, consumed ->
                    CursorInputInspector.snapshot(checkNotNull(target.get()), key, consumed)
                },
                onKey = { event -> edgeProbe?.onKey(event) },
            )
            inputHooksActivity = target
        }
    }

    /** UiAutomation executes whitespace-split arguments directly, not a shell: no quoting or expansion. */
    fun shell(command: String): String {
        val output = instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes().decodeToString() }
    }

    /** Runs [script] in the live page and returns its JSON result (null without a live WebView). */
    fun evaluate(script: String): String? {
        val done = CountDownLatch(1)
        val result = AtomicReference<String?>()
        instrumentation.runOnMainSync {
            hooks.webViewTestHooks().evaluate(script) { value ->
                result.set(value)
                done.countDown()
            }
        }
        check(done.await(SCRIPT_TIMEOUT_S, TimeUnit.SECONDS)) { "evaluateJavascript did not answer: $script" }
        return result.get()
    }

    /** Waits until the live page's text contains [text]: the page is really displayed, not only loaded. */
    fun waitForPageText(text: String) {
        try {
            await("page text '$text'") { evaluate(BODY_TEXT)?.contains(text) == true }
            if (text == "Cursor horizontal scroll test") assertHorizontalFixtureOverflows()
        } catch (error: AssertionError) {
            val input = runCatching { cursorDiagnostics().toString() }.getOrElse { "unavailable: $it" }
            val history = runCatching { historySnapshot().toString() }.getOrElse { "unavailable: $it" }
            val trace = runCatching { describeNavigationTrace() }.getOrElse { "unavailable: $it" }
            throw AssertionError("${error.message}; input=$input; history=$history; navigation=$trace", error)
        }
    }

    private fun assertHorizontalFixtureOverflows() {
        await("horizontal fixture to finish loading") { evaluate("document.readyState === 'complete'") == "true" }
        val width = checkNotNull(evaluate("document.scrollingElement.scrollWidth")).toDouble()
        val viewport = checkNotNull(evaluate("window.innerWidth")).toDouble()
        assertTrue(
            "fixture does not overflow horizontally: scrollWidth=$width innerWidth=$viewport",
            width > viewport + REQUIRED_HORIZONTAL_OVERFLOW_PX,
        )
    }

    /** Move the cursor using remote short presses, then leave OK to the test; never script-click the page. */
    fun moveCursorToElementWithDpad(id: String) {
        if (!exists(BrowserTestTags.CURSOR)) {
            pressKey("DPAD_RIGHT") // Wake only: the first key never moves the hidden cursor.
            await("visible cursor") { exists(BrowserTestTags.CURSOR) }
        }
        val target = cursorTarget(id)
        moveCursorAxis(target, horizontal = true)
        moveCursorAxis(target, horizontal = false)
    }

    /** Move the production cursor to a live page selector's center; activation remains a remote OK key. */
    fun moveCursorToSelectorWithDpad(selector: String) {
        if (!exists(BrowserTestTags.CURSOR)) {
            pressKey("DPAD_RIGHT")
            await("visible cursor") { exists(BrowserTestTags.CURSOR) }
        }
        val quotedSelector = JSONObject.quote(selector)
        val target = pagePoint(
            "JSON.stringify((()=>{const e=document.querySelector($quotedSelector);" +
                "if(!e)return null;const r=e.getBoundingClientRect();" +
                "return {x:r.left+r.width/2,y:r.top+r.height/2,w:innerWidth,h:innerHeight}})())",
        )
        moveCursorAxis(target, horizontal = true)
        moveCursorAxis(target, horizontal = false)
    }

    private fun cursorTarget(id: String): Pair<Float, Float> = pagePoint(
        "JSON.stringify((()=>{const r=document.getElementById('$id').getBoundingClientRect();" +
            "return {x:r.left+r.width/2,y:r.top+r.height/2,w:innerWidth,h:innerHeight}})())",
    )

    private fun pagePoint(script: String): Pair<Float, Float> {
        val raw = checkNotNull(evaluate(script)) { "Page target query returned no value" }
        val encoded = JSONObject("{\"value\":$raw}").opt("value") as? String
        check(!encoded.isNullOrBlank() && encoded != "null") { "Page target was not found" }
        val target = JSONObject(encoded)
        val bounds = AtomicReference<Rect?>()
        instrumentation.runOnMainSync { bounds.set(hooks.webViewTestHooks().livePageBounds()) }
        val page = checkNotNull(bounds.get()) { "No laid-out WebView" }
        return (page.left + target.getDouble("x") * page.width() / target.getDouble("w")).toFloat() to
            (page.top + target.getDouble("y") * page.height() / target.getDouble("h")).toFloat()
    }

    /** MainActivity's existing Back callback state, read through a debug-only test hook. */
    fun backCallbackEnabled(): Boolean {
        val enabled = AtomicReference<Boolean?>()
        instrumentation.runOnMainSync {
            ensureInputHooks()
            enabled.set(inputHooks?.backCallbackEnabled())
        }
        return checkNotNull(enabled.get()) { "No resumed MainActivity Back callback" }
    }

    fun inputFocusState(): String {
        val state = AtomicReference<String>()
        instrumentation.runOnMainSync { state.set(hooks.webViewTestHooks().inputFocusState()) }
        return state.get()
    }

    fun testFullscreenActive(): Boolean {
        val active = AtomicReference<Boolean>()
        instrumentation.runOnMainSync { active.set(hooks.webViewTestHooks().testFullscreenActive()) }
        return active.get()
    }

    /** Physical screen coordinates come from the input owner, not a layout node's untransformed bounds. */
    fun cursorDiagnostics(): BrowserInputDiagnostics {
        val snapshot = AtomicReference<BrowserInputDiagnostics?>()
        instrumentation.runOnMainSync {
            ensureInputHooks()
            snapshot.set(inputHooks?.snapshot())
        }
        return checkNotNull(snapshot.get()) { "No resumed MainActivity for cursor diagnostics" }
    }

    private fun moveCursorAxis(target: Pair<Float, Float>, horizontal: Boolean) {
        val coordinate = if (horizontal) target.first else target.second
        var lastKey = "none"
        repeat(MAX_CURSOR_STEPS) {
            val snapshot = cursorDiagnostics()
            val current = if (horizontal) snapshot.cursor.x.toFloat() else snapshot.cursor.y.toFloat()
            val delta = coordinate - current
            if (abs(delta) <= CURSOR_STEP_TOLERANCE_PX) return
            lastKey = if (horizontal) {
                if (delta > 0) "DPAD_RIGHT" else "DPAD_LEFT"
            } else {
                if (delta > 0) "DPAD_DOWN" else "DPAD_UP"
            }
            pressKey(lastKey)
        }
        error(
            "Cursor could not reach target after $MAX_CURSOR_STEPS short presses: " +
                "target=$target axis=${if (horizontal) "x" else "y"} lastAttempt=$lastKey ${cursorDiagnostics()}",
        )
    }

    /** The live WebView's `canGoBack()`: what the app's Back decides on (null without a live WebView). */
    fun canGoBack(): Boolean? {
        val value = AtomicReference<Boolean?>()
        instrumentation.runOnMainSync { value.set(hooks.webViewTestHooks().canGoBack()) }
        return value.get()
    }

    fun historySnapshot(): TestHistorySnapshot? {
        val value = AtomicReference<TestHistorySnapshot?>()
        instrumentation.runOnMainSync { value.set(hooks.webViewTestHooks().historySnapshot()) }
        return value.get()
    }

    fun clearNavigationTrace() {
        instrumentation.runOnMainSync { hooks.webViewTestHooks().clearNavigationTrace() }
    }

    fun navigationTrace(): List<NavigationTraceEvent> {
        val value = AtomicReference<List<NavigationTraceEvent>>()
        instrumentation.runOnMainSync { value.set(hooks.webViewTestHooks().navigationTrace()) }
        return value.get()
    }

    /** Only test-page paths and callback fields go to the CI annotations. */
    fun describeNavigationTrace(): String = navigationTrace().joinToString("; ") { event ->
        val uri = event.url?.toUri()
        val query = uri?.query?.let { "?$it" }.orEmpty()
        val accessibility = event.accessibility?.let {
            ",a11yEnabled=${it.enabled},touchExploration=${it.touchExploration}"
        }.orEmpty()
        "${event.kind}:${uri?.path ?: "?"}$query[${event.index + 1}/${event.size}," +
            "main=${event.isMainFrame},gesture=${event.hasGesture},redirect=${event.isRedirect}," +
            "reason=${event.reason},errorCode=${event.errorCode}$accessibility]"
    }

    fun liveWebViewId(): Int? {
        val id = AtomicReference<Int?>()
        instrumentation.runOnMainSync { id.set(hooks.webViewTestHooks().liveWebViewId()) }
        return id.get()
    }

    fun recoveredCount(): Int = hooks.processOwner().diagnostics.value.rendererCrashesRecovered

    companion object {
        const val TEST_PAGE_BASE = "testPageBase"
        const val BODY_TEXT = "document.body ? document.body.innerText : ''"
        const val PAGE_A_TEXT = "TVBrowse test page A"
        const val PAGE_B_TEXT = "TVBrowse test page B"
    }
}
