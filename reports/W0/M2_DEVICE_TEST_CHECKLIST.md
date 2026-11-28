# W0 Harness M2 — Founder Device Test Checklist

| Field | Value |
|---|---|
| Owner | Lead Orchestrator (checklist). The founder runs the tests and owns the results |
| Build | **M2.1**: the PR #12 head **after** the Lead's F1–F5 fixes (`versionName 0.2.0-m2`, or higher). **Do not run this on an earlier M2 head:** `run-m2.sh` and `meminfo.sh` were broken there |
| Device | Haier MatrixTV CE (HRT56EU), Android 14, 32-bit, 1.4 GB, Bluetooth remote. Add more devices as rows later |
| Evidence folder | `reports/W0/logs/M2/<Device>_<shortSHA>/` |
| Statuses | PASS / FAIL / BLOCKED / NOT TESTED (AGENTS.md §6). **No guessed numbers.** If a value was not measured, write "not measured" |

> **Why the raw files matter this time.** M2 produces numbers: latency, memory, crash recovery. Without the log/zip files, the QA agent cannot check them, and they will stay **UNVERIFIED** in `validation-results.md`. Please upload at least the `m2-run-*` folder and the `w0logs` zips.

Hook commands below use `APP=dev.tvbrowse.w0harness`. In-process triggers use **broadcast**, and launch triggers use a **cold** `am start` (README §2.4.1):

```bash
APP=dev.tvbrowse.w0harness
HOOK="adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p $APP"
```

---

## 0. Setup

| # | Step | Result |
|---|---|---|
| 0.1 | Download the CI artifacts for the M2.1 head: `w0-harness-<sha>` (debug) and `w0-harness-bench-<sha>` (benchmark) | |
| 0.2 | Uninstall the old harness (signature change): `adb uninstall dev.tvbrowse.w0harness` and the same for `.alt` | |
| 0.3 | Install standard debug, alt debug and **standard bench** (`dev.tvbrowse.w0harness.bench`) | |
| 0.4 | **Force-stop other apps that use WebView** (YouTube, other browsers), so `sandboxed_process` belongs only to the harness | |
| 0.5 | TV Private DNS OFF (Settings → Network, if available); same Wi-Fi for all runs | |

## 1. T-18 — Cold start, representative build (NFR-03 target < 2 s)

| # | Step | Result |
|---|---|---|
| 1.1 | Bench ×5: `adb shell am force-stop $APP.bench; adb shell am start -W -n $APP.bench/dev.tvbrowse.w0harness.EntryActivity`. Record `TotalTime` each time | ___ / ___ / ___ / ___ / ___ ms |
| 1.2 | Debug ×5, same command with `$APP` (for comparison) | ___ / ___ / ___ / ___ / ___ ms |
| 1.3 | Bench Device Info → Export: `coldStartToFirstFrameMs`, `firstWebViewConstructorMs` | |

Pass/fail against NFR-03 is decided by the Lead/QA from the **bench** median. The harness has an EntryActivity trampoline that the product won't have, so this is an upper bound.

## 2. T-03 — Renderer-kill triggers work on this device

| # | Step | Expected log | Result |
|---|---|---|---|
| 2.1 | Open Wikipedia. Tests screen → `chrome://crash`, or `$HOOK -e w0h.action crash_active` | `RENDER_PROCESS_GONE didCrash=true` → `RECOVERY_COMPLETE`; the app stays open | |
| 2.2 | Wait 70 s. Tests → terminate renderer, or `$HOOK -e w0h.action terminate_renderer` | `didCrash=false` → `RECOVERY_COMPLETE` (if `WEB_VIEW_RENDERER_TERMINATE` is unsupported: logged and skipped, no crash) | |

## 3. P4 — Renderer crash with 2 live WebViews (FR-43). Pass: 0 app exits, both tabs restored

| # | Step | Result |
|---|---|---|
| 3.1 | Settings → Standby = **MRU** (or `$HOOK -e w0h.action set_standby -e w0h.value mru`) | |
| 3.2 | Open 2 tabs (Example.com, Wikipedia). HUD shows `Tabs 2/10 · 2 live` | |
| 3.3 | `adb shell "ps -A \| grep -i sandboxed"`: how many renderer processes? (1 = shared) | ___ |
| 3.4 | Crash the active tab (2.1). Did `RENDER_PROCESS_GONE` arrive for **both** WebViews, and were **both** recreated? App still open? | |
| 3.5 | Switch to the other tab: is its URL/history intact? | |
| 3.6 | Crash 3× within 60 s → the 3rd shows the **crash-guard error page** (D-pad dismissible), `CRASH_GUARD_TRIPPED` | |
| 3.7 | `PREVIOUS_SESSION_DIED` must **not** appear at the next launch (that would mean the app died) | |

## 4. T-05 — Standby A/B (input for Q-04; no pass threshold)

For each mode (**prewarm**, **mru**, **none**): open 3 tabs, then switch between them 5 times (Tabs screen, or `$HOOK -e w0h.action switch_tab -e w0h.value <id>`).

| Mode | `TAB_SWITCH_COMPLETE latencyMs` ×5 | `restoredVia` live/bundle | Memory (§5 method) |
|---|---|---|---|
| prewarm | | | |
| mru | | | |
| none | | | |

## 5. T-04 — Memory baseline (host + renderer; NFR-01 input, 1.4 GB data point)

Run `tools/meminfo.sh 5 12 $APP` in each state and keep the output files.

| State | Host PSS | Renderer PSS | Total |
|---|---|---|---|
| Home, no WebView page | | | |
| 1 page (Example.com) | | | |
| 1 heavy page (BBC News) | | | |
| 2 live (MRU) | | | |
| 10 tabs (≤2 live) | | | |

The NFR-01 limits apply to 2 GB (≤250 MB, 10 tabs idle) and 1 GB (≤300 MB peak) devices. This TV is 1.4 GB, so record the values; the QA agent interprets them. The full 30-minute **P3** session is optional here and comes later on 1 GB and 2 GB devices.

## 6. T-12 — Session restore after process death

| # | Step | Result |
|---|---|---|
| 6.1 | Open 2 tabs. In one, follow 2 links (history depth 3) | |
| 6.2 | Press HOME, then `adb shell am kill $APP` | |
| 6.3 | Open the app → "Restore session" appears, with focus on Restore | |
| 6.4 | Restore → both tabs back? `RESTORE_APPLIED` | |
| 6.5 | Back ×2 in the deep tab walks the old history (`STACK_NAV`) | |

## 7. P1 — Bluetooth remote sleep during fullscreen video (A-01 / FR-14)

Pass for FR-14 (Locked variant): **0/10 video drops**. Unlocked is expected to recreate; that is the A-01 reproduction.

| # | Step |
|---|---|
| 7.1 | Variant **Locked** (default). Open the bundled **video** test URL (added in M2.1, F5) → fullscreen → play |
| 7.2 | **Mark step** "remote idle start". Do not touch the remote for 5 min, until it sleeps |
| 7.3 | Press one D-pad key → **Mark step** "remote wake". Note: is the video still fullscreen and playing (yes/no)? |
| 7.4 | Repeat for **10 runs**. Then repeat 3 runs with **Unlocked** (Settings, or `--ez w0h.locked false` on a cold start) |

| Variant | Runs | Video dropped / exited fullscreen | `CONFIGURATION_CHANGED` seen | Activity recreated (`onCreate`) |
|---|---|---|---|---|
| Locked | 10 | __ / 10 | | |
| Unlocked | 3 | __ / 3 | | |

## 8. Not in M2 (do not test)

The popup lab (P8/T-06), service-worker probe and test blocklist (P7, P2 blocklist-on), Safe Browsing (P5/T-15) and the cursor are all M3. P2 can be re-run with the plain WebView once QA PR #11 is approved, using `adblock.turtlecute.org`.

## 9. Sending results

1. The `m2-run-<ts>/` folder from `tools/run-m2.sh $APP` (optional automated pass, run first), plus your own run.
2. Logs → **Export all** zip from standard and bench, and the `meminfo` txt files.
3. This checklist with the tables filled in (a short report like the M1 one is fine).
4. Send the zip in chat. The Lead files it under `reports/W0/logs/M2/<Device>_<sha>/`.
