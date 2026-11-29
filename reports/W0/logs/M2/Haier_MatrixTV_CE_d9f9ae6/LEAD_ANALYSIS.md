# M2 Device Run (partial) — Lead Analysis (Haier MatrixTV CE, build `d9f9ae6`)

| Field | Value |
|---|---|
| Analysed by | Lead Orchestrator, 2026-11-29 |
| Build | `v0.2.0-m2`, `main` @ `d9f9ae6` (merge of PR #14, M2.2). The main CI run 46239956681 is green (build + emulator) |
| Source | `FOUNDER_REPORT.md`: a run by the founder's assistant ("Codex") over **adb key injection**. The physical remote was **not** used in this run |
| Checklist | `reports/W0/M2_DEVICE_TEST_CHECKLIST.md` |
| Evidence filed here | Report, `cold-start-runs.txt`, `device-facts.txt`, `device_info_standard.json`, 15 screenshots |
| Evidence **not** received | `w0logs-standard-final/`, `w0logs-standard-latest/`, `w0logs-alt/` (JSONL logs), and most screenshots named in the report (`renderer-crash-*.png`, `session-restore.png`, `m2-*.png`, `p2-run1.png`, `hud-*.png`, …). `alt-example.png` was byte-identical to `example-loaded.png`, so it was not filed as separate alt evidence |

> **Evidence level.** These are physical-device results, adb-driven and reported by the founder. Log-dependent claims (crash-recovery event sequence, `PAGE_FINISHED` on alt) stay **UNVERIFIED** until the JSONL logs are filed. Screenshots *do* show: Home on both flavors at `d9f9ae6`, Device Info + export, Restore offer, pages rendered, and the Tests screen.

## 1. Status by checklist section

| § | Test | Lead status | Note |
|---|---|---|---|
| 0 | Install standard + alt (uninstall first) | **PASS** | Wireless adb was slow and dropped twice. This is host/network, not the app |
| 0 | Install **bench** (`.bench`) | **NOT DONE** | The bench APK was not installed, so §1 could not be done as written |
| 1 | **T-18 cold start** | **MEASURED on debug only, NOT the representative number** | Debug `am start -W`: 7,170 / 7,026 / 6,789 / 6,862 / 6,987 ms (median **6,987**). The report says "PASS", but there is no pass criterion for a debug build; the NFR-03 (<2 s) comparison needs the **bench** build. `coldStartToFirstFrameMs=5428`, `firstWebViewConstructorMs=1139` (M1.1: 742; probably the default *prewarm* standby WebView constructed at start, **UNVERIFIED**) |
| T-01/T-02 | Device Info + export | **PASS** | `multiProcessEnabled=true`, `supported64BitAbis=[]`, `totalMemMb=1414`, `memoryClassMb=128` / `largeMemoryClassMb=224`, `availMemMb=529`. Feature matrix: everything **true** except `REQUESTED_WITH_HEADER_ALLOW_LIST`, including `WEB_VIEW_RENDERER_TERMINATE`, `SERVICE_WORKER_*`, `DOCUMENT_START_SCRIPT`, `MULTI_PROFILE`, `SAVE_STATE`. Display 1080p60, HDR types 2/3. A renderer PID is empty at Home (expected; no live page) |
| 2 | T-03 `chrome://crash` | **PASS (report; log UNVERIFIED)** | The first attempt correctly logged `CRASH_TRIGGER_SKIPPED reason=no live WebView`. The second attempt, with a page open, reported `RENDER_PROCESS_GONE didCrash=true` → `RECOVERY_COMPLETE` → page reloaded |
| 2 | T-03 terminate (`didCrash=false`) | **NOT TESTED** | `WEB_VIEW_RENDERER_TERMINATE` is supported on this device, so it *can* be run |
| 3 | P4 two live WebViews + crash; crash-loop guard | **NOT TESTED** | The HUD shows `Tabs 1/10 · 2 live` (active + prewarm standby, matching FR-11). Standby=MRU with 2 real pages and the 3-crash guard were not run |
| 4 | T-05 standby A/B latencies | **NOT TESTED** | Only basic open/switch was done; no `latencyMs` table |
| 5 | T-04 memory (meminfo.sh) | **NOT TESTED** | |
| 6 | **T-12 session restore** | **PASS (UI; screenshot)** | `current.png` shows the "Restore session?" dialog, with focus on **Restore** and the saved IANA tab. Restoring returned to the IANA page (report). A full history walk (Back ×2, `STACK_NAV`) was not done |
| 7 | **P1** BT remote + fullscreen video | **NOT TESTED** | Needs the physical remote |
| — | Browsing render (Example, Wikipedia, MDN, BBC, data URL) | **PASS (render)** | D-pad link focus and search were not re-run on this build (they passed on M1.1) |
| — | Home URL entry, Menu-key HUD | **PASS** | |
| — | Long-press OK → HUD | **adb FAIL (known limitation)** | The same as M1.1, where the physical remote **passed**. Not a defect |
| — | T-07 Back sequence | **NOT TESTED on this build** | It passed on M1.1 (`cb73e80`). Counters are 1/1 here |
| — | P2 | **NOT VALID** | Codex used the old **d3ward** entry (archived). P2 now uses **`https://adblock.turtlecute.org`** (PR #11 merged) plus the plain-WebView control. The test-URL list still shows d3ward (fix pending, see §3) |
| — | Misdirected navigation (IANA/BBC pages) | **Test-driver issue** | Codex counted D-pad presses, and focus landed on the wrong item or link (e.g. the IANA link inside example.com). Use the **adb hooks** (`w0h.url`, `open_tab`, `switch_tab`, …) or `tools/run-m2.sh` instead of counted key presses |

## 2. New facts worth keeping

- **Feature matrix (T-02) on a 2026 Google TV, Android 14, WebView 157:** every TECH_SPEC-relevant WebView feature is available except `REQUESTED_WITH_HEADER_ALLOW_LIST`. Relevant to the ad-block (`shouldInterceptRequest`) and SW interception plans (P7).
- **Per-app heap class:** 128 MB (large 224 MB) on 1.4 GB. With about 529 MB free at idle, the NFR-01 budget matters on this class of device.
- **Input devices:** "HaierTV-RC Consumer Control" is reported `isExternal=false`, and a `virtual-remote` is reported `isExternal=true`. Whether the Bluetooth remote's sleep/wake changes the input configuration is exactly what **P1** must show.

## 3. Next steps

| # | Action | Owner |
|---|---|---|
| 1 | Install `w0-harness-bench-d9f9ae6` → **5× cold start on `.bench`** (checklist §1) | Founder / Codex |
| 2 | Finish the M2 checklist with **adb hooks / `run-m2.sh`**, not counted D-pad presses: §2 terminate, §3 P4 (MRU + 3-crash guard), §4 T-05 latencies, §5 meminfo | Founder / Codex |
| 3 | **Physical remote:** P1 (§7, Locked ×10 + Unlocked ×3, bundled Big Buck Bunny video) and one manual Restore | Founder |
| 4 | P2: 3 runs on `adblock.turtlecute.org` (type the URL), plain-WebView control, record the Turtlecute commit | Founder / Codex |
| 5 | Upload the **w0logs JSONL** folders and Export-all zips | Founder |
| 6 | Small harness follow-up: replace the d3ward test URL with `adblock.turtlecute.org` (N4) | Android agent |
