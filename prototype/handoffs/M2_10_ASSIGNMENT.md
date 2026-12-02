# W0 Harness M2.10 Assignment (Lead → Backup Android agent)

| Field | Value |
|---|---|
| Base | `main` @ `e1467ad` (M2.9.1) |
| Source | External fix report "M2.9.2" (founder-shared 2026-12-02), Lead-verified; summary in `reports/expert-review/LEAD_TRIAGE_e1467ad.md` §Fix report. Earlier reviews: same folder |
| Scope | `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml` only |
| Budget | 1.5 h / 4 CI runs. S1–S5 apply |
| PR title | `W0 harness M2.10: fullscreen key router, no silent drops, Chromium focus, build banner` |
| Version | `0.4.7-m2.10` (code 13) |

## Why (verified facts, do not re-litigate)

- On the TV, OK/Left/Right in fullscreen do nothing; only Back works. This holds on the local clip and on YouTube. CI (emulator, adb keys) passes. **The TV root cause is UNPROVEN**; there is no device trace.
- On a complete press (DOWN repeat 0, then a non-canceled UP, overlay visible, controller present), M2.9 submits correctly. The emulator measured pause and seek.
- **Silent exits (VERIFIED, `BrowserActivityBase.kt:586-596`, `FullscreenMediaController.kt`):** these consume the key and show **nothing** (no label, no `FULLSCREEN_MEDIA`):
  - an UP without a stored DOWN;
  - a canceled UP;
  - a missing controller;
  - a closed controller.
  The 3 s watchdog only starts after a submit.
- **Wrapper focus (VERIFIED):** `enterFullscreen` sets the wrapper `isFocusable=true` and focuses it. A focused ViewGroup handles keys itself, so the native fallback never reaches Chromium's `FullScreenView`. `check-m28.py` passes falsely because `isInCustomHierarchy` accepts the wrapper.
- **The app has no hook before the IME stage** (ViewRootImpl pre-IME → IME → post-IME → Activity).
- **Do NOT rely on** "Chromium handles Back by itself". On this TV, an a9227c5 log shows Back reaching the activity (`BACK_DISPATCH handledBy=fullscreen_exit`), and the app does not opt into `enableOnBackInvokedCallback`.

## Required

**A. One fullscreen key router, two entry points.**
1. Extract the fullscreen media-key logic into one function `routeFullscreenKey(event, stage)`, with the decision logic as a **pure reducer** (like `LongOkPolicy`).
2. It covers keys 23/66/160/85/126/127/21/89/22/90 while `isFullscreenShowing`.
3. **Every UP ends in either a submit or a named drop reason:** `orphan_up`, `canceled`, `long_ok`, `no_controller`.
   - Log `FULLSCREEN_ROUTE {keyCode, stage, action, drop, heldMs, source, deviceId, repeat}`.
   - For every drop except `long_ok`, show the label `Key <code> ignored: <reason>`.
4. Fullscreen OK no longer depends on `LongOkPolicy` state or `AppState.screen`.
   - A short press toggles.
   - A press ≥ 600 ms is consumed (no HUD toggle), keeping the M2.8 policy.
   - Repeats are consumed.
5. **Entry 1:** `Activity.dispatchKeyEvent` (the existing position).
6. **Entry 2:** `dispatchKeyEventPreIme` on the overlay (a `FrameLayout` subclass), which runs before the IME stage.
   - If pre-IME handles the key, the Activity must not act on it again. Prove "one press = one action" in tests.
7. **Settings → "Fullscreen key entry": `pre-IME + activity` (default) / `activity only`.** This is a diagnostic A/B so that the founder can tell, without adb, whether pre-IME is what makes it work.
   - Show the chosen mode in the banner (D).
8. Back in fullscreen stays with the host: on UP, not canceled, it goes through the existing back callback, so `BACK_DISPATCH handledBy=fullscreen_exit` is still logged. Back is not routed to the media logic.

**B. Focus Chromium's view, not the wrapper.**
1. Remove `view.isFocusable = true` / `isFocusableInTouchMode = true` on the wrapper.
2. Focus the first focusable descendant (expected: `FullScreenView`). Keep the old wrapper focus only as a last resort, and log that case.
3. `FULLSCREEN_FOCUS` must report the real target class and depth.
4. Fix `isInCustomHierarchy` / `check-m28.py` so that **wrapper focus fails** the gate.
5. Show the fail-first on `e1467ad` once (one-time evidence; no recurring control build in CI).

**C. No silent controller exit; truthful label.**
1. `submit()` on a closed controller logs `FULLSCREEN_MEDIA error=controller_closed` and shows a label.
2. The label is built from **measured** results:
   - seek: `+10 s` / `-10 s` from `tAfter - tBefore`, or `Seek did not move`;
   - `Paused` / `Playing` from `pausedAfter`;
   - `No video in page` (found=false);
   - `No JS result: <reason>`.
3. The label stays 3 s (was 1.5 s).
4. **Do not yet** enable a native fallback on `js_timeout` / `js_result_unavailable`, because of the double-action risk. Prepare it behind a constant, off, and document it. It is enabled only after the TV shows that label.

**D. Build banner on fullscreen entry.** On every fullscreen entry, show for 4 s: `Keys ready · <version> · <git sha> · <flavor> · entry=<mode>`, and log `FULLSCREEN_READY` with the same fields. If the banner is missing, the wrong build is installed or the overlay is not in use.

**E. Renderer crash in fullscreen (small, verified).** Call `fullscreenHost?.exitFullscreen()` first in `onRenderProcessGoneInternal`, and close the controller.

## Tests

- **JVM (pure router reducer):**
  - orphan UP, canceled UP, held OK ≥ 600 ms, repeats, a missing controller;
  - **the same event offered at both entry points → exactly one action**;
  - source 769 and -1 both eligible.
- **JVM:** the label-text function (measured delta → text).
- **Emulator (blocking):**
  1. **Enter through Tests with the HUD visible** (the founder's path; today the driver clears data, uses the URL field and presses Menu).
  2. Play → Go fullscreen → assert `FULLSCREEN_READY` carries the built SHA, and `FULLSCREEN_FOCUS` target ≠ the wrapper.
  3. OK / Right / Left / OK, asserting **exactly one** `FULLSCREEN_ROUTE` and one `FULLSCREEN_MEDIA` per press, plus the M2.9 outcome assertions (unchanged).
  4. Back → hide plus page focus.
  5. Run once with `entry=activity only` as well.
- All existing gates stay green on **both** push and PR at the final head. The M2.7 advisory stays last.

## Rules

- No change to `mediaPlaybackRequiresUserGesture`; no site-specific (YouTube) hooks; no global media-key capture; no production code.
- Cite AOSP `ViewRootImpl` / `ViewGroup.dispatchKeyEventPreIme` and Chromium `FullScreenView` for the behaviour you rely on.
- No physical-device claims.
- AGENTS.md §9 in the PR body. Do not merge.

## Founder device check after merge (no adb needed)

1. Install **only** `harness-standard-debug.apk`. If two "TVBrowse W0 Harness" icons exist, uninstall both first.
2. Tests → P1 local clip → Play → Go fullscreen. **Write down the banner text.**
3. Press OK, Right, Left, OK, about 4 s apart, and write down each label verbatim. Check whether the burned-in timer jumps and whether the beep stops.
4. Settings → Fullscreen key entry = `activity only`, then repeat step 3.
5. Repeat step 3 on YouTube.
