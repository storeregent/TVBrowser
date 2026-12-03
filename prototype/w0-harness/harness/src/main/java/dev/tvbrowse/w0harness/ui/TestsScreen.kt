package dev.tvbrowse.w0harness.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ListItem
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Text
import dev.tvbrowse.w0harness.app.AppState
import dev.tvbrowse.w0harness.app.Screen
import dev.tvbrowse.w0harness.app.SettingsStore
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.util.jsonObject
import dev.tvbrowse.w0harness.web.StandbyMode
import dev.tvbrowse.w0harness.web.WebViewPool

private data class TestEntry(
    val title: String,
    val detail: String,
    val milestone: String,
    val action: Int,
    val argument: String = "",
)

// Action ids: 0 none, 1 device info, 2 back home, 10+ = M2 triggers (§5.3/§5.4/§5.5)
private val ENTRIES = listOf(
    TestEntry("Device info dump", "T-01, T-02", "M1", 1),
    TestEntry("Back-key counters", "T-07 (counts in Device Info)", "M1", 1),
    TestEntry("Cold start & WebView timing", "T-18 (timings in Device Info)", "M1", 1),
    TestEntry("Lifecycle & key logger", "P1 logger part, T-11 logger part (passive; use Mark step)", "M1", 2),
    TestEntry("WebView guard", "T-17 (passive guard; error screen instead of crash)", "M1", 2),
    TestEntry("Tabs screen", "P3, T-05 — open/switch/close tabs, live/stored state", "M2", 3),
    TestEntry("Trigger renderer crash (chrome://crash)", "P4, T-03 — didCrash()==true recovery path", "M2", 10),
    TestEntry("Terminate renderer (didCrash()==false)", "P4, T-03 — WebViewRenderProcess.terminate()", "M2", 11),
    TestEntry("Crash-loop guard", "P4 — crash 3x within the window; the guard trips (§5.4)", "M2", 12),
    TestEntry("Open new tab (example.com)", "P3 — 2-live/10-stored accounting", "M2", 13),
    TestEntry("Switch to tab 1", "P3 — TAB_SWITCH latency (§5.3)", "M2", 14),
    TestEntry("Standby mode: prewarm / MRU / none", "T-05 — cycles the setting, live set follows", "M2", 15),
    TestEntry("Fullscreen test page (local)", "P1 fullscreen part — onShowCustomView container (D-gap-09)", "M2", 16),
    TestEntry("P1 fullscreen video (local clip)", "25 s synthetic H.264 + AAC-LC, no network", "M2.7", 19),
    TestEntry("P1 sleep/wake trials (local clip)", "P1 — arms >=120 s idle recorder, opens local clip with HUD", "M2.11", 37),
    TestEntry("P1 video (network)", "CC BY 3.0; press Play to stream, no preload", "M2.6", 18),
    TestEntry("Offer session restore", "T-12 — shows the Restore-session dialog on Home", "M2", 17),
    TestEntry("Popup policy 1 / 2 / 3", "P8 — cycle transient / evict standby / transport-free tab", "M3a", 20),
    TestEntry("Popup: same origin", "Recent OK → allow", "M3a", 21, "same"),
    TestEntry("Popup: cross origin", "Recent OK still requires confirmation", "M3a", 21, "cross"),
    TestEntry("Popup: delayed 1200 ms", "Expired own-OK window → block", "M3a", 21, "delayed"),
    TestEntry("Popup: target blank", "Native anchor new-window callback", "M3a", 21, "blank"),
    TestEntry("Popup: redirect chain", "Cross-origin hop requires consent", "M3a", 21, "redirect"),
    TestEntry("Popup: C-30 popunder + redirect", "Delay then cross-origin chain → block at creation", "M3a", 21, "c30"),
    TestEntry("Popup: opener round-trip", "postMessage round-trip; policy 3 exposes lost opener", "M3a", 21, "opener"),
    TestEntry("Close popup", "Return to opener / release popup resources", "M3a", 22),
    TestEntry("Service-worker probe + test blocklist", "P7 — open local worker; unsupported logs SKIPPED", "M3b", 30),
    TestEntry("Test blocklist on / off", "P2 — OFF is the plain-WebView control", "M3b", 31),
    TestEntry("SW run: with client", "P7 — worker interception counts", "M3b", 32),
    TestEntry("SW run: without client", "P7 — network guard remains ON; list cannot intercept", "M3b", 33),
    TestEntry("SW stop and restore", "Wait for SW_PROBE_STOPPED before P2 control", "M3b", 34),
    TestEntry("Airplane test (local)", "P5 — opens bundled local page; non-local counter must stay zero", "M3a", 23),
    TestEntry("Network counter snapshot", "P5 — shouldInterceptRequest, not an OS packet capture", "M3a", 24),
    TestEntry("Safe Browsing runtime toggle", "T-15 — before/after readback, including alt flavor", "M3a", 25),
    TestEntry("Cursor mode (basic)", "T-08 — open local target; Blue toggles; short OK clicks", "M3b", 35),
    TestEntry("Cursor injection: touch / mouse", "Switch injection model; preserved in Settings", "M3b", 36),
)

/** Tests menu (brief §4.5): one entry per test module; M2 triggers are functional. */
@Composable
fun TestsScreen(pool: WebViewPool, settings: SettingsStore) {
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { withFrameNanos { }; initialFocus.requestFocus() }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Tests", fontSize = 24.sp)
        Text(
            "Local labs: SW open → run phases → stop. Cursor: Blue toggles; Menu / long OK keep HUD.",
            fontSize = 12.sp,
            color = HarnessColors.MutedText,
        )
        AppState.actionResult?.let { Text(it, fontSize = 12.sp) }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(ENTRIES.size) { index ->
                val entry = ENTRIES[index]
                ListItem(
                    modifier = (if (index == 0) Modifier.focusRequester(initialFocus) else Modifier).onFocusChanged {
                        if (it.isFocused) SessionLog.log("TEST_ENTRY_FOCUS", jsonObject("title" to entry.title))
                    },
                    selected = false,
                    enabled = entry.action != 0,
                    onClick = { onTestEntry(entry, pool, settings) },
                    colors = TvFocus.listItemColors(enabled = entry.action != 0),
                    scale = TvFocus.listItemScale(),
                    border = TvFocus.listItemBorder(),
                    headlineContent = { Text(entry.title) },
                    supportingContent = {
                        Text(
                            "[${entry.milestone}] ${entry.detail}",
                            fontSize = 11.sp,
                            color = LocalContentColor.current.copy(alpha = 0.75f),
                        )
                    },
                )
            }
        }
    }
}

private fun onTestEntry(entry: TestEntry, pool: WebViewPool, settings: SettingsStore) {
    when (entry.action) {
        1 -> AppState.screen = Screen.DeviceInfo
        2 -> AppState.screen = Screen.Home
        3 -> AppState.screen = Screen.Tabs
        10 -> {
            AppState.screen = Screen.Browser
            pool.triggerCrashInActive()
        }
        11 -> {
            AppState.screen = Screen.Browser
            pool.terminateActiveRenderer()
        }
        12 -> {
            // Crash-loop guard demo: three chrome://crash triggers, back to back.
            AppState.screen = Screen.Browser
            pool.triggerCrashInActive()
            SessionLog.log(
                "CRASH_GUARD_DEMO",
                jsonObject("windowSeconds" to settings.crashGuardWindowSeconds(), "hint" to "run this entry 3x quickly; the 3rd trips the guard"),
            )
        }
        13 -> {
            AppState.screen = Screen.Browser
            pool.openTab("https://example.com/")
        }
        14 -> {
            val first = pool.manager.allTabs.firstOrNull()?.id
            if (first != null) {
                AppState.screen = Screen.Browser
                pool.switchTo(first, trigger = "tests_screen")
            } else {
                AppState.actionResult = "No tabs yet: open one first (URL + Go, or \"Open new tab\")."
            }
        }
        15 -> {
            val next = when (pool.manager.standbyMode) {
                StandbyMode.PREWARM -> StandbyMode.MRU
                StandbyMode.MRU -> StandbyMode.NONE
                StandbyMode.NONE -> StandbyMode.PREWARM
            }
            settings.setStandbyModeValue(next.id)
            pool.setStandbyMode(next, trigger = "tests_screen")
            AppState.actionResult = "Standby mode: ${next.id}"
        }
        16 -> {
            AppState.screen = Screen.Browser
            pool.loadUrl(WebViewPool.LOCAL_ASSET_BASE + "m2-fullscreen.html")
        }
        18 -> pool.openP1Video()
        19 -> pool.openP1Video(local = true)
        20 -> { pool.setPopupPolicy(settings.popupPolicy() % 3 + 1); AppState.actionResult = "Popup policy ${settings.popupPolicy()}" }
        21 -> pool.openPopupScenario(entry.argument)
        22 -> pool.popupLab.closeWindow(null)
        23 -> pool.airplaneTest()
        24 -> pool.networkSnapshot()
        25 -> pool.setSafeBrowsing(!settings.safeBrowsingEnabled())
        30 -> pool.swProbe.start()
        31 -> { pool.setTestBlocklist(!pool.blocklist.enabled); AppState.actionResult = "Test blocklist ${pool.blocklist.enabled}" }
        32 -> pool.swProbe.run(true)
        33 -> pool.swProbe.run(false)
        34 -> pool.swProbe.stop()
        35 -> pool.openCursorLab()
        36 -> {
            pool.cursorLab.setMode(if (pool.cursorLab.mode == "synthetic_touch") "mouse_hover" else "synthetic_touch")
            AppState.actionResult = "Cursor mode ${pool.cursorLab.mode}"
        }
        37 -> pool.openP1SleepWakeTrials(settings.activityVariant())
        17 -> {
            pool.offerRestoreAsync { true }
            AppState.screen = Screen.Home
        }
    }
}
