package dev.tvbrowse.browser.engine

import android.os.Bundle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tvbrowse.browser.MainActivity
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicReference

/** I-3's one reduced live-site probe suite. Observations only; no production behavior is changed. */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class I3HaierGeometryProbeTest {
    @get:Rule
    val compose = engineComposeRule()
    private val robot = BrowserRobot(compose)
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @Before
    fun setUp() {
        robot.assumeSupportedWebView()
        robot.resetEngine()
    }

    @Test
    fun duckDuckGoOverflowAndYoutubeFullscreenBackAtHaierGeometry() {
        val originalSize = robot.shell("wm size")
        report("Environment", "webView=${robot.webViewVersion} originalSize=${originalSize.trim()}")
        try {
            runProbe("P1 DDG 213") {
                setProbeScreenSize()
                setDensity213()
                probeDuckDuckGoAtHaierDensity()
            }
            runProbe("P1 DDG default") {
                robot.shell("wm density reset")
                setProbeScreenSize()
                probeDuckDuckGoAtDefaultDensity()
            }
            runProbe("P2 YouTube") {
                setProbeScreenSize()
                setDensity213()
                probeYoutubeFullscreen()
            }
            runProbe("P3 Back") {
                setProbeScreenSize()
                setDensity213()
                probeYoutubeBack()
            }
        } finally {
            robot.shell("wm density reset")
            robot.shell("wm size reset")
            check(!robot.shell("wm density").contains("Override density:")) {
                "density override remained after I-3 probe"
            }
        }
    }

    private fun runProbe(label: String, probe: () -> Unit) {
        runCatching(probe).onFailure { error ->
            report(label, "BLOCKED: ${error.javaClass.simpleName}: ${error.message.orEmpty()}")
        }
    }

    private fun setProbeScreenSize() {
        robot.shell("wm size 1920x1080")
        val size = robot.shell("wm size")
        val expectedSize = Regex("""(?:Physical|Override) size:\s*1920x1080""")
        check(expectedSize.containsMatchIn(size)) { "failed to set 1920x1080 geometry: $size" }
        report("Haier geometry", "${size.trim()} ${robot.shell("wm density").trim()}")
    }

    private fun probeDuckDuckGoAtHaierDensity() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val loaded = navigate(DDG_URL, "duckduckgo.com")
            val page = pageGate()
            val viewport = readViewport()
            val width = viewport.getDouble("innerWidth")
            report("P1 DDG 213 viewport", "${page.summary} loaded=$loaded innerWidth=$width $viewport")
            assertTrue(
                "Expected density-213 innerWidth in [1430, 1455]; got $width",
                width in haierInnerWidthRange,
            )
            if (!loaded || page.blocked) {
                report("P1 DDG 213 overflow", "BLOCKED: ${page.summary}")
            } else {
                report("P1 DDG 213 overflow", readOverflowElements().toString())
            }
        }
    }

    private fun probeDuckDuckGoAtDefaultDensity() {
        val density = robot.shell("wm density").trim().replace('\n', ' ')
        check(!density.contains("Override density:")) { "default CI density was not restored: $density" }
        ActivityScenario.launch(MainActivity::class.java).use {
            val loaded = navigate(DDG_URL, "duckduckgo.com")
            val page = pageGate()
            val viewport = readViewport()
            report("P1 DDG default viewport", "density=$density ${page.summary} loaded=$loaded $viewport")
            if (!loaded || page.blocked) {
                report("P1 DDG default overflow", "BLOCKED: ${page.summary}")
            } else {
                report("P1 DDG default overflow", readOverflowElements().toString())
            }
        }
    }

    private fun probeYoutubeFullscreen() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val loaded = navigate(YOUTUBE_URL, "youtube.com")
            val page = pageGate()
            if (!loaded || page.blocked) {
                report("P2 YouTube", "BLOCKED: ${page.summary}")
                return@use
            }
            val before = fullscreenButtonState()
            if (before.optBoolean("missing") || before.optBoolean("notVisible")) {
                report(
                    "P2 YouTube",
                    "BLOCKED: fullscreen button unavailable; before=$before ${page.summary}",
                )
                return@use
            }
            installEventCapture()
            report("P2 before tap", "${page.summary} button=$before viewport=${readViewport()}")
            val entered = tryFullscreenWithCursor("P2")
            report("P2 YouTube result", if (entered) "entered fullscreen" else "fullscreen not entered")
        }
    }

    private fun probeYoutubeBack() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val loaded = navigate(YOUTUBE_URL, "youtube.com")
            val page = pageGate()
            if (!loaded || page.blocked) {
                report("P3 Back", "BLOCKED: ${page.summary}; YouTube page unavailable")
                return@use
            }
            val before = fullscreenButtonState()
            if (before.optBoolean("missing") || before.optBoolean("notVisible")) {
                report("P3 Back", "BLOCKED: fullscreen button unavailable; before=$before")
                return@use
            }
            installEventCapture()
            report("P3 before entry", "${page.summary} button=$before viewport=${readViewport()}")
            if (!tryFullscreenWithCursor("P3")) {
                report("P3 Back", "BLOCKED: fullscreen could not be entered for the Back observation")
                return@use
            }
            probeBackInFullscreen(scenario)
        }
    }

    private fun tryFullscreenWithCursor(phase: String): Boolean {
        val first = cursorOkFullscreenTap()
        reportTapResult("$phase cursor OK 1", first)
        var entered = first == true
        if (!entered) {
            val second = cursorOkFullscreenTap()
            reportTapResult("$phase cursor OK 2", second)
            entered = second == true
        }
        if (!entered) {
            installFullscreenFallbackOnUserClick()
            val fallback = cursorOkFullscreenTap()
            reportTapResult("$phase probe user-tap fallback", fallback)
            entered = fallback == true
        }
        return entered
    }

    private fun reportTapResult(label: String, entered: Boolean?) {
        val result = entered?.let(::fullscreenObservation) ?: "BLOCKED: cursor did not reach the button"
        report(label, result)
    }

    private fun probeBackInFullscreen(scenario: ActivityScenario<MainActivity>) {
        report("P3 before BACK", backObservation(scenario))
        robot.pressKey("BACK")
        var state = backObservation(scenario)
        report("P3 after BACK 1", state)
        if (isFullscreen(state)) {
            robot.pressKey("BACK")
            state = backObservation(scenario)
            report("P3 after BACK 2", state)
        }
    }

    private fun setDensity213() {
        val result = robot.shell("wm density 213")
        check(result.contains("213") && robot.shell("wm density").contains("Override density: 213")) {
            "failed to set Haier geometry density: $result"
        }
    }

    private fun navigate(url: String, expectedHost: String): Boolean {
        robot.typeAddress(url)
        val loaded = runCatching {
            compose.waitUntil(PAGE_TIMEOUT_MS) {
                evaluate("document.readyState === 'complete' && location.hostname.includes('$expectedHost')") == "true"
            }
        }.isSuccess
        if (!loaded) report("Navigation $expectedHost", "BLOCKED/TIMEOUT: host did not reach readyState=complete")
        return loaded
    }

    private data class PageGate(val blocked: Boolean, val summary: String)

    private fun pageGate(): PageGate {
        val state = evaluateObject(
            "JSON.stringify((()=>{const text=(document.body?.innerText||'').slice(0,5000);" +
                "const consent=!!document.querySelector('#consent-bump,ytd-consent-bump-v2-lightbox," +
                "tp-yt-paper-dialog[role=dialog]');" +
                "const challenge=/captcha|unusual traffic|verify you are human|before you continue|" +
                "sign in to confirm|confirm you('re| are) not a bot|not available in your country|robot/i.test(text);" +
                "return {host:location.host,readyState:document.readyState,title:document.title.slice(0,100)," +
                "consent,challenge,video:!!document.querySelector('video')," +
                "fullscreenButton:!!document.querySelector('.ytp-fullscreen-button')}})())",
        )
        val blocked = state.optBoolean("consent") || state.optBoolean("challenge")
        val summary = listOf(
            "host=${state.optString("host")}",
            "ready=${state.optString("readyState")}",
            "title=${state.optString("title")}",
            "consent=${state.optBoolean("consent")}",
            "challenge=${state.optBoolean("challenge")}",
            "video=${state.optBoolean("video")}",
            "fullscreenButton=${state.optBoolean("fullscreenButton")}",
        ).joinToString(" ")
        return PageGate(blocked = blocked, summary = summary)
    }

    private fun readViewport(): JSONObject = evaluateObject(
        "JSON.stringify({innerWidth,clientWidth:document.documentElement.clientWidth," +
            "scrollWidth:(document.scrollingElement||document.documentElement).scrollWidth," +
            "visualViewportWidth:visualViewport?.width??null,visualViewportScale:visualViewport?.scale??null," +
            "dpr:devicePixelRatio,host:location.host})",
    )

    private fun readOverflowElements(): JSONObject = evaluateObject(
        "JSON.stringify((()=>{const w=innerWidth;const rows=[];" +
            "for(const e of document.querySelectorAll('*')){const r=e.getBoundingClientRect();" +
            "if(r.width<=0||r.height<=0||r.right<=w+0.5)continue;const c=getComputedStyle(e);" +
            "const cl=typeof e.className==='string'?e.className:String(e.className?.baseVal||'');" +
            "rows.push({overflowRight:Math.round((r.right-w)*100)/100,tag:e.tagName.toLowerCase()," +
            "id:String(e.id||'').slice(0,60),className:cl.slice(0,60)," +
            "rect:{left:r.left,top:r.top,right:r.right,bottom:r.bottom,width:r.width,height:r.height}," +
            "width:c.width,minWidth:c.minWidth,position:c.position})}" +
            "rows.sort((a,b)=>b.overflowRight-a.overflowRight);" +
            "return {innerWidth:w,scanned:document.querySelectorAll('*').length,top:rows.slice(0,5)}})())",
    )

    private fun fullscreenButtonState(): JSONObject = evaluateObject(
        "JSON.stringify((()=>{const b=document.querySelector('.ytp-fullscreen-button');" +
            "if(!b)return {missing:true};const r=b.getBoundingClientRect();" +
            "const p=document.querySelector('.html5-video-player');" +
            "return {missing:false,notVisible:r.width<=0||r.height<=0," +
            "rect:{x:r.x,y:r.y,width:r.width,height:r.height,right:r.right,bottom:r.bottom}," +
            "autohide:!!p?.classList.contains('ytp-autohide')," +
            "buttonClass:String(b.className||'').slice(0,100),title:b.getAttribute('title')||''}})())",
    )

    private fun installEventCapture() {
        evaluate(
            "(()=>{window.__i3Events=[];const push=e=>{if(window.__i3Events.length<24){" +
                "const t=e.target;window.__i3Events.push({type:e.type,tag:t?.tagName?.toLowerCase()||''," +
                "className:(typeof t?.className==='string'?t.className:String(t?.className?.baseVal||''))" +
                ".slice(0,60),isTrusted:e.isTrusted})}};" +
                "['pointerdown','touchstart','mousedown','click','fullscreenchange'].forEach(t=>" +
                "document.addEventListener(t,push,true));return 'installed'})()",
        )
    }

    private fun installFullscreenFallbackOnUserClick() {
        evaluate(
            "(()=>{window.__i3Fallback={status:'armed'};const b=document.querySelector('.ytp-fullscreen-button');" +
                "const v=document.querySelector('video');if(!b||!v||!v.requestFullscreen){" +
                "window.__i3Fallback.status='unsupported';return window.__i3Fallback.status}" +
                "b.addEventListener('click',()=>{window.__i3Fallback.status='called';" +
                "try{const p=v.requestFullscreen();if(p&&p.then)p.then(()=>window.__i3Fallback.status='resolved'," +
                "e=>window.__i3Fallback.status='rejected:'+String(e).slice(0,100))}" +
                "catch(e){window.__i3Fallback.status='threw:'+String(e).slice(0,100)}},{once:true});" +
                "return window.__i3Fallback.status})()",
        )
    }

    private fun cursorOkFullscreenTap(): Boolean? {
        val moved = runCatching { robot.moveCursorToSelectorWithDpad(FULLSCREEN_SELECTOR) }
        if (moved.isFailure) {
            report("P2 cursor movement", "BLOCKED: ${moved.exceptionOrNull()?.javaClass?.simpleName}")
            return null
        }
        robot.pressKey("DPAD_CENTER")
        return waitFullscreen()
    }

    private fun waitFullscreen(): Boolean = runCatching {
        compose.waitUntil(FULLSCREEN_TIMEOUT_MS) {
            robot.testFullscreenActive() ||
                runCatching { evaluate("document.fullscreenElement !== null") == "true" }.getOrDefault(false)
        }
    }.isSuccess

    private fun fullscreenObservation(entered: Boolean): String {
        val state = runCatching {
            evaluateObject(
                "JSON.stringify({events:(window.__i3Events||[]).slice(-12),fullscreenElement:" +
                    "document.fullscreenElement?.tagName?.toLowerCase()||null,fallback:window.__i3Fallback||null})",
            ).toString()
        }.getOrElse { "pageEval=unavailable:${it.javaClass.simpleName}" }
        return "entered=$entered customView=${robot.testFullscreenActive()} state=$state"
    }

    private fun backObservation(scenario: ActivityScenario<MainActivity>): String = runCatching {
        val activityFocus = AtomicReference<String>()
        scenario.onActivity { activity -> activityFocus.set(activity.currentFocus?.javaClass?.name ?: "none") }
        val diagnostics = robot.cursorDiagnostics()
        "isFullscreen=${robot.testFullscreenActive()} " +
            "hudFocused=${diagnostics.hudFocused} backCallback.isEnabled=${robot.backCallbackEnabled()} " +
            "lastKey=${diagnostics.key.lastKey} focus=${robot.inputFocusState()} " +
            "activityCurrentFocus=${activityFocus.get()}"
    }.getOrElse { "observation=BLOCKED:${it.javaClass.simpleName}" }

    private fun isFullscreen(observation: String): Boolean = observation.contains("isFullscreen=true")

    private fun evaluateObject(script: String): JSONObject {
        val raw = checkNotNull(robot.evaluate(script)) { "live WebView did not return a script result" }
        val decoded = JSONObject("{\"value\":$raw}").opt("value") as? String
        check(!decoded.isNullOrBlank() && decoded != "null") { "page returned no JSON value" }
        return JSONObject(decoded)
    }

    private fun evaluate(script: String): String? = robot.evaluate(script)

    private fun report(label: String, value: String) {
        instrumentation.sendStatus(
            0,
            Bundle().apply { putString("i3_result", "$label: $value".take(MAX_ANNOTATION_ROW)) },
        )
    }

    private companion object {
        const val DDG_URL = "https://duckduckgo.com/?q=android+tv+browser"
        const val YOUTUBE_URL = "https://www.youtube.com/watch?v=aqz-KE-bpKQ"
        const val FULLSCREEN_SELECTOR = ".ytp-fullscreen-button"
        val haierInnerWidthRange = 1430.0..1455.0
        const val FULLSCREEN_TIMEOUT_MS = 4_000L
        const val MAX_ANNOTATION_ROW = 2_700
    }
}
