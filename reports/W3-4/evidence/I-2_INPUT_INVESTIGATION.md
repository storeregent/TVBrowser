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
