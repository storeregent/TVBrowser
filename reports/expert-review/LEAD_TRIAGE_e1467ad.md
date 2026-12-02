# Lead Triage of the External Code Review (`e1467ad`)

**Source:** `CODE_REVIEW_e1467ad.md`.

**Method:** every claim was checked against `main` @ `e1467ad` source, CI evidence (runs 46658275687 / 46658292121), the a9227c5 device log and hierarchy dump (`reports/W0/logs/M3/Haier_MatrixTV_CE_a9227c5/codex-quick/`), and Chromium `FullScreenView.java` (main, read 2026-12-02).

**Status legend:**
- **Verified:** confirmed in code or evidence.
- **Partly:** the core point holds, but some detail is wrong or overstated.
- **Not supported:** contradicted by evidence.

## Summary

The review is **good quality and useful**. About 70% of it is fully verified. It found a real bug I and the agents missed: **fullscreen focus lands on Chromium's outer wrapper**, which explains the M2.8 device FAIL. It also found two real robustness bugs: renderer crash in fullscreen, and an IO-thread race.

**It does not explain the current device symptom.** On the local clip, M2.9 intercepts Left/Right in `Activity.dispatchKeyEvent` *before* any of the four cited causes apply, and CI shows that path working on the same fixture. So the device log (`fs-keys` Codex run) is still required before calling N5 fixed.

## Finding-by-finding

| # | Claim | Status | Evidence | Disposition |
|---|---|---|---|---|
| RC2 / 1c | `enterFullscreen` focuses the outer wrapper | **Verified, important** | `FULLSCREEN_SHOW viewClass=android.widget.FrameLayout` (device log). The device hierarchy shows wrapper FrameLayout → FrameLayout → FullScreenView (reported as `WebView`). M2.8 sets `view.isFocusable=true` and `view.requestFocus()` on the wrapper, so the wrapper takes focus. `FullScreenView.requestFocus()` (which calls `mAwViewMethods.requestFocus()`) and its `dispatchKeyEvent` are never reached. The M2.8 gate only checked `inCustom`, which the wrapper satisfies | **M2.10** |
| 1b | Fallback only when `found == false` | **Verified** | `FullscreenMediaController.useFallback = found == false`. An error with `found=true` shows "No video control" and does not fall back | **M2.10** |
| 1a | `mediaPlaybackRequiresUserGesture` → NotAllowedError | **Partly** | The setting is not changed (default true). But CI passed pause→play twice via `evaluateJavascript` after a user-gesture Play, so it is not universal. It may apply to sites that start without a gesture | M2.10: fall back on `NotAllowedError`. **Do not** flip the global autoplay policy in W0, because it changes ad/memory behaviour and invalidates comparisons. Autoplay policy is a W1 product decision |
| 1d | JS selector issues (paused filter, first video, `Infinity`) | **Partly** | The paused filter and first-in-DOM choice are real but affect only the no-`fullscreenElement` / multi-video cases. `Math.min(Infinity, t+10)` is still finite, so the live case is a minor clamp issue | M2.10 (small): rank by visible area + readyState; keep paused videos |
| 1e | Use YouTube `#movie_player` API | **Not adopted** | Site-specific hooks are a maintenance and policy risk. YouTube's UI listens to media events | W1 decision (site adapters), not W0 |
| RC2b | Up/Down trapped, no hold-to-scrub | **Partly** | Up/Down are passed through (to the wrongly focused wrapper, see RC2). Repeat consumption is deliberate | Fixed by RC2; hold-to-scrub is a W1 UX item |
| RC4a | Mobile UA → m.youtube.com, maybe CSS fullscreen without `onShowCustomView` | **Partly** | Desktop UA defaults to off (`SettingsStore.kt:29`), verified. "CSS fullscreen" is UNVERIFIED; the founder's Back exits YouTube fullscreen, which suggests real fullscreen | Device test with the desktop-UA setting ON vs OFF (no code) |
| 2 | Renderer crash in fullscreen leaves the overlay | **Verified** | `onRenderProcessGoneInternal` → `destroyAllLive`, with no `exitFullscreen` (WebViewPool ~l.861) | **M2.10** |
| 3 | IO-thread race on `live` / `prewarm` | **Verified** | `PopupLab.guard` → `log` → `pool.labLiveCount()` reads `live.size`/`prewarm` from `shouldInterceptRequest` | **M2.10** (small: volatile counter mirror) |
| 4 | `AppState` process-global stale state | **Verified (design)** | Same class of bug as R1. Partly mitigated per field | W1 architecture requirement (ViewModel/state owner). W0: no refactor |
| 5 | Main-thread disk I/O | **Verified** | `ExitMarker.kt:46` `f.readText()`; the JS asset is read per entry | W1 requirement; W0 low impact (T-18 is measured on the benchmark APK, so note it as a caveat) |
| 6 | `file://` in UrlNormalizer; file access default | **Partly** | `file://` accepted (verified). But `allowFileAccess` defaults to **false** for targetSdk ≥ 30 (target 36). `allowContentAccess` defaults to true | W1 security requirement (explicit hardening plus URL validation) |
| 7 | Fixtures in `src/main` and benchmark APK | **Verified** | `Thread.sleep(8000)` (WebViewPool l.1092), mp4, ADB hooks | W0 caveat: benchmark APK size includes ~1 MB of fixtures. W1: test-only source sets |
| 8 | Hidden-API reflection; `shutdown()` unused | **Verified / Partly** | Reflection exists but fails closed with a log (`non_SDK_setActionButton_unavailable`), so it is not silent | W1: no hidden APIs. W0: no action |
| 9 | "Zero tests" for JS / LocalMediaServer | **Partly** | `fullscreen-media.js` runs under Node in `tools/tests/test_m29.py`; `MediaRangeTest` covers the range parser. No controller, stream, ExitMarker or TabPersistence tests (verified) | M2.10: controller fallback tests. W1: test strategy |
| 10 | Empty root README / .gitignore; validation ledger ⏳ | **Verified** | 1-byte files. The ledger is ⏳ **by rule** (no fill without accepted evidence) | Root `.gitignore` added in this PR. The ledger backfill is a Lead task in the W0 final report |
| 11 | CI double build, `BUILD_TIME`, hardcoded counts | **Verified** | workflow l.94 and l.194–197; build.gradle l.113 | Low priority for W0; W1 CI design |

## Lead conclusions

1. **For W0:** one bounded task, **M2.10** (`prototype/handoffs/M2_10_ASSIGNMENT.md`), covering only the verified fullscreen and robustness bugs, plus self-diagnosing feedback so the founder's report alone shows the failure cause. No refactors.
2. **For W1:** findings 4, 5, 6, 7, 8 and 11 and the test strategy go into the expert-review input for the W1 architecture. They confirm the plan: **W1 is a fresh, architecture-first build, not a promotion of the harness.**
3. **Still required:** the founder's device log (`fs-keys`) to explain why the local clip fails on the TV while passing CI. M2.10 acceptance requires a device log, not only CI.

## Fix report "M2.9.2" (founder-shared, 2026-12-02): Lead verification

This report comes after two further investigations: a forensic report that over-claimed (it called H1 "proven" from simulated sample data, and wrongly stated that Back is handled only by Chromium) and a careful diagnostic-plan report. The fix report revises the ranking itself, using the founder's M2.7 statement that keys worked in fullscreen with cursor mode ON.

| Claim | Status | Note |
|---|---|---|
| A complete press reaching the activity is submitted correctly | **Verified** | Code `BrowserActivityBase.kt:586-596` plus CI outcomes |
| Four silent exits (orphan UP, canceled UP, no controller, closed controller) show nothing | **Verified** | This also corrects the Lead's earlier statement to the founder that a label "always" appears |
| A focused wrapper ViewGroup handles keys itself, so the native fallback never reaches FullScreenView | **Verified** | AOSP `ViewGroup.dispatchKeyEvent`; the `check-m28.py` false positive |
| Keys probably reach the activity on this TV (cursor mode worked) | **Hypothesis** | From a manual report only |
| TV root cause | **Unproven** | Candidates: wrong build or flavor installed; malformed press shape; owner JS returns nothing on WebView 157 |
| Patch A–D (router + pre-IME entry, focus, truthful label, build banner) | **Adopted** as M2.10 | Added: a Settings A/B for the entry point, so pre-IME's effect is observable; renderer-crash exit. The conditional JS-timeout fallback stays off until the TV shows that label |
