# W0 Harness Quick Test Report — A–F

**Test date:** 2026-11-30 (Asia/Karachi)  
**Device:** Haier MatrixTV CE (`HRT56EU` / `deto`), Android 14 / SDK 34  
**Installed build tested:** `0.4.2-m2.6.2`, commit `a9227c5`, standard flavor, locked activity  
**ADB:** TV online over wireless debugging. No APK was installed or removed for this run.

## Results

| # | Result | Observed behavior |
|---|---|---|
| A — P1 fullscreen video | **PARTIAL / playback failed** | Bundled video page opened and the fullscreen container appeared (`FULLSCREEN_SHOW` in app log). The player stayed at `0:00`; its accessibility tree displayed `Unable to play media.` The MP4 URL did finish loading according to `PAGE_FINISHED`, but playback was not observed. Fullscreen screenshot: `quick-p1-fullscreen.png`; page/player screenshots: `quick-p1-page.png`, `quick-p1-playing.png`; hierarchy: `p1-fullscreen-hierarchy.xml`. |
| B — 5-minute idle, Locked ×10 / Unlocked ×3 | **BLOCKED — not run** | The prerequisite video playback did not work, so the stop/resume repetitions would not test the requested behavior. No 5-minute remote-idle interval or 10/3 repetitions are claimed. This pass did not simulate a physical remote with ADB key injection. |
| C — Back → Home → another site | **PASS** | Opened Example.com, pressed Back to Home, then opened Wikipedia. The immediate capture showed `Loading www.wikipedia.org…`; the old Example.com page was not visible during that transition. Wikipedia loaded afterward. Evidence: `C-example-loading.png`, `C-wiki-loading.png`, `C-wiki-loaded.png`. |
| D — YouTube then Turtlecute | **PARTIAL** | YouTube navigated to `https://m.youtube.com/` but still showed a loading skeleton after 12 seconds, so full YouTube load was not confirmed. Turtlecute then opened at `https://adblock.turtlecute.org/` and displayed its “Ad Blocker Test” page. No app error screen or error code appeared. Evidence: `D-youtube.png`, `quick-turtlecute-1.png`. |
| E — Error-screen focus / Retry / Home / Show page | **N/A** | No app error screen appeared for Turtlecute, so there was no Retry or Show page control to inspect. The page opened directly. |
| F — Turtlecute full test ×2 and percentages | **PARTIAL — no percentage reported** | Initial run and the page’s Re-test action were each allowed 30+ seconds. The page displayed its result area, but `Total` and the green/red count values remained blank; no percentage was visible in either capture. Score: **N/A for both runs**, not zero. Evidence: `quick-turtlecute-1-scrolled.png`, `turtlecute-retest-2-top.png`, `turtlecute-retest-2-scrolled.png`. |

## Evidence and notes

Evidence directory: `reports/W0/logs/M3/Haier_MatrixTV_CE_a9227c5/codex-quick/` (moved here by the Lead; the original upload pointed at the 254b46d folder in error)

The current app log is in `w0logs-quick-a9227c5/`. It records page-finished events for the bundled MP4, Turtlecute, and YouTube URLs, along with fullscreen show/hide events. The video's external media URL reached `PAGE_FINISHED`; the player still did not advance from 0:00 in the observed UI.

The app version was checked on the TV during this pass: version code 8, version name `0.4.2-m2.6.2`. This differs from the `254b46d` build in the previous report, so these quick-test results apply to `a9227c5` only.
