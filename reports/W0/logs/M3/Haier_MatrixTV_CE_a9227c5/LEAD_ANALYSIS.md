# Lead Analysis: Codex quick run A–F on `a9227c5` (M2.6.2)

| Field | Value |
|---|---|
| Evidence | `codex-quick/CODEX_QUICK_REPORT.md`, screenshots/XML, `codex-quick/w0logs-quick-a9227c5/w0h_Haier-MatrixTV-CE_20261130-195535.jsonl` (736 events, session `s-2f4413d4`) |
| Device / build | Haier MatrixTV CE, Android 14, WebView 157.0.8103.50. `0.4.2-m2.6.2` / `a9227c5`, standard, Locked |
| Founder | First reported "perfect"; after reinstalling, he reported issues. **The earlier "perfect" is withdrawn** (see `FOUNDER_REPORT.md`) |

## Codex results

| # | Result | Lead status |
|---|---|---|
| A: P1 video plays + fullscreen | Fullscreen container OK (`FULLSCREEN_SHOW`), but the player stays at 0:00 with "Unable to play media" | **FAIL** |
| B: idle ×10 / ×3 | Not run (A failed) | **BLOCKED** |
| C: no stale page between sites | "Loading www.wikipedia.org…" shown, old page not visible | **PASS** (physical device, adb-driven) |
| D: YouTube / Turtlecute load | YouTube stuck on a grey skeleton; Turtlecute page opens | **FAIL** (YouTube) |
| E: error panel focus | No error panel appeared | **NOT TESTED** (no trigger) |
| F: Turtlecute score ×2 | "Total" and the counts stay blank on both runs | **FAIL** (no score) |

## Root cause R1 (confirmed from code + log): JS timers stay paused globally after an in-process relaunch

`WebView.pauseTimers()` / `resumeTimers()` act on **all WebViews in the process**, but they must be called through a WebView instance.
- `WebViewPool.onActivityStopped()` pauses through `live.values` / `prewarm`.
- `onActivityResumed()` resumes **only through the same, now-empty collections**.

When the activity finishes (Back from Home) while the process stays alive, the next launch creates a **new** `WebViewPool` with no WebViews. The resume loop then runs over nothing, and the log still says `WEBVIEW_TIMERS_RESUMED`. Every WebView created later in that process has **paused JS timers and layout**.

Log proof (same process, same session `s-2f4413d4`):

```
14:56:49.450 WEBVIEW_TIMERS_PAUSED   (activity stopped) → ACTIVITY_DESTROY isFinishing=true → WEBVIEW_DESTROY (0 live)
14:56:52.054 WEBVIEW_TIMERS_RESUMED  (new activity; live = 0, prewarm not yet created → no resumeTimers() call)
14:57:00.615 WEBVIEW_CREATED tab 2   → MP4, Turtlecute: no playback / no score
15:08:16.998 WEBVIEW_TIMERS_PAUSED   → destroy → 15:09:10.798 RESUMED (again no instance)
15:11:19.193 WEBVIEW_CREATED tab 3   → m2-video.html "Unable to play media", YouTube skeleton
```

Before the first exit (14:56:08–14:56:45), Example, Wikipedia, MDN and BBC all committed and rendered normally.

**This explains D (YouTube skeleton never hydrates) and F (Turtlecute never finishes; it is timer-driven). It likely explains A as well.**

- **Introduced in:** M2 §5.3 (C-15 "global pauseTimers"). It is present in every build since M2.
- **Impact on earlier evidence:** any device result taken after a Back-exit and relaunch without process death is suspect. That includes the earlier Turtlecute numbers (26% / 3% on `254b46d`, 8% on `671c6b4`). **They are discarded** as P2 evidence until re-measured on a fresh process.
- **W1 lesson:** timer pause/resume must be owned at **process level** (a single owner with a paused flag, applied to the first WebView created), never per activity or pool. This goes to the expert review and to TECH_SPEC v1.3 as a change request (C-15).

## Secondary hypothesis H2 (UNVERIFIED): video codec

The Internet Archive file is named `..._720p_surround.mp4`. If its audio is AC-3 / 5.1, Chromium WebView cannot decode it and would report "Unable to play media" even with timers running. CI verified only HTTP 200 + `video/mp4`, not the codecs.

M2.7 adds `video.error` / `canPlayType` logging and a bundled H.264 + AAC local clip, so P1 no longer depends on an external file's codec or the network.

## Other observations

- `NON_LOCAL_REQUEST` 174: normal browsing traffic (blocklist OFF).
- The "Access to image android-webview-video-poster…" console error is WebView's default poster, harmless noise.
- Network is slow on this TV: commit took 9.1 s for MDN and 16.9 s for Turtlecute. A 12 s wait is not enough to judge YouTube; use ≥60 s after the fix.

## Next

M2.7 (Backup): `prototype/handoffs/M2_7_ASSIGNMENT.md`. Then rerun A–F on a **fresh process**, plus a deliberate exit → relaunch → Turtlecute check to prove R1 is fixed.
