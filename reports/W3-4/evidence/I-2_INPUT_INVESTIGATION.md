# I-2 — input and viewport investigation

**Status: IN PROGRESS / NOT TESTED (emulator). No L-13 or L-17(2) decision is made.**
This record belongs to [W3–4 Part 1](../briefs/W3-4_INPUT_BRIEF.md), Investigation I-2.
The API 36 `tv_1080p` observations and the Lead's confirmation are prerequisites to cursor implementation.
The pages in `config/ci/test-pages/` are CI-host fixtures, not evidence of WebView behavior.

## Test setup

- Pointer, scroll and viewport pages are served by the existing CI host server. No real site is contacted.
- Pointer fixture: `i2-pointer.html`; the frame uses `127.0.0.1` through the existing `adb reverse`, while its
  parent uses `10.0.2.2`, so the two origins differ. `i2-frame.html` sends observations to the parent via
  `postMessage`; both the page and the frame log events to the console. The page displays its event list.
- Scroll fixture: `i2-scroll.html` has separately observable inner and outer scroll positions.
- Viewport fixtures: `i2-viewport-meta.html` and `i2-viewport-no-meta.html` display the requested metrics.
- `I2ProbeTest` exercises an isolated, factory-created debug-only WebView for the pointer, scroll and viewport
  candidates; it destroys each trial before the next and refuses to coexist with the app-owned WebView. Its
  observations are published by `annotate_i2_results.py`; missing rows are BLOCKED, not a candidate PASS.
  The test observer wraps the Activity window callback to distinguish direct dispatch from a shell mouse event.
- Viewport trials check native focus and IME, but the isolated test overlay does **not** prove that the real HUD
  works with a candidate. HUD behavior remains NOT TESTED until an integration check can be performed.
- Local HTTP fixture structure tests: `config/ci/tests/test_i2_pages.py`. These do not exercise WebView input,
  rendering, IME, scaling, or emulator device settings.

## Pointer candidates (API 36 emulator)

| Element / observation | A: mouse hover + primary down/up | B: touchscreen down/up | Evidence |
|---|---|---|---|
| Hover menu opens | NOT TESTED | NOT TESTED | — |
| Select control reacts once, at target | NOT TESTED | NOT TESTED | — |
| Text field receives input and opens IME | NOT TESTED | NOT TESTED | — |
| Link reacts once, at target | NOT TESTED | NOT TESTED | — |
| Cross-origin frame button reacts once, at target | NOT TESTED | NOT TESTED | — |
| 24 × 24 px close button reacts once, at target | NOT TESTED | NOT TESTED | — |
| Pointer type, down/up/click count and coordinates | NOT TESTED | NOT TESTED | — |
| Synthesized event bypasses Activity; real `input mouse` reaches it | NOT TESTED | n/a | — |

**L-13 decision: BLOCKED pending emulator observations and Lead confirmation.** Candidate A is preferred by
L-13, but preference is not evidence of a working implementation. No choice is asserted here.

## Scroll (API 36 emulator)

| Target / event | Status | Observed delta | Evidence |
|---|---|---|---|
| Inner box / synthesized `ACTION_SCROLL` | NOT TESTED | — | — |
| Outer page / synthesized `ACTION_SCROLL` | NOT TESTED | — | — |

## Viewport (API 36 emulator)

Report `innerWidth`, `outerWidth`, `devicePixelRatio`, `screen.width` and computed body font size for
**both** pages; also report IME, focus and HUD behavior. About 1280 CSS px is the target, not a measured value.

| Candidate | Meta viewport | No meta viewport | IME / focus / HUD | Evidence |
|---|---|---|---|---|
| Existing settings (baseline) | NOT TESTED | NOT TESTED | NOT TESTED | — |
| Wide viewport + overview + initial scale | NOT TESTED | NOT TESTED | NOT TESTED | — |
| WebView-context-only density override | NOT TESTED | NOT TESTED | NOT TESTED | — |
| Other documented candidate, if any | NOT TESTED | NOT TESTED | NOT TESTED | — |

**L-17(2) decision: BLOCKED pending both-page measurements and Lead confirmation.**

## Remaining work before Lead confirmation

1. Validate the instrumented probes and complete the HUD integration observation. GitHub annotations carry
   the I-2 results; failing instrumented tests need first assertion lines and top frames, not artifact-only evidence.
2. Run on API 36 through the Lead's emulator process after fast CI is green; capture real numbers and outcomes.
3. Complete these tables and post the evidence and proposed choices to the draft PR for Lead confirmation.
   Do not build `CursorPhysics`, the overlay or input injection until that confirmation is received.
