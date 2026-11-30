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
| P1 local clip plays + fullscreen | "Video chalti hai" | **PASS** |
| YouTube loads (1–2 min) | "Page poora khulta hai" | **PASS** |
| **R1 fix:** Back-exit → relaunch (same process) → Turtlecute still scores | Score appeared on the third run (11%) | **PASS.** The M2.7 fix is confirmed on the device |
| **P2 plain-WebView control**, Turtlecute ×3 | 16% → 9% → 11% (run 3 after relaunch) | **Measured: median 11%, range 9–16%** (3 complete runs, blocklist OFF, harness = plain WebView). Replaces all earlier discarded P2 numbers. Same Wi-Fi / Private DNS state not recorded |
| P1 sleep/wake, Locked ×10 / Unlocked ×3 | Two informal trials: (1) idle 10 min, then **Back** → video left fullscreen; (2) idle, then **OK** → cursor appeared | **NOT TESTED (protocol).** Trial 1: Back exiting fullscreen is the designed behaviour (D-gap-09), so it cannot show whether fullscreen survived the wake. Trial 2: the cursor appeared because cursor mode was still ON in Settings from the earlier cursor test; this suggests the video was still fullscreen, but that is not recorded. No counts. Rerun with the corrected protocol (`W0_NEXT_STEPS.md` A1) and pull logs (`INPUT_DEVICE_*`, `CONFIGURATION_CHANGED`, `ACTIVITY_CREATE`, `FULLSCREEN_HIDE`) |

## New finding

| # | Finding | Lead analysis | Owner |
|---|---|---|---|
| N4 | When a new site is opened from Home, the HUD URL line first shows the **previous** site, then switches | **Cosmetic defect, root cause confirmed in code.** `AppState.currentUrl` is set only in `onPageStarted` (`WebViewPool.kt` line 978). On this TV `onPageStarted` arrives 0.5–5 s after `LOAD_URL` (slow network; see the a9227c5 log), so the HUD shows the stale URL meanwhile. The page area is correctly covered by the M2.6 loading overlay. No W0 measurement is affected | M2.8 (small): `prototype/handoffs/M2_8_ASSIGNMENT.md`. Also a W1 UX requirement: the address bar shows the requested URL immediately |
