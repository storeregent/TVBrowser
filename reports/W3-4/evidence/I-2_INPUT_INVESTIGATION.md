# I-2 — input and viewport investigation

**L-13 CONFIRMED: candidate C. L-17(2) DECIDED: desktop UA and WebView's device-width viewport, no override.**
Lead confirmation: [review 7602694503](https://github.com/storeregent/TVBrowser/issues/7602694503). Evidence:
[API 36 tv_1080p emulator run 1](https://github.com/storeregent/TVBrowser/actions/runs/48658451692),
commit `70e086f`; API 26 regression also passed. Earlier run 48654958955 was **BLOCKED (infra)** before boot
and does not count against the 6–8-run budget. No physical-device input/viewport results are claimed here.

## Pointer candidates — emulator evidence

| Candidate | Hover | Click observations | IME / focus |
|---|---|---|---|
| A: mouse hover only | Menu opened, mouse pointer type | None by design | Not applicable |
| A2: public mouse button sequence | Not tested | 0 clicks, down/up 1/0, actionButton 0 on all six targets; stuck press | Not a usable click |
| B: touch tap | No mouse hover | One click on each of six targets, including frame and close; link and close recorded 0/1/1 instead of 1/1/1 | Text active element remained `close`; keyboard not shown, text not submitted |
| **C: mouse hover + touch tap** | Menu opened, `display:block` and mouse pointer type | One click on all six; down/up/click 1/1/1, touch pointer type; 24 px close centre (924, 36 CSS px); cross-origin frame button reached | Text active element remained `close`; keyboard not shown, text not submitted |

The missing B `pointerdown` on link and close is **UNVERIFIED**: the observation alone does not establish the
cause. The focus failure may be the probe losing native focus to Compose; that explanation is also UNVERIFIED.
A focus-controlled rerun and production T-28 are required. Synthesized hover bypassed Activity dispatch
(`direct=0`, PASS); shell `input mouse motionevent HOVER_MOVE` produced no observed event, so the real-mouse
half is **BLOCKED**, not a failure. The Lead selected C despite these unresolved probe checks.

## Scroll — emulator evidence

| Location | Result |
|---|---|
| Inner box | No movement: 0 → 0 |
| Page | Outer scroll 0 → 64 px |

Retest with hover at the target and three wheel ticks. If inner scrolling still fails, report the L-16 limit;
do not infer that it passes from the page scroll.

## Viewport — emulator evidence

At emulator density 2, baseline meta and no-meta both measured `innerWidth=960`, `outerWidth=960`,
`devicePixelRatio=2`, `screen.width=960`, body font `16px`. With wide viewport + overview (including initial
scale 100 and 150 and context-only density 160 and 240), the meta page measured innerWidth 960 and the no-meta
page 980; the other metrics remained 960, 2, 960 and 16px respectively. The baseline no-meta value is 960 in
the recorded annotation, not 980. Viewport test focus and IME were true; real HUD was **NOT TESTED**.

The Lead decided no app-side viewport override. Haier's recorded 213 dpi / 1.33 density implies about 1442 CSS px
at 1920 physical px; this is a calculation, **not a Haier WebView measurement**. The proposed mobile-UA cause of
Haier O-4 is a hypothesis, not a finding. TVs at 320 dpi remain at about 960 CSS px; per-site zoom is deferred to
W5–7, and default text zoom awaits the founder's sofa check. Retest a 213 dpi emulator setting with reset in
`finally` and CI cleanup. No oversized WebView or render scaling is authorized.

## Remaining work

Build Part 1 in brief order on C. Retest pointer-page focus/IME, inner scrolling and real mouse; add the 213 dpi
trial. Run T-26…T-35 with the rest of the milestone only after fast CI is green. HUD integration, desktop-UA
site behavior, physical-device measurements and final acceptance remain **NOT TESTED**. Do not merge this draft.

## Part 1 emulator run 2

[Run 48874495461](https://github.com/storeregent/TVBrowser/actions/runs/48874495461) at `85abbb7`, API 36:
inner wheel 0 → 192 and outer 0 → 191.5 in three ticks; record-only inner drag 0 → 42. **Keep wheel** per
Lead; no drag switch. Candidate C and hover passed the probe, including the 24 px corner and cross-origin frame.
IME after B/C taps and Enter submission passed, as did the real mouse tap and T-28–T-31, T-33–T-35. The 213 dpi
meta viewport measured 1442 CSS px at DPR 1.331; no-meta measured 979. UA Client Hints were not in annotations:
**NOT TESTED**, not a finding of agreement. P5 passed; T-35 jank 46.9% is record-only software-emulator evidence.
API 26 had 69 WebView guard skips of 72 tests. API 36 instrumented suite **FAIL: 32 failures**. Physical-device
acceptance remains NOT TESTED.

### Failure analysis before run 3

- **F-1 / F-2:** run 2's error reports no coordinates or routing state, so a device-level root cause is
  **UNVERIFIED**. The robot compared WebView-local coordinates to a Compose node's root-space bounds, and its
  test tag preceded the cursor graphics transform; the F-2 assertion likewise measured that node rather than the
  hot spot. These are concrete coordinate/measurement defects in the test path. InputController is created per
  Activity and `endCursorPage` resets its session; the logs do not establish an Activity leak. Run 3 logs actual
  cursor screen coordinates, target, active/visible, HUD, mode and key consumption before drawing conclusions.
- **F-3:** the failures show `AppNotIdleException` while an UP key remains held. The test waited on a Compose
  semantics node before releasing the same key, while the held cursor intentionally posts frame callbacks;
  thus the release was behind the idle wait. Tests now inspect main-thread input state without a Compose semantics
  idle wait during a hold. Separate JVM tests exercise release at a wall and glide-to-rest, including no pending
  frame. This explains the wait cycle; it does not prove a post-release production frame leak occurred in run 2.
- **F-4:** the Settings test used one DOWN after Home, but the newly inserted Scroll-mode item is between Home
  and Settings; the old test sequence now targets the wrong row. The `hud_url` focus timeout lacks focus-transition
  diagnostics, so its root cause is UNVERIFIED. HUD focus-loss handling now defers a transient loss by one frame;
  run 3 must verify it. DOWN exit handling is now within the actually focused HUD, not the window dispatcher.
- **F-5:** the Scroll-label and fullscreen tests timed out, but the recorded stacks omit the particular wait or
  fullscreen state. Their root causes are **UNVERIFIED**; run 3 prints named waits and input snapshots. The HUD
  focus handoff could affect the Scroll test; the 3-second fullscreen hide wait needs a fresh observation rather
  than assuming a timer or focus defect.

## Run 3 follow-up (run 4 candidate)

Run 3 ([48896584817](https://github.com/storeregent/TVBrowser/actions/runs/48896584817)) passed the cursor robot and T-26 after the overlay semantics fix; the Lead confirmed the modifier-order defect as the shared F-1/F-2 test-path cause. API 36 had four failures: fullscreen idle, T-32, T-34 and the long-OK regression; API 26 and P5 passed. Run 4 is **NOT TESTED**.

- R-1: entering fullscreen reset the idle policy's last-input time, even though the earlier input was the deadline origin. The mode transition now retains that timestamp and reschedules the pending handler against the shorter deadline. The device failure's complete cause is **UNVERIFIED** until run 4.
- R-2 and R-4: named waits, input snapshots, history and navigation trace are added to locate the failure; the actual timed-out operation and navigation cause remain **UNVERIFIED**.
- R-3: page focus was permitted during sign-in and other browser modals, and HUD could request focus during the same transition. Both focus requests are now blocked while modal; whether this explains the observed T-34 timeout is **UNVERIFIED**. T-34 checks the modal owns focus.
- R-5: Chromium's `FullScreenState` replaces the WebView's active view methods with `NullAwViewMethods` and gives the active methods to the custom view. The host now selects that view for geometry and direct input. The fixed page query still uses the public WebView JavaScript API to query the same document, with input-target-local coordinates and current page scale; its fullscreen behavior is **NOT TESTED** until the new local video fixture runs. Bounds transitions clamp without recentering.
- The secure-origin UA-CH annotation now has its own workflow step, separate from I-2 and cursor measurements, with a per-step notice-limit test. T-17 now reaches the wall and sends a fresh UP; both observations remain **NOT TESTED** until run 4.

No FR-14b media-key behavior is included. The founder's physical-device APK/commit remains unknown; Haier acceptance is **NOT TESTED**.

## Run 4 follow-up (run 5 candidate)

Run 4 ([48931883346](https://github.com/storeregent/TVBrowser/actions/runs/48931883346)) passed R-5 fullscreen cursor click/wheel/Back, T-34, T-17, API 26 and P5. It failed R-1, R-2, R-4 and the later cold-start comparison: the baseline had 4/5 valid launches. R-2 and R-4 both showed live page focus true but cursor inactive after the HUD closed. Physical Haier behavior remains **NOT TESTED**.

The code supplied two concrete routes for stale cursor activation: the surface observer only published native focus on pre-draw, and `ConfigureCursorPage` used a delegated `pageState` read inside `SideEffect`, rather than reading the state during composition so that changes trigger recomposition. The observer now listens to global focus changes and is unsubscribed on detach; `pageState.value` is read during composition. Fullscreen target changes are also published immediately. A static-page instrumented probe tests focus loss and return, including a listener notification before any subsequent draw. Whether these changes resolve the run-4 failures remains **UNVERIFIED** until run 5.

R-1 may have the same stale surface-state cause: a live fullscreen flag can differ from the last observed Compose surface state. Debug snapshots now include observed focus/fullscreen, activation inputs, idle deadline in uptime milliseconds, posting status and last restart/event reason. The visibility/fullscreen transition and timer still need emulator verification; the exact run-4 scheduling trace was unavailable.

Run 4's secure-origin hints were `Sec-CH-UA-Mobile: ?1`, `Sec-CH-UA-Platform: "Android"`, and JS `mobile: true, platform: "Android"`. The approved correction uses feature-gated `WebSettingsCompat.setUserAgentMetadata` in the factory, preserving existing metadata except `mobile=false` and `platform=Linux`. The instrumented test reads back the metadata and validates the headers/JS when supported; unsupported is explicitly reported as an open limitation. Corrected device values are **NOT TESTED**.

The cold-start script now retries each invalid launch once for either variant, retains both attempts, reports retries and still requires five valid samples per side. For a first-launch head retry it clears data again. The retry and non-relaxation cases have CI-script tests; emulator measurement remains **NOT TESTED**.

## Run 5 follow-up (run 6 candidate)

[Run 5](https://github.com/storeregent/TVBrowser/actions/runs/48954422243) at `7b5227a` passed API 26,
P5, fullscreen idle/routing, the focus-return probe, T-17, T-34, long OK, and both cold-start comparisons
(0.776 and 0.717). API 36 had one remaining failure: T-32's body-active assertion after HUD exit. The cursor
and exit waits passed. The Lead traced a plausible cause to Chromium's focus-first-node behavior on native focus
return in non-touch mode. The factory now disables `setNeedInitialFocus`; the public Android API exposes no getter,
so the JVM test verifies the factory's setter seam and the device tests verify DOM behavior instead. This proposed
resolution remains **UNVERIFIED** until run 6.

DOWN and BACK now have separate T-32 tests, with body-focus checks after loading and after HUD exit. A second
fixture verifies its first body element is a link and exercises both exits. Run 5's low-entropy hints matched
`?0`/`Linux`; high-entropy hints were **NOT TESTED**. The feature-gated metadata now sets empty model and platform
version, `x86` architecture and 64 bitness; the secure-origin test reads the override back, awaits the JS
high-entropy request and emits a separate annotation. Unsupported metadata or JavaScript APIs are explicitly
reported, not counted as observed privacy behavior. Run 6 and physical Haier acceptance remain **NOT TESTED**.
