# W0 Harness Full Test Report — 254b46d

**Test date:** 2026-11-30 (Asia/Karachi)  
**Device:** Haier MatrixTV CE (`HRT56EU` / `deto`), Android 14 / SDK 34  
**Build:** `0.3.1-m2.4`, commit `254b46d`, activity variant `locked`  
**Status:** **PARTIAL — resumed after ADB reconnection.** The device-dependent browsing, P2, tabs, renderer crash/recovery, restore, and URL-entry checks below were completed where practical. Physical-remote and sustained 30-minute checks remain unrun; crash-loop guard did not produce a verified trip.

## Build and device

The user manually installed the APKs before the test. This test did not install or uninstall packages. Both package versions and on-screen build IDs were confirmed.

| Flavor | Package | Version | SHA-256 |
|---|---|---|---|
| Standard | `dev.tvbrowse.w0harness` | `0.3.1-m2.4` | `7D493846D1579945D531B604C42826B6F5F10486E6E33E94FBCA9EB253FE6B96` |
| Alt | `dev.tvbrowse.w0harness.alt` | `0.3.1-m2.4-alt` | `3CCB8BE8863053146C7FED0817EF39B5D605ECDF3E32E7E64C449C42DB52A9E1` |
| ZIP | `APKs/w0-harness-254b46d.zip` | — | `F3170DAA39321CA9987F9B9774854B45428746963FFBC89903D2CF25DFEE3F9E` |

| Device fact | Result |
|---|---|
| OS / security patch | Android 14 / SDK 34 / `2026-02-01` |
| Fingerprint | `Haier/HRT56EU/deto:14/UKNV.260302.001/14961061:user/release-keys` |
| Low-RAM flag / RAM | `false` / 1,414 MiB |
| ABI | `armeabi-v7a,armeabi`; `supported64BitAbis=[]` |
| WebView | `com.google.android.webview` 157.0.8103.50 |
| Multiprocess / renderer | `multiProcessEnabled=true`; separate `sandboxed_process` entries captured while pages were open |

## Checks completed on this build

| Checklist item | Result | Observation |
|---|---|---|
| Standard and alt launch | PASS | Both opened successfully and showed commit `254b46d`. |
| Example.com | PASS on both | Page rendered in each flavor. |
| Device Info export | PASS on both | JSON exports saved for standard and alt. Standard: Back counters `2/2`, cold start to first frame `5,643 ms`, first WebView constructor `882 ms`. Alt snapshot: Back counters `1/1`, cold start to first frame `5,427 ms`, first WebView constructor `734 ms`. These counters reflect when each export was taken. |
| T-18 standard cold starts | PASS | `am start -W` samples: 6,775; 6,889; 6,924; 6,910; 7,045 ms. Mean 6,909 ms; median 6,910 ms. |
| Wikipedia and D-pad link focus | PASS on both | D-pad visibly focused “English”; OK opened the English Wikipedia main page. |
| Back navigation | PARTIAL on both | First Back returned to Wikipedia portal; second returned to the prior Example.com page; third returned to harness Home. The pre-existing Example.com history added one step, so the simple two-press Home expectation was not met in this session. |
| Unexpected-exit / restore prompt | PASS (continued below) | A restore prompt appeared after deliberate force-stop; the resumed pass retrieved `PREVIOUS_SESSION_DIED`, `RESTORE_OFFERED`, and `RESTORE_APPLIED` evidence and confirmed restored content. |

## Resumed checks after device reconnect

The TV reappeared on ADB as `192.168.1.4` (wireless debugging port 5555 and TLS port 34357). Testing continued without installing or uninstalling either APK.

| Checklist item | Result | Observation |
|---|---|---|
| MDN, BBC, local data URL on standard | PASS (render/load) | This build's current log contains `PAGE_FINISHED` for MDN, BBC News, and the local `data:` page. Screenshots: `mdn.png`, `bbc.png`, `local-data.png`. |
| Home URL entry | PASS | Entered `example.com`; the HUD showed `https://example.com/` and the page rendered. Evidence: `home-url-entry-final.png`. |
| Wikipedia search keyboard and focus after keyboard close | PASS (alt); PARTIAL (standard) | Alt: opened English Wikipedia, typed `Android`, submitted, and saw the article; D-pad Down then focused the “Download the Wikipedia app” banner button. Standard: keyboard opened and accepted `Android`, but the search action did not navigate away from the main page during this run. Evidence: `alt-search-keyboard.png`, `alt-search-results.png`, `alt-search-focus-after.xml`, `standard-search-result-final.png`. |
| Menu key / HUD | PASS | Menu hid the HUD and a second Menu press restored it; accessibility hierarchy snapshots `hud-hidden.xml` / `hud-shown.xml`. |
| P2 reference (build uses Turtlecute, not d3ward) | PARTIAL / variable | The app URL was `https://adblock.turtlecute.org/`. Run 1 screenshot was taken before a score appeared; run 2 showed 26%; run 3 later showed 3% in the captured page hierarchy. Scores varied during the delayed page session; do not treat them as a stable browser score. Evidence: `p2-run1-later.png`, `p2-run2.png`, `p2-run3-late.png`, `home-before-guard3.xml`. |
| T-05 basic tabs | PASS (partial) | Tabs manager displayed `1/10 tabs · 2 live WebView(s) (max 2)`. `New tab` changed HUD to `Tabs 2/10 · 2 live`. Ten-tab cap, close, and live/stored accounting across ten tabs were not verified. Evidence: `tabs-screen-resumed.xml`, `tabs-after-new.xml`. |
| P4 renderer crash recovery | PASS | With a live page, `CRASH_TRIGGER` → `RENDER_PROCESS_GONE didCrash=true` → `RENDERER_RECOVERY_START` → `RECOVERY_COMPLETE` was logged; Example.com returned. Evidence in `w0logs-after-crash/`, screenshot `resumed-renderer-crash.png`. |
| P4 renderer termination (`didCrash=false`) | PASS (recovery observed) | `RENDERER_TERMINATE_REQUESTED`, `RENDER_PROCESS_GONE didCrash=false`, recovery start and completion were logged. Evidence in `w0logs-after-terminate/`. |
| P4 crash-loop guard | NOT VERIFIED | The guard demo caused a renderer crash and logged its “run this entry 3x quickly” hint, but repeats were not confirmed to occur within the 60-second window and no guard-trip event/screen was observed. No pass claimed. Evidence in `w0logs-final-crashloop/`. |
| T-12 session restore | PASS | After deliberate force-stop, the dialog offered two saved tabs and the last active RFC 2606 URL. Selecting Restore returned to that page. App log also contains `RESTORE_OFFERED` and `RESTORE_APPLIED`. Evidence: `restore-current.png`, `restore-accepted.png`, `w0logs-final/`. |
| Unexpected-exit detector | PASS (expected intervention) | Deliberate `am force-stop` was followed by `PREVIOUS_SESSION_DIED`; this was the planned force-stop, not an observed spontaneous crash. Evidence: `w0logs-final/`. |
| Back / clean exit observation | PARTIAL | Standard Back returned from pages to Home after WebView history was unwound; continuing Back brought the already-running alt task to foreground. The fixed “Wikipedia link → previous page → Home → clean app exit” sequence was not repeated end-to-end on both flavors in this resumed pass. |

## Not completed on `254b46d`

| Item | Status | Reason / remaining work |
|---|---|---|
| Wikipedia search results on standard flavor; D-pad link focus on MDN/BBC | PARTIAL | Standard keyboard opened and accepted text but the result did not load; post-keyboard focus passed on alt. MDN/BBC link-focus checks were not repeated. |
| Long-press OK HUD behavior | NOT RUN | Remote long press not tested. ADB's earlier `--longpress` attempt on an earlier build does not count for this build. |
| T-17 WebView-missing guard | NOT TESTED (per checklist) | Checklist says this is an emulator-only test and warns against disabling the TV's WebView. |
| P1 logger: activity variant, Mark step, 5–10 minute remote idle/wake, optional mouse/keyboard | NOT RUN / BLOCKED | No physical remote sleep/wake or attached peripheral action was performed; ADB key injection cannot validate hardware sleep/wake. |
| T-07 full Back sequence and clean exit on both flavors | PARTIAL | Existing standard and alt history sequences are documented above, but the exact four-step checklist and Device Info counters after that sequence were not repeated on both flavors during this resumed pass. |
| P1 remote sleep/wake and fullscreen video ×10 | NOT RUN | Requires physical remote sleep/wake and sustained fullscreen-video repetitions. ADB key injection is not equivalent to the TV remote. |
| M2 P3 30-minute LMK session / ten-tab workload | NOT RUN | Basic tab open/count was observed, but no ten-tab workload or 30-minute memory-pressure run was performed. |
| M2 P4 crash-loop guard | NOT VERIFIED | Renderer crashes and recovery were observed, but the 3-in-60-second guard trip itself was not evidenced. |
| M2 T-05 ten-tab accounting / close behavior | PARTIAL | Open tab and 2-live status observed; ten-stored cap, close operation, and standby/LRU accounting not tested. |
| Other M3 protocols (P5–P10) | NOT RUN | Require their specific proxy, participants, external test pages, or sustained media setup. |

Other M3 protocols (P5–P10) remain outside the device checks performed here; their proxy, participants, media, or controlled network conditions were not set up. The resumed device session remained online at `192.168.1.4` through final log capture.

## Evidence

Evidence directory: `reports/W0/logs/M2/Haier_MatrixTV_CE_254b46d/`

Key files: `device-facts.txt`, `cold-start-runs.txt`, `device_info_standard.json`, `device_info_alt.json`, `processes-webpage-active.txt`, standard/alt smoke, Wikipedia/D-pad/search/back-sequence captures, `home-url-entry-final.png`, `tabs-screen-resumed.xml`, `tabs-after-new.xml`, `resumed-renderer-crash.png`, `w0logs-after-crash/`, `w0logs-after-terminate/`, `restore-current.png`, `restore-accepted.png`, P2 captures, `w0logs-final/`, and `w0logs-standard-final-resumed/` / `w0logs-alt-final/`.
