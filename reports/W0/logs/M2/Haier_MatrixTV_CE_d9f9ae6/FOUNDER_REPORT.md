# W0 Harness M2 — Founder Device Test Report (Build d9f9ae6)

**Run date:** 2026-11-29 (Asia/Karachi)  
**Tester:** Codex over ADB  
**Build:** `v0.2.0-m2`, commit `d9f9ae6`, activity variant `locked`  
**Device:** Haier MatrixTV CE (`HRT56EU`, Android 14 / SDK 34)  
**Overall result:** Both M2 APK flavours installed and launched. Standard and alt cold-start/home and Example.com smoke checks passed. Standard M2 tab open/switch, renderer crash recovery, and session restore were observed. This is a partial M2 run: renderer termination, crash-loop guard, long LMK/video runs, physical remote tests, and the rest of the M1 browsing matrix were not completed in this session.

## Build under test

Latest download: `APKs/Zip File/w0-harness-d9f9ae6.zip`; extracted APKs under `APKs/d9f9ae6/`. The ZIP contents match the APKs staged directly under `APKs/standard/debug` and `APKs/alt/debug`.

| Flavor | Package | Version | Install | SHA-256 |
|---|---|---|---|---|
| Standard | `dev.tvbrowse.w0harness` | `0.2.0-m2` | PASS | `F88DBFA69239963007DDD62FDFD53289A72FDBAD0B518C1C39E86C097879E9F7` |
| Alt | `dev.tvbrowse.w0harness.alt` | `0.2.0-m2-alt` | PASS | `917480061C7A68630EC488EC883FDDF140053C9A0613896D7DB78D823A05DA6C` |

Both prior debug packages were uninstalled before installing this new build because debug signing keys change between builds. The APK transfer over wireless ADB was unusually slow and the legacy/TLS ADB transports went offline during the run; restarting the host ADB server and reconnecting restored the device. Both installs completed successfully.

## Device profile

| Field | Observed value |
|---|---|
| Android | 14 / SDK 34; security patch `2026-02-01` |
| Build fingerprint | `Haier/HRT56EU/deto:14/UKNV.260302.001/14961061:user/release-keys` |
| Low RAM device | `false` |
| Total RAM | 1,414 MiB (`SESSION_HEADER`) |
| ABI list | `armeabi-v7a,armeabi`; no 64-bit ABI (32-bit userspace) |
| WebView | `com.google.android.webview` 157.0.8103.50, version code 810305000 |
| WebView multiprocess | `true` (`dumpsys webviewupdate`) |
| Renderer process | A `com.google.android.webview:sandboxed_process0` process appeared while a page was open. |

The captured facts are in `device-facts.txt`.

## Results

| Area | Result | Evidence / notes |
|---|---|---|
| Install and launch — standard | PASS | Standard home screen identified `v0.2.0-m2`, `standard`, `d9f9ae6`; package version verified. |
| Install and launch — alt | PASS | Alt home screen identified `v0.2.0-m2-alt`, `alt`, `d9f9ae6`; package version verified. |
| Example.com smoke — standard | PASS | Example.com rendered and `PAGE_FINISHED` was logged. |
| Example.com smoke — alt | PASS | Example.com rendered; alt log includes `PAGE_FINISHED`. |
| Wikipedia | PASS (load only) | Wikipedia portal rendered. D-pad link/search behavior was not repeated on this build. |
| T-18 cold start — standard | PASS | Five `am start -W` samples: 7,170, 7,026, 6,789, 6,862, 6,987 ms; mean 6,967 ms, median 6,987 ms. Device Info reports `coldStartToFirstFrameMs=5428` and `firstWebViewConstructorMs=1139`. See `cold-start-runs.txt` and `device_info_standard.json`. |
| T-01/T-02 Device Info | PASS (standard) | Opened Device Info and exported `device_info_standard.json`. It reports `isLowRamDevice=false`, `totalMemMb=1414`, `supported64BitAbis=[]`, WebView multiprocess `true`, and standard Back counters `1 / 1`. A separate active-page process snapshot showed a sandboxed renderer. |
| M2 P3 / T-05 tabs | PASS (basic open/switch) | New-tab and switch-to-tab controls exercised on standard. HUD showed `Tabs 1/10 · 2 live`; screenshots and session events are included. Ten-tab cap, close-tab, stored-tab accounting, and 30-minute memory pressure were not exercised. |
| M2 P4 renderer crash recovery | PASS | With Example.com loaded and a live WebView, logs show `CRASH_TRIGGER`, `RENDER_PROCESS_GONE` (`didCrash=true`), `RENDERER_RECOVERY_START`, `RECOVERY_COMPLETE`, followed by `PAGE_FINISHED` for Example.com. Screenshot shows the page rendered after recovery. |
| M2 P4 `didCrash()==false` terminate control | NOT RUN | Control selection was not confirmed in logs; no pass is claimed. |
| M2 crash-loop guard | NOT RUN | The three-crash guard was not exercised. |
| M2 T-12 session restore | PASS (observed UI) | Restore prompt showed one saved IANA tab; selecting Restore returned to the IANA page. Screenshot is included. |
| Unexpected-exit detector | OBSERVED | `PREVIOUS_SESSION_DIED` appears after sessions ended during deliberate force-stop/relaunch and app switching for cold-start tests. This is expected detector behavior from those interventions, not evidence of an unprompted crash. |
| Bundled browsing pages | PASS (load/render) | Example.com, Wikipedia, MDN, BBC News, and local data URL all rendered on standard. Screenshots are included. D-pad link focus and Wikipedia search keyboard were not rechecked. |
| M1 T-07 Back sequence | NOT RUN (dedicated sequence) | The standard Back counter in Device Info is `1 / 1`, but the full “open Wikipedia link → previous page → Home” sequence was not verified on both flavours for this build. |
| Home URL entry | PASS | Typed `https://example.com` into the Home URL field, submitted it, and saw Example.com render. |
| Menu key / HUD | PASS | Menu key hid the HUD and a second press showed it again. |
| Long-press OK / HUD | FAIL (ADB-injected attempt) | `adb shell input keyevent --longpress 66` left the HUD visible. The physical remote long-press path was not tested. |
| P2 d3ward reference | N/A (site archived) | One valid run loaded the project archived notice; no score was available. A repeat attempt lost Home focus and opened BBC articles, so those screenshots are not counted as P2 runs. |
| P1 remote sleep/wake and fullscreen video | NOT RUN | Requires physical remote sleep/wake and a sustained fullscreen video session. |
| M3 modules (P5/P7/P8 etc.) | OUT OF SCOPE | These modules are disabled in this M2 build. |

### Crash-test note

The first attempt to launch `chrome://crash` happened before a WebView existed and logged `CRASH_TRIGGER_SKIPPED` (`reason=no live WebView`). I then opened Example.com and repeated the crash test. The second attempt produced the recovery event sequence above and returned to the page; only that second attempt is counted as PASS.

The three P2 screenshots were not all valid repetitions: only `p2-run1.png` shows d3ward. The other two are BBC article pages caused by navigation focus landing on the wrong list item; they are excluded from P2 results. Two earlier navigation attempts also landed on IANA rather than the target site; those screenshots are named `*-selection-misdirected-iana.png`.

## Evidence

Evidence folder: `reports/W0/logs/M2/Haier_MatrixTV_CE_d9f9ae6/`

- Build/device: `home-standard.png`, `alt-smoke.png`, `device-facts.txt`, `device-info-screen.png`, `device-info-exported.png`, `device_info_standard.json`
- Cold starts: `cold-start-runs.txt`
- Browsing: `example-loaded.png`, `alt-example.png`, `wikipedia.png`, `mdn-retest.png`, `bbc-retest.png`, `local-data.png`
- Home URL and HUD: `url-entry-typed.png`, `url-entry-page.png`, `hud-menu-hidden.png`, `hud-menu-shown.png`, `hud-long-ok.png`
- P2 reference: `p2-run1.png` (valid archived notice; no score)
- Tabs: `m2-new-tab.png`, `m2-switch-tab-focus.png`, `m2-switch-tab1.png`, `m2-tabs-manager.png`
- Crash recovery: `renderer-crash-live.png`, `renderer-crash-result.png`, `w0logs-standard-latest/`
- Restore: `session-restore.png`
- Raw app logs: `w0logs-standard-final/` and `w0logs-alt/`
- UI test inventory: `tests-screen.png`, `tests-screen-lower.png`, `tests-screen-lower2.png`, `tests-screen-lower3.png`

**Next useful run:** complete the 30-minute P3 scripted memory session, exercise terminate-renderer and crash-loop guard with a live WebView, then rerun the outstanding M1 browsing/remote checks on this exact build.
