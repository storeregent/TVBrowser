package dev.tvbrowse.w0harness.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.ListItem
import androidx.tv.material3.LocalContentColor
import androidx.tv.material3.Switch
import androidx.tv.material3.Text
import dev.tvbrowse.w0harness.app.AppState
import dev.tvbrowse.w0harness.app.Screen
import dev.tvbrowse.w0harness.app.SettingsStore
import dev.tvbrowse.w0harness.log.SessionLog
import dev.tvbrowse.w0harness.util.jsonObject
import dev.tvbrowse.w0harness.web.StandbyMode
import dev.tvbrowse.w0harness.web.WebViewPool

/**
 * Settings (brief §4.7, M1.1 D-1/D-2/D-3).
 *
 * Every row is a single focusable ListItem (row click = toggle; the Switch is a
 * decorative `onCheckedChange = null` so the D-pad can never get trapped between
 * two focusables in one row). No text inputs on this screen.
 */
@Composable
fun SettingsScreen(activity: android.app.Activity, settings: SettingsStore, pool: WebViewPool) {
    var variantUnlocked by remember { mutableStateOf(settings.activityVariant() == SettingsStore.VARIANT_UNLOCKED) }
    var safeBrowsing by remember { mutableStateOf(settings.safeBrowsingEnabled()) }
    var cursorEnabled by remember { mutableStateOf(settings.cursorEnabled()) }
    var cursorMode by remember { mutableStateOf(settings.cursorInjectionMode()) }
    var testBlocklist by remember { mutableStateOf(settings.testBlocklistEnabled()) }
    val fullscreenEntryFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { withFrameNanos { }; fullscreenEntryFocus.requestFocus() }
    var fullscreenPreIme by remember { mutableStateOf(settings.fullscreenPreIme()) }
    var desktopUa by remember { mutableStateOf(settings.desktopUserAgent()) }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("Settings", fontSize = 24.sp)

        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            item {
                ListItem(modifier = Modifier.focusRequester(fullscreenEntryFocus), selected = false, onClick = {
                    fullscreenPreIme = !fullscreenPreIme
                    settings.setFullscreenPreIme(fullscreenPreIme)
                    SessionLog.log("SETTING_CHANGED", jsonObject("key" to SettingsStore.KEY_FULLSCREEN_PRE_IME,
                        "value" to settings.fullscreenKeyEntry()))
                }, colors = TvFocus.listItemColors(), scale = TvFocus.listItemScale(), border = TvFocus.listItemBorder(),
                    headlineContent = { Text("Fullscreen key entry") },
                    supportingContent = { Text(if (fullscreenPreIme) "pre-IME + activity" else "activity only") })
            }
            item {
                ListItem(
                    selected = false,
                    onClick = {
                        variantUnlocked = !variantUnlocked
                        settings.setActivityVariant(
                            if (variantUnlocked) SettingsStore.VARIANT_UNLOCKED else SettingsStore.VARIANT_LOCKED,
                        )
                        SessionLog.log(
                            "SETTING_CHANGED",
                            jsonObject(
                                "key" to SettingsStore.KEY_ACTIVITY_VARIANT,
                                "value" to settings.activityVariant(),
                                "appliesOn" to "next_launch",
                            ),
                        )
                    },
                    colors = TvFocus.listItemColors(),
                    scale = TvFocus.listItemScale(),
                    border = TvFocus.listItemBorder(),
                    headlineContent = { Text("Activity variant") },
                    supportingContent = {
                        Text(
                            if (variantUnlocked) {
                                "unlocked: recreate on config change (A-01). Applies on next launch."
                            } else {
                                "locked: swallow config changes (default, FR-14). Applies on next launch."
                            },
                            fontSize = 11.sp,
                            color = LocalContentColor.current.copy(alpha = 0.75f),
                        )
                    },
                    trailingContent = { Switch(checked = variantUnlocked, onCheckedChange = null) },
                )
            }
            item {
                ListItem(
                    selected = false,
                    onClick = {
                        safeBrowsing = !safeBrowsing
                        pool.setSafeBrowsing(safeBrowsing)
                    },
                    colors = TvFocus.listItemColors(),
                    scale = TvFocus.listItemScale(),
                    border = TvFocus.listItemBorder(),
                    headlineContent = { Text("Safe Browsing (per-WebView, default off)") },
                    supportingContent = {
                        Text(
                            "Applies to the live WebView immediately and to new WebViews. State before/after is logged (T-15 groundwork).",
                            fontSize = 11.sp,
                            color = LocalContentColor.current.copy(alpha = 0.75f),
                        )
                    },
                    trailingContent = { Switch(checked = safeBrowsing, onCheckedChange = null) },
                )
            }
            item {
                ListItem(
                    selected = false,
                    onClick = {
                        desktopUa = !desktopUa
                        settings.setDesktopUserAgent(desktopUa)
                        SessionLog.log(
                            "SETTING_CHANGED",
                            jsonObject(
                                "key" to SettingsStore.KEY_DESKTOP_UA,
                                "value" to desktopUa,
                                "ua" to if (desktopUa) WebViewPool.DESKTOP_USER_AGENT else "default(webview)",
                            ),
                        )
                        pool.currentWebView?.settings?.userAgentString =
                            if (desktopUa) WebViewPool.DESKTOP_USER_AGENT else null
                    },
                    colors = TvFocus.listItemColors(),
                    scale = TvFocus.listItemScale(),
                    border = TvFocus.listItemBorder(),
                    headlineContent = { Text("Desktop user agent") },
                    supportingContent = {
                        Text(
                            "Applied to the live WebView immediately and to new WebViews.",
                            fontSize = 11.sp,
                            color = LocalContentColor.current.copy(alpha = 0.75f),
                        )
                    },
                    trailingContent = { Switch(checked = desktopUa, onCheckedChange = null) },
                )
            }
            item {
                var standbyLabel by remember { mutableStateOf(settings.standbyMode()) }
                ListItem(
                    selected = false,
                    onClick = {
                        val next = when (standbyLabel) {
                            "prewarm" -> "mru"
                            "mru" -> "none"
                            else -> "prewarm"
                        }
                        standbyLabel = next
                        settings.setStandbyModeValue(next)
                        pool.setStandbyMode(StandbyMode.fromId(next) ?: StandbyMode.PREWARM, trigger = "settings")
                        SessionLog.log(
                            "SETTING_CHANGED",
                            jsonObject("key" to SettingsStore.KEY_STANDBY_MODE, "value" to next, "appliesOn" to "immediately (§5.3)"),
                        )
                    },
                    colors = TvFocus.listItemColors(),
                    scale = TvFocus.listItemScale(),
                    border = TvFocus.listItemBorder(),
                    headlineContent = { Text("Standby mode (T-05)") },
                    supportingContent = {
                        Text(
                            "Current: $standbyLabel — prewarm = blank warm WebView, MRU = 2nd tab stays live, none = active only. (§5.3)",
                            fontSize = 11.sp,
                            color = LocalContentColor.current.copy(alpha = 0.75f),
                        )
                    },
                )
            }
            item {
                var policy by remember { mutableStateOf(settings.popupPolicy()) }
                ListItem(
                    selected = false,
                    onClick = { policy = policy % 3 + 1; pool.setPopupPolicy(policy) },
                    colors = TvFocus.listItemColors(),
                    scale = TvFocus.listItemScale(), border = TvFocus.listItemBorder(),
                    headlineContent = { Text("Popup policy (M3a): $policy") },
                    supportingContent = {
                        Text(
                            "1 = transient third view; 2 = evict standby; 3 = transport-free new tab (§5.6)",
                            fontSize = 11.sp,
                            color = LocalContentColor.current.copy(alpha = 0.75f),
                        )
                    },
                )
            }
            item {
                var guardWindow by remember { mutableStateOf(settings.crashGuardWindowSeconds()) }
                ListItem(
                    selected = false,
                    onClick = {
                        guardWindow = when (guardWindow) {
                            30 -> 60
                            60 -> 120
                            else -> 30
                        }
                        settings.setCrashGuardWindowSeconds(guardWindow)
                        SessionLog.log(
                            "SETTING_CHANGED",
                            jsonObject(
                                "key" to SettingsStore.KEY_CRASH_GUARD_WINDOW,
                                "value" to guardWindow,
                                "appliesOn" to "next crash sequence (guard window is read at pool start)",
                            ),
                        )
                    },
                    colors = TvFocus.listItemColors(),
                    scale = TvFocus.listItemScale(),
                    border = TvFocus.listItemBorder(),
                    headlineContent = { Text("Crash-guard window") },
                    supportingContent = {
                        Text(
                            "Current: ${guardWindow}s — max 2 renderer recoveries inside the window; the 3rd crash shows the error page (§5.4)",
                            fontSize = 11.sp,
                            color = LocalContentColor.current.copy(alpha = 0.75f),
                        )
                    },
                )
            }
            item {
                ListItem(selected = false, onClick = { cursorEnabled = !cursorEnabled; pool.cursorLab.setEnabled(cursorEnabled) },
                    colors = TvFocus.listItemColors(), scale = TvFocus.listItemScale(), border = TvFocus.listItemBorder(),
                    headlineContent = { Text("Cursor: ${if (cursorEnabled) "on" else "off"}") },
                    supportingContent = { Text("Blue toggles above web content; Menu / long OK keep the HUD", fontSize = 11.sp) })
            }
            item {
                ListItem(selected = false, onClick = {
                    cursorMode = if (cursorMode == "synthetic_touch") "mouse_hover" else "synthetic_touch"
                    pool.cursorLab.setMode(cursorMode)
                }, colors = TvFocus.listItemColors(), scale = TvFocus.listItemScale(), border = TvFocus.listItemBorder(),
                    headlineContent = { Text("Cursor injection: $cursorMode") })
            }
            item {
                ListItem(selected = false, onClick = { testBlocklist = !testBlocklist; pool.setTestBlocklist(testBlocklist) },
                    colors = TvFocus.listItemColors(), scale = TvFocus.listItemScale(), border = TvFocus.listItemBorder(),
                    headlineContent = { Text("Test blocklist: ${if (testBlocklist) "on" else "off"}") },
                    supportingContent = { Text("OFF = plain-WebView P2 Turtlecute control. No real lists.", fontSize = 11.sp) })
            }
            item {
                ListItem(
                    selected = false,
                    onClick = { AppState.screen = Screen.Home },
                    colors = TvFocus.listItemColors(),
                    scale = TvFocus.listItemScale(),
                    border = TvFocus.listItemBorder(),
                    headlineContent = { Text("Back to Home") },
                )
            }
        }
    }
}
