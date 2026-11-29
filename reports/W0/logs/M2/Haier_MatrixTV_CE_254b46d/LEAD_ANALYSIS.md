# Device Run on `254b46d` (0.3.1-m2.4) — Lead Analysis

| Field | Value |
|---|---|
| Analysed by | Lead Orchestrator, 2026-11-30 |
| Build | `main` @ `254b46d` (merge of PR #19, M2.4). Standard `0.3.1-m2.4`, alt `0.3.1-m2.4-alt`; on-screen SHA confirmed |
| Source | `FOUNDER_REPORT.md`, a run by the founder's assistant (Codex) over **adb key injection**. Every key event in the logs has `deviceId=-1` (virtual), so **no physical-remote input** was recorded |
| Which checklist | In practice the **M2** checklist was repeated. The **M3a** checklist (`reports/W0/M3A_DEVICE_TEST_CHECKLIST.md`) was **not** run |
| Filing | The founder uploaded the files to `reports/W0/logs/M3a/Haier_MatrixTV_CE_<sha>/…`. The Lead moved them here (the path the report itself names). The duplicated `w0logs-*` folders are kept as uploaded |

## 1. Lead status by item

| Item | Report | Lead status | Basis |
|---|---|---|---|
| Launch, Example, Device Info export (both flavors) | PASS | **PASS** | Screenshots + JSON |
| MDN, BBC, data URL, Home URL entry | PASS | **PASS (render)** | `PAGE_FINISHED` in logs |
| Wikipedia D-pad link focus (both) | PASS | **PASS** | `PAGE_STARTED en.wikipedia.org/wiki/Main_Page` right after OK, on both flavors |
| Menu → HUD | PASS | **PASS** | `HUD_TOGGLED trigger=menu_key` ×2 |
| P4 `chrome://crash` recovery | PASS | **PASS (physical device, adb-driven)** | `RENDER_PROCESS_GONE didCrash=true` → `RECOVERY_COMPLETE` (20:33:14) |
| P4 terminate (`didCrash=false`) | PASS | **PASS (physical device, adb-driven)** | `RENDERER_TERMINATE_REQUESTED` → `didCrash=false` → `RECOVERY_COMPLETE` (20:34:34) |
| P4 crash-loop guard | NOT VERIFIED | **NOT TESTED (procedure)** | The log shows at most `crashesInWindow=2`: crashes at 20:43:26 and 20:44:02, then no 3rd. A third crash within 60 s was never delivered, so this is **not** evidence of a defect. Redo with the broadcast hook `crash_active` ×3 back-to-back (README §2.4.1) |
| T-12 restore | PASS | **PASS (adb-driven)** | `RESTORE_OFFERED` / `RESTORE_APPLIED` + screenshots. A manual restore with the remote is still owed (M2 checklist §6) |
| T-05 tabs | PASS (partial) | **PASS (basic)**; 10-tab cap / close / latency **NOT TESTED** | |
| T-07 Back | PARTIAL | **NOT TESTED as specified** | Extra history from earlier navigation. Repeat from a fresh launch |
| Wikipedia search (standard) | PARTIAL | **UNVERIFIED (procedure)** | Standard: the logged `ENTER` (20:58:37) came right after a `Free_content` link navigation, so focus was probably not in the search field. Alt: typing then submit opened `wiki/Android`. Both flavors share the M2.4 key code. **Recheck by hand** (see §2) |
| **T-18 cold start** | PASS | **NOT a T-18 result (debug build)** | `am start -W` on the **debug** standard APK: median 6,910 ms (M2 run on `d9f9ae6`: 6,987). The **bench** APK was again not installed. NFR-03 needs `.bench` |
| P2 Turtlecute (plain-WebView control) | PARTIAL / variable | **UNVERIFIED** | Screenshot `p2-run2.png` shows **26%**; run 3 showed 3%; run 1 had no score yet. A plain WebView with no blocker should score near 0%. The variation suggests runs were captured before the test finished, or network/DNS failures counted as "blocked". Needs 3 complete runs, each read only after the score is final, with the same Wi-Fi and Private DNS off |
| **M2.4 long-press OK (remote)** | NOT RUN | **NOT TESTED** | There is no `LONG_OK_DETECTED` event in any log |
| P1 sleep/wake + fullscreen video | NOT RUN | **NOT TESTED** | Needs the physical remote |
| P3 30-min / 10 tabs, T-04 meminfo | NOT RUN | **NOT TESTED** | |
| M3a: `run-m3.sh`, P8 popup lab, P5 airplane, T-15 Safe Browsing | not in report | **NOT TESTED** | |

## 2. Possible risk to recheck (M2.4)

Since M2.4, Browser OK/Enter DOWN is buffered and replayed on release. The logs do not show a failure, but the standard search case is unexplained. Founder check with the **remote and on-screen keyboard**, on both flavors:

1. Wikipedia: focus the search box, type a word, press the keyboard's Search/Enter.
2. Note whether the results open.

If standard fails and alt passes (or both fail), it goes to the Android agent as M2.5. Attach the Export-all zip; it records every key event.

## 3. Positive device facts added

- The renderer recovers from both crash and terminate on this 32-bit / 1.4 GB device in 130–150 ms (`RENDERER_RECOVERY_START` → `RECOVERY_COMPLETE`).
- Cold start on debug is stable at about 6.9 s across two builds (not representative of release).
- The alt flavor (Safe Browsing manifest opt-out) browses normally.
