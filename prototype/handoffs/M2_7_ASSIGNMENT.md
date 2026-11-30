# W0 Harness M2.7 Assignment (Lead → Backup Android agent)

| Field | Value |
|---|---|
| Base | `main` (includes `a9227c5`, M2.6.2) |
| Source | `reports/W0/logs/M3/Haier_MatrixTV_CE_a9227c5/LEAD_ANALYSIS.md` (R1 confirmed, H2 unverified) |
| Scope | `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml` only |
| Budget | 1.5 h / 4 CI runs. S1–S5 from `prototype/BACKUP_AGENT_PROTOCOL.md` apply |
| PR title | `W0 harness M2.7: process-level WebView timers + bundled P1 clip + media diagnostics` |
| Version | `0.4.3-m2.7` (code 9) |

## Items

1. **R1: process-level timer ownership (blocking defect).**
   - Add a process-level owner (for example `WebViewTimers` in `HarnessApplication` scope) with `paused: Boolean`.
   - `pause(via)`: call `pauseTimers()` through any available WebView and set `paused = true`. If no instance exists, record a pending pause.
   - `resume(via)`: if any WebView exists, call `resumeTimers()` and clear the flag. Otherwise keep the flag and apply `resumeTimers()` **to the first WebView created** (`createWebView` and `ensurePrewarm`), but only while an activity is resumed.
   - Logs must tell the truth: `WEBVIEW_TIMERS {action: pause|resume, applied: true|false, via, liveInstances}`. Never log "resumed" when nothing was called.
   - Optional: skip the pause when `isFinishing` (the activity's WebViews are being destroyed anyway). The flag logic must still be correct in all cases.
   - JVM tests for the pure state machine:
     - pause with live → resume with live;
     - pause → destroy all → new activity resume with 0 live → first create applies resume;
     - pause with 0 live;
     - double resume.

2. **Emulator gate (blocking): in-process relaunch.**
   - Add an asset `m27/timer.html` whose `setTimeout(…, 500)` logs `M27_TIMER_FIRED`, plus a `requestAnimationFrame` tick.
   - Steps: fresh launch → open the page → `M27_TIMER_FIRED` → Back to Home → Back (activity finish) → verify the **same PID** → relaunch → open the page again.
   - Assert `M27_TIMER_FIRED` within 5 s and `WEBVIEW_TIMERS applied=true`.
   - The gate must FAIL on the current main (show this in the first run or in a host simulation).

3. **P1 bundled clip (removes H2 and the network dependency).**
   - Add a small **locally generated** H.264 (baseline/main) + AAC-LC MP4: 20–30 s, ≤3 MB, a test pattern with a running timer and a tone. Generate it with `imageio-ffmpeg` (PyPI) `testsrc2` + `sine`, so there is no third-party licence. Commit the asset and the generation command.
   - Add `m27/video-local.html`: Fullscreen button first, `<video loop>` on the local clip.
   - Tests entry **"P1 fullscreen video (local clip)"**. Keep the Internet Archive page as **"P1 video (network)"**.
   - Both pages log `M27_VIDEO {event: playing|timeupdate(1/5s)|error, code, currentTime}` and, on load, `canPlayType` for `avc1.42E01E,mp4a.40.2`, `ac-3`, `ec-3`.
   - Emulator check (advisory only, swiftshader): the local clip reaches `playing` and `currentTime` > 2 s.

4. **Diagnostics.** Log `WEBVIEW_PROCESS {pid, activityInstance}` on activity create, so device logs show in-process relaunches.

## Rules

- All existing blocking gates stay green on **both** the push and PR runs at the final head.
- No physical-device claims; emulator evidence is labelled as such.
- AGENTS.md §9 report in the PR body. **Do not merge.** The founder merges after the Lead review.
