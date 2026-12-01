# W0 Harness M2.9 Assignment (Lead → Backup Android agent)

| Field | Value |
|---|---|
| Base | `main` @ `41f35e1` (M2.8) |
| Source | `reports/W0/logs/M3/Haier_MatrixTV_CE_41f35e1/FOUNDER_REPORT.md` (N5 FAIL on the device + Lead analysis) |
| Scope | `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml` only |
| Budget | 1.5 h / 4 CI runs. S1–S5 apply |
| PR title | `W0 harness M2.9: browser-owned fullscreen media keys (play/pause, seek)` |
| Version | `0.4.5-m2.9` (code 11) |

## Problem (root cause, static)

M2.8 delivers native keys into Chromium's fullscreen view, but the DOM focus stays on the page's `fsbtn` button outside the fullscreen `<video>`. On the device, OK re-clicks `fsbtn` (no-op) and Left/Right do spatial navigation, so the video never reacts. The M2.8 gate checked delivery only, never the video's reaction.

## Required

1. **Browser-owned media keys while `isFullscreenShowing`.** These keys are handled by the harness, not passed to page focus:
   - OK short press (DPAD_CENTER / ENTER / NUMPAD_ENTER) and MEDIA_PLAY_PAUSE → toggle play/pause;
   - MEDIA_PLAY / MEDIA_PAUSE → play / pause;
   - D-pad Left / Right and MEDIA_REWIND / MEDIA_FAST_FORWARD → seek −10 s / +10 s, clamped to `[0, duration]`.
   Implementation:
   - Use `evaluateJavascript` on the WebView that owns the fullscreen view.
   - Target: `document.fullscreenElement` if it is a `<video>`/`<audio>`; otherwise the first `video` inside it; otherwise the largest playing `video` in the document.
   - Return JSON `{found, pausedBefore, pausedAfter, tBefore, tAfter, readyState}`.
   - Long-OK keeps the M2.8 policy (consume, no HUD toggle). Up/Down and other keys keep the M2.8 pass-through. Back is unchanged.
2. **Fallback:** if `found=false` (custom player, or the video sits in a cross-origin iframe such as an embed), replay the original DOWN/UP into the custom hierarchy exactly as M2.8 does. Log `fallback=true`. No new focus hacks inside pages.
3. **Visible feedback:** a small native label in the fullscreen overlay for about 1.5 s ("Paused", "Playing", "+10 s", "−10 s", "No video control") so the founder can see that the key was handled. No Compose HUD in fullscreen.
4. **Log** `FULLSCREEN_MEDIA {key, action, found, fallback, pausedBefore, pausedAfter, tBefore, tAfter, readyState}`. Add passive `fullscreenchange` / `activeElement` logging to `video-diagnostics.js` (evidence only).
5. **Blocking emulator gate, user-visible outcome (not plumbing):**
   - Open the local clip via the remote path, then **Play** via verified remote focus, then wait for `readyState ≥ 1`, then Go fullscreen.
   - **OK** → `pausedAfter != pausedBefore`; **OK** again → toggles back.
   - **Right** → `tAfter ≥ tBefore + 5`; **Left** → `tAfter ≤ tBefore − 5`.
   - Back → `FULLSCREEN_HIDE` and the page regains focus.
   - The assertions use the logged JS state, not decoder frames. If `readyState` never reaches 1 within 20 s, fail with an explicit message. Do not skip.
6. **Fail-first, one time only (M2.8.1 lesson):** show that the new gate fails on `41f35e1`, for example the first commit adds only the gate and its CI run fails at the outcome assertion. Then add the fix. **Do not** add a recurring control build to CI.

## Rules

- All existing gates stay green on **both** push and PR at the final head. The M2.7 local-clip advisory stays last and advisory.
- Cite the Chromium/official sources for any media or fullscreen behaviour you rely on. No guessing.
- No physical-device claims.
- AGENTS.md §9 report in the PR body. Do not merge. The founder merges after Lead ACCEPT.

## Device check after merge (founder)

On the local clip in fullscreen:
- OK → "Paused"/"Playing", and the video really stops/resumes;
- Right/Left → "+10 s"/"−10 s", and the timer in the video jumps;
- Back → leaves fullscreen.

Then repeat the same keys in a YouTube fullscreen video.
