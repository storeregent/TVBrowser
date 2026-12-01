# W0 Harness M2.10 Assignment (Lead → Backup Android agent)

| Field | Value |
|---|---|
| Base | `main` @ `e1467ad` (M2.9.1) |
| Source | `reports/expert-review/LEAD_TRIAGE_e1467ad.md` (verified findings only) + founder device report (fullscreen keys still fail on the TV) |
| Scope | `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml` only |
| Budget | 1.5 h / 4 CI runs. S1–S5 apply |
| PR title | `W0 harness M2.10: fullscreen focus on FullScreenView, error fallback, crash exit, diagnostics` |
| Version | `0.4.7-m2.10` (code 13) |

## Required

1. **Focus the real Chromium view (triage RC2).**
   - The custom view from `onShowCustomView` is a wrapper FrameLayout; Chromium's `FullScreenView` is a descendant.
   - Do **not** make the wrapper focusable.
   - Find the deepest focusable descendant (expected `FullScreenView`), `requestFocus()` it, and log `FULLSCREEN_FOCUS {target class, depth, hasFocus}`.
   - `dispatchContentKey` must deliver to the focused view's hierarchy so that `FullScreenView.dispatchKeyEvent` runs.
   - Cite `FullScreenView.java` (`requestFocus` → `mAwViewMethods.requestFocus()`).
   - Gate: the focused class must **not** be the wrapper. Fail-first on `e1467ad` once (one-time evidence, no recurring control).
2. **Fallback on error (triage 1b/1a).** If `found=true` but `error` is `NotAllowedError`, `play_timeout`, `js_timeout` or `js_result_unavailable`, replay the original key pair natively (as for `found=false`) and log `fallback=true, reason`. Do **not** change `mediaPlaybackRequiresUserGesture`.
3. **Target selection (triage 1d).** Prefer `document.fullscreenElement` (video, or the descendant video with the largest visible area and the highest readyState). Otherwise use the largest visible video, **paused included**. Extend the Node tests.
4. **Renderer crash in fullscreen (triage 2).** Call `fullscreenHost?.exitFullscreen()` first in `onRenderProcessGoneInternal`, and in `destroyAllLive` when the owner is destroyed. Close the controller. Extend the existing B3 crash path with a fullscreen variant if feasible within budget; otherwise add a unit-level test and report it.
5. **IO-thread race (triage 3).** `labLiveCount()` must not read `live` / `prewarm` off the UI thread: keep a `@Volatile`/atomic mirror updated on the UI thread.
6. **Self-diagnosing feedback (device evidence without adb).**
   - On every fullscreen key the harness handles, the native label shows the short reason, for example: `+10 s`, `Paused`, `No video (fallback)`, `Error: NotAllowedError`, `Error: js_result_unavailable`.
   - Also show a tiny persistent corner tag in fullscreen: `keys→app ✓` after the first key reaches `Activity.dispatchKeyEvent`.
   - The founder can then report exactly what he saw.
7. **Controller tests:** JVM or Robolectric-free tests for the fallback decision (`found` / `error` → fallback yes/no). Extract it as a pure function.

## Rules

- Existing gates stay green on **both** push and PR at the final head. The M2.7 advisory stays last.
- No refactor of `AppState`, `UrlNormalizer`, CI structure or fixtures (W1 items).
- No physical-device claims.
- AGENTS.md §9 in the PR body. Do not merge.

## Device acceptance (founder; required before Lead closes N5)

On `0.4.7-m2.10`:
1. In the local clip fullscreen, press Right, Left, OK and report the label text each time and whether the corner tag appears.
2. Repeat on YouTube with Settings → Desktop UA **OFF**, then **ON**.
3. Codex pulls the logs into `reports/W0/logs/M3/Haier_MatrixTV_CE_<sha>/fs-keys/`.
