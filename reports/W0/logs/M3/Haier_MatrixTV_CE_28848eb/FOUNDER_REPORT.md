# Founder Manual Device Test: build `28848eb` (M2.7)

| Field | Value |
|---|---|
| Tester | Founder, by hand with the Haier Bluetooth remote. Reported in chat; no logs attached |
| Device | Haier MatrixTV CE (HRT56EU), Android 14, WebView 157 |
| Build | `28848eb` (`0.4.3-m2.7`, PR #29 merge). Main CI 46516590860: **success** |
| Procedure | Lead list: TV restart, then local clip, YouTube, Turtlecute ×2, Back-exit → relaunch → Turtlecute, P1 idle |

## Results (physical device, founder)

| Row | Founder report | Lead status |
|---|---|---|
| P1 local clip plays + fullscreen | "The video plays" (translated from Roman Urdu) | **PASS** |
| YouTube loads (1–2 min) | "The page opens fully" (translated from Roman Urdu) | **PASS** |
| **R1 fix:** Back-exit → relaunch (same process) → Turtlecute still scores | Score appeared on the third run (11%) | **PASS.** The M2.7 fix is confirmed on the device |
| **P2 plain-WebView control**, Turtlecute ×3 | 16% → 9% → 11% (run 3 after relaunch) | **Measured: median 11%, range 9–16%** (3 complete runs, blocklist OFF, harness = plain WebView). Replaces all earlier discarded P2 numbers. Same Wi-Fi / Private DNS state not recorded |
| P1 sleep/wake, retest with the corrected protocol (cursor OFF, idle, then D-pad) | "With cursor mode OFF the remote does not work in fullscreen at all, only Back works. If Back is not pressed, the video keeps playing fullscreen non-stop" | **Locked: fullscreen + playback survive remote sleep. Observed PASS (founder; trial count and Unlocked ×3 not reported).** "Works on first press" cannot be judged with D-pad, because no key except Back reaches the player (N5). Back is delivered after wake. Logs still wanted to confirm there was no `CONFIGURATION_CHANGED` / `ACTIVITY_CREATE` during wake |
| P1, first informal attempt | Two informal trials: (1) idle 10 min, then **Back** → video left fullscreen; (2) idle, then **OK** → cursor appeared | **NOT TESTED (protocol).** Trial 1: Back exiting fullscreen is the designed behaviour (D-gap-09), so it cannot show whether fullscreen survived the wake. Trial 2: the cursor appeared because cursor mode was still ON in Settings from the earlier cursor test; this suggests the video was still fullscreen, but that is not recorded. No counts. Rerun with the corrected protocol (`W0_NEXT_STEPS.md` A1) and pull logs (`INPUT_DEVICE_*`, `CONFIGURATION_CHANGED`, `ACTIVITY_CREATE`, `FULLSCREEN_HIDE`) |

## New finding

| # | Finding | Lead analysis | Owner |
|---|---|---|---|
| N4 | When a new site is opened from Home, the HUD URL line first shows the **previous** site, then switches | **Cosmetic defect, root cause confirmed in code.** `AppState.currentUrl` is set only in `onPageStarted` (`WebViewPool.kt` line 978). On this TV `onPageStarted` arrives 0.5–5 s after `LOAD_URL` (slow network; see the a9227c5 log), so the HUD shows the stale URL meanwhile. The page area is correctly covered by the M2.6 loading overlay. No W0 measurement is affected | M2.8 (small): `prototype/handoffs/M2_8_ASSIGNMENT.md`. Also a W1 UX requirement: the address bar shows the requested URL immediately |
| N5 | In fullscreen video, **D-pad and OK do nothing** (no controls, no pause/seek); only Back works. With cursor mode ON, keys work | **Defect, root cause confirmed in code.** `enterFullscreen` (`BrowserActivityBase.kt` ~line 172) calls `fullscreenOverlay.requestFocus()`. The overlay is itself `isFocusable = true`, so the **container** takes focus and the WebView's custom view inside never receives key events. Back works because it is handled at activity level (`OnBackPressedCallback`); cursor mode works because it intercepts keys in `dispatchKeyEvent` first. Short-OK replay (`LongOkPolicy`) also lands on the container. **Important for W1:** the key routing of fullscreen video is a product requirement (FR-14), not cosmetic | M2.8 item B |

