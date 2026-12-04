# Founder Manual Device Test: build `41f35e1` (M2.8)

| Field | Value |
|---|---|
| Tester | Founder, by hand with the Haier remote. Reported in chat; no logs |
| Device | Haier MatrixTV CE (HRT56EU), Android 14, WebView 157 |
| Build | `41f35e1` (`0.4.4-m2.8`, PR #31 merge) |

## Results (physical device, founder)

| Row | Founder report | Lead status |
|---|---|---|
| N4: HUD shows the requested URL immediately | "The URL bug is solved" (translated from Roman Urdu) | **PASS** |
| N5: OK / D-pad act on the fullscreen local video | "Nothing changed in P1, it is exactly the same as before" (translated from Roman Urdu) (still only Back works) | **FAIL** |
| P1 Unlocked ×3 | Not reported | NOT TESTED |

## Lead analysis of the N5 FAIL (static; high confidence; UNVERIFIED on the device without logs)

M2.8 fixed the **native** half: key events now reach Chromium's fullscreen view (`FULLSCREEN_KEY delivered=true inCustom=true` on the emulator). The **page** half was never fixed or tested:

1. In `assets/m27/video-local.html`, "Go fullscreen" calls `video.requestFullscreen()`. The DOM focus (`document.activeElement`) stays on the **`fsbtn` button**, which lies outside the fullscreen element and is hidden behind it. Chromium does not move DOM focus on fullscreen.
2. So in fullscreen:
   - **OK** is delivered to `fsbtn` → its click handler calls `requestFullscreen()` on an already-fullscreen video → no-op;
   - **Left/Right** go to spatial navigation from `fsbtn`, not to the video.
   Nothing visible happens, which matches the founder's report.
3. The M2.8 blocking gate (`emulator-m28-checks.sh` mode b) asserted only "delivered + inCustom". It never asserted that the **video reacted** (paused / seeked), and it entered fullscreen without playing the video. **This is a gap in the Lead brief:** M2_8_ASSIGNMENT allowed the media reaction to be advisory. Lesson: gates must assert the user-visible outcome, not the plumbing.

**Product consequence:** this is not only a test-page problem. Many sites use a plain `<video>` or custom players, where page-level D-pad handling is absent. A TV browser has to own the basic fullscreen media keys itself (play/pause and seek). → **M2.9** (`prototype/handoffs/M2_9_ASSIGNMENT.md`).

**Discriminator to request from the founder (no build needed):** on `0.4.4-m2.8`, YouTube → any video → fullscreen → OK / Left / Right. YouTube's own player listens to keys at the document level. If it reacts, the M2.8 native routing is confirmed on the device and only browser-owned media keys are missing.
