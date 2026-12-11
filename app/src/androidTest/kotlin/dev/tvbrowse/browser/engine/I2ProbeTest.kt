package dev.tvbrowse.browser.engine

import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.Window
import android.view.WindowInsets
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import dev.tvbrowse.browser.debug.DebugHooks
import dev.tvbrowse.browser.engine.webview.debug.I2Probe
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** I-2 experiments: observations, not claims that either candidate satisfies the brief. */
@RunWith(AndroidJUnit4::class)
class I2ProbeTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val probe: I2Probe by lazy { DebugHooks.from(instrumentation.targetContext).i2Probe() }

    @Before
    fun setup() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun viewportCandidates() {
        val trials = listOf(
            Trial("baseline", null, false, false, 0),
            Trial("wide-overview-auto", null, true, true, 0),
        )
        for (trial in trials) {
            for (page in listOf("meta", "no-meta")) {
                viewportTrial(trial, page)
            }
        }
    }

    @Test
    fun displayDensity213() {
        assumeTrue("I-2 display density trial is API 36 only", Build.VERSION.SDK_INT >= API_36)
        try {
            robot.shell("wm density 213")
            check(robot.shell("wm density").contains("Override density: 213")) { "display density override failed" }
            for (page in listOf("meta", "no-meta")) {
                viewportTrial(Trial("display-density-213", null, true, true, 0), page)
            }
        } finally {
            robot.shell("wm density reset")
            check(!robot.shell("wm density").contains("Override density:")) { "display density reset failed" }
        }
    }

    private fun viewportTrial(trial: Trial, page: String) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                open(scenario, trial, "i2-viewport-$page.html", "measurements")
                compose.waitUntil(PAGE_TIMEOUT_MS) {
                    evaluate("document.getElementById('measurements').textContent").startsWith("{")
                }
                val data = evaluate("document.getElementById('measurements').textContent")
                val point = point("text")
                main { probe.touchTap(point.first, point.second) }
                val shown = keyboardShown(scenario)
                val focused = evaluate("String(document.activeElement.id==='text')")
                report("viewport ${trial.name} $page", "$data focused=$focused ime=$shown hud=NOT_TESTED")
            } finally {
                main { probe.close() }
            }
        }
    }

    @Test
    fun pointerAndScrollCandidates() {
        for (candidate in Candidate.entries) {
            for (target in listOf("hover-menu", "select", "text", "link", "frame", "close")) {
                pointerTrial(candidate, target)
            }
        }
        for (target in listOf("inner", "outer-target")) {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                try {
                    open(scenario, Trial.DEFAULT, "i2-scroll.html", "measurements")
                    val point = point(target)
                    val before = evaluate("document.getElementById('measurements').textContent")
                    main {
                        probe.hover(point.first, point.second)
                        repeat(SCROLL_TICKS) { probe.scroll(point.first, point.second, -1f, 0f) }
                    }
                    val changed = runCatching {
                        compose.waitUntil(SCROLL_TIMEOUT_MS) {
                            evaluate("document.getElementById('measurements').textContent") != before
                        }
                    }.isSuccess
                    val after = evaluate("document.getElementById('measurements').textContent")
                    report(
                        "scroll $target",
                        "hover=true ticks=$SCROLL_TICKS changed=$changed before=$before after=$after",
                    )
                } finally {
                    main { probe.close() }
                }
            }
        }
    }

    @Test
    fun recordOnlyInnerTouchDrag() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                open(scenario, Trial.DEFAULT, "i2-scroll.html", "measurements")
                val point = point("inner")
                val before = evaluate("document.getElementById('measurements').textContent")
                val downTime = SystemClock.uptimeMillis()
                main { probe.touchDragStep(point.first, point.second, MotionEvent.ACTION_DOWN, downTime) }
                for (step in 1..4) {
                    val delay = CountDownLatch(1)
                    Handler(Looper.getMainLooper()).postDelayed({ delay.countDown() }, 25)
                    check(delay.await(EVALUATE_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                    main {
                        probe.touchDragStep(point.first, point.second - 25f * step, MotionEvent.ACTION_MOVE, downTime)
                    }
                }
                main { probe.touchDragStep(point.first, point.second - 100f, MotionEvent.ACTION_UP, downTime) }
                val changed = runCatching {
                    compose.waitUntil(SCROLL_TIMEOUT_MS) {
                        evaluate("document.getElementById('measurements').textContent") != before
                    }
                }.isSuccess
                val after = evaluate("document.getElementById('measurements').textContent")
                report("touch-drag inner", "recordOnly=true changed=$changed before=$before after=$after")
            } finally {
                main { probe.close() }
            }
        }
    }

    private fun pointerTrial(candidate: Candidate, target: String) {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            try {
                open(scenario, Trial.DEFAULT, "i2-pointer.html", "events")
                if (target == "frame") {
                    compose.waitUntil(PAGE_TIMEOUT_MS) { evaluate("String(!!window.i2FrameBounds)") == "true" }
                }
                val point = point(target)
                val expected = if (target == "frame") "frame-button" else target
                val hover = observeHover(candidate, point, expected)
                val hoverDisplay = if (hover != "NOT_TESTED") {
                    evaluate("getComputedStyle(document.getElementById('hover-target')).display")
                } else {
                    "NOT_TESTED"
                }
                val focusBefore = if (target == "text") focusProbe() else "NOT_TESTED"
                val buttons = injectClick(candidate, point)
                val focusAfter = if (target == "text") focusProbe(request = false) else "NOT_TESTED"
                val received = if (candidate == Candidate.A_HOVER) {
                    hover
                } else {
                    awaitPointerEvent("click", expected).toString()
                }
                val result = pointerSummary(target)
                val selected = if (target == "select" && received == "true") {
                    robot.pressKey("DPAD_DOWN")
                    robot.pressKey("DPAD_CENTER")
                    evaluate("document.getElementById('select').value")
                } else {
                    "NOT_TESTED"
                }
                report(
                    "pointer ${candidate.label} $target",
                    "viewPoint=${point.first},${point.second} hover=$hover hoverDisplay=$hoverDisplay " +
                        "received=$received actionButtons=$buttons selection=$selected " +
                        "focusBefore=$focusBefore focusAfter=$focusAfter $result",
                )
                if (target == "text" && candidate != Candidate.A_HOVER) {
                    reportTextInput(scenario, candidate, result)
                }
            } finally {
                main { probe.close() }
            }
        }
    }

    private fun focusProbe(request: Boolean = true): String {
        val focus = AtomicReference<Pair<Boolean, Boolean>>()
        main {
            focus.set(probe.focusState(request))
        }
        return "view:${focus.get().first},window:${focus.get().second}"
    }

    private fun observeHover(candidate: Candidate, point: Pair<Float, Float>, expected: String): String {
        if (candidate != Candidate.A_HOVER && candidate != Candidate.C) return "NOT_TESTED"
        main { probe.hover(point.first, point.second) }
        return awaitPointerEvent("pointermove", expected).toString()
    }

    private fun injectClick(candidate: Candidate, point: Pair<Float, Float>): String {
        val buttons = AtomicReference<List<Int>>()
        main {
            when (candidate) {
                Candidate.A_HOVER -> Unit
                Candidate.A2 -> buttons.set(probe.mouseButtonClick(point.first, point.second))
                Candidate.B, Candidate.C -> probe.touchTap(point.first, point.second)
            }
        }
        return buttons.get()?.toString() ?: "NOT_TESTED"
    }

    /** Counts cover all recorded targets, including frame messages, so unintended duplicate clicks stay visible. */
    private fun pointerSummary(target: String): String = evaluate(
        "JSON.stringify((()=>{let e=window.i2Events;" +
            "let count=t=>e.filter(v=>v.type===t).length;" +
            "let types=t=>[...new Set(e.filter(v=>v.type===t).map(v=>v.pointerType||'unknown'))];" +
            "let r=document.getElementById('$target').getBoundingClientRect();" +
            "return {pointerdown:count('pointerdown'),pointerup:count('pointerup'),click:count('click')," +
            "pointerType:{down:types('pointerdown'),up:types('pointerup'),click:types('click')," +
            "hover:types('pointermove')},bounds:{x:r.x,y:r.y,width:r.width,height:r.height," +
            "frame:window.i2FrameBounds},events:e.map(v=>[v.type,v.target,v.pointerType,v.x,v.y])," +
            "hover:getComputedStyle(document.getElementById('hover-target')).display," +
            "active:document.activeElement.id}})())",
    )

    private fun awaitPointerEvent(eventType: String, expected: String): Boolean = runCatching {
        compose.waitUntil(SCROLL_TIMEOUT_MS) {
            evaluate(
                "String(window.i2Events.some(e=>e.type==='$eventType' && " +
                    "e.target==='$expected'))",
            ) == "true"
        }
    }.isSuccess

    @Test
    fun mouseDispatchBoundary() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val count = AtomicInteger(0)
            var original: Window.Callback? = null
            try {
                open(scenario, Trial.DEFAULT, "i2-pointer.html", "events")
                scenario.onActivity { activity ->
                    val callback = activity.window.callback
                    original = callback
                    activity.window.callback = object : Window.Callback by callback {
                        override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
                            if (event.isFromSource(InputDevice.SOURCE_MOUSE)) count.incrementAndGet()
                            return callback.dispatchGenericMotionEvent(event)
                        }

                        override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                            if (event.isFromSource(InputDevice.SOURCE_MOUSE)) count.incrementAndGet()
                            return callback.dispatchTouchEvent(event)
                        }
                    }
                }
                val point = point("hover-menu")
                main { probe.hover(point.first, point.second) }
                val synthetic = count.get()
                val bounds = AtomicReference<Rect>()
                main { bounds.set(probe.boundsOnScreen()) }
                val x = (bounds.get().left + point.first).toInt()
                val y = (bounds.get().top + point.second).toInt()
                val command = robot.shell("input mouse tap $x $y").trim().replace('\n', ' ')
                val received = runCatching {
                    compose.waitUntil(SCROLL_TIMEOUT_MS) { count.get() > synthetic }
                }.isSuccess
                report(
                    "mouse dispatch",
                    "direct=$synthetic shellReceived=$received count=${count.get()} shell=$command",
                )
            } finally {
                scenario.onActivity { activity -> original?.let { activity.window.callback = it } }
                main { probe.close() }
            }
        }
    }

    private fun reportTextInput(scenario: ActivityScenario<MainActivity>, candidate: Candidate, summary: String) {
        val shown = keyboardShown(scenario)
        if (shown) {
            robot.shell("input text i2test")
            robot.pressKey("ENTER")
            runCatching { compose.waitUntil(SCROLL_TIMEOUT_MS) { evaluate("String(i2Submitted)") == "true" } }
        }
        val value = evaluate("JSON.stringify({text:document.getElementById('text').value,submitted:i2Submitted})")
        report("IME ${candidate.label}", "shown=$shown $value $summary")
    }

    private fun keyboardShown(scenario: ActivityScenario<MainActivity>): Boolean {
        val visible = AtomicBoolean(false)
        return runCatching {
            compose.waitUntil(SCROLL_TIMEOUT_MS) {
                scenario.onActivity { activity ->
                    visible.set(
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                            activity.window.decorView.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true,
                    )
                }
                visible.get()
            }
        }.isSuccess
    }

    private fun open(scenario: ActivityScenario<MainActivity>, trial: Trial, name: String, id: String) {
        scenario.onActivity { activity ->
            probe.open(
                activity,
                I2Probe.Settings(trial.density, trial.wide, trial.overview, trial.scale),
                robot.pageUrl(name),
            )
        }
        compose.waitUntil(PAGE_TIMEOUT_MS) {
            runCatching { evaluate("String(!!document.getElementById('$id'))") == "true" }.getOrDefault(false)
        }
    }

    private fun point(id: String): Pair<Float, Float> {
        val script = "JSON.stringify((()=>{let r=document.getElementById('$id').getBoundingClientRect();" +
            "let b='$id'==='frame'?window.i2FrameBounds:null;" +
            "return {x:r.left+(b?b.x+b.width/2:r.width/2),y:r.top+(b?b.y+b.height/2:r.height/2)," +
            "w:innerWidth,h:innerHeight}})())"
        val rect = JSONObject(evaluate(script))
        val bounds = AtomicReference<Rect>()
        main { bounds.set(probe.boundsOnScreen()) }
        return (rect.getDouble("x") * bounds.get().width() / rect.getDouble("w")).toFloat() to
            (rect.getDouble("y") * bounds.get().height() / rect.getDouble("h")).toFloat()
    }

    private fun evaluate(script: String): String {
        val done = CountDownLatch(1)
        val result = AtomicReference<String?>()
        main {
            probe.evaluate(script) { value ->
                result.set(value)
                done.countDown()
            }
        }
        check(done.await(EVALUATE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) { "I-2 evaluate timed out" }
        // evaluateJavascript JSON-encodes strings. Use JSONObject's parser rather than manually unescaping.
        return JSONObject("{\"value\":${result.get() ?: "null"}}").optString("value", "")
    }

    private fun main(action: () -> Unit) = instrumentation.runOnMainSync { action() }

    private fun report(label: String, value: String) {
        instrumentation.sendStatus(0, Bundle().apply { putString("i2_result", "$label: $value") })
    }

    private enum class Candidate(val label: String) {
        A_HOVER("A-hover"), A2("A2"), B("B"), C("C"),
    }

    private data class Trial(
        val name: String,
        val density: Int?,
        val wide: Boolean,
        val overview: Boolean,
        val scale: Int,
    ) {
        companion object {
            val DEFAULT = Trial("baseline", null, false, false, 0)
        }
    }

    private companion object {
        const val API_36 = 36
        const val SCROLL_TICKS = 3
        const val EVALUATE_TIMEOUT_SECONDS = 10L
        const val SCROLL_TIMEOUT_MS = 3_000L
    }
}
