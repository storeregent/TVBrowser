# CHANGELOG v1.1 → v1.2 (fix map for the third review)
> Translated to English on 2026-12-03. Original wording: commit `8b55834`. Line numbers cited by older reports refer to that commit.

**Date:** 2026-11-27 · **Verdict accepted:** "The PRD is enough to start W0" (translated from Roman Urdu) · **v1.3 only from W0 results**
**Note:** v1.0/v1.1/v1.2 are iterations from the same day — so **the date is the same, the revision ID differs**. The unrelated reference "D-02 with the FR-11/12 fix" in the v1.1 changelog **has been removed**.

---

## 1. New contradictions found during the fixes

| Review item | Fix | Where |
|---|---|---|
| Legend vs Roadmap: P1 = v1.1 but FR-51 W14, `ur` W14–15, "FR-47/51/52/54 where P0" in W12–13 (none is P0), repeated in v1.1 | **Canonical legend:** P0 = v1/W1–W16, P1 = v1.1, P2 = v2. FR-47/51/52/54 and `ur` are now **v1.1 only**; removed from W12–13/W14–15; `W0` roadmap rebalanced | `PRD` §6/§8 · `TECH_SPEC` §0/§1.5/§1.6 |
| FR-45 vs FR-19: gesture popunders + duplicate | **FR-19 = cross-origin redirect guard only.** FR-45 = sole owner of `window.open`/`target=_blank`: gesture+same-origin → tab; **gesture+cross-origin → confirm**; delayed(>800ms)/non-gesture → block+toast; per-site allow | `TECH_SPEC` §1.3 |
| Section 10 vs FR-48: runtime location without manifest, camera/mic permissions, `uses-feature camera required=false`, NFR-10 CI block | **New canonical permissions Section 4:** declare `CAMERA` + `RECORD_AUDIO` + both `uses-feature required=false`; **geolocation unsupported in v1** (no location permission, honest message); `READ_MEDIA_*` removed (SAF needs none); the NFR-10 allow-list covers all of these | `TECH_SPEC` §4, FR-48, NFR-10 |
| NFR-05 vs Section 14: ≥99.5% sessions vs <1.09% users are different metrics; 1.09% is a penalty floor, not a target | **Internal target = user-perceived crash rate ≤0.3%** (Play vitals); `nogms` = opt-in ACRA **sample**; 1.09/0.47/8% = penalty floors, not targets [S3a] | `TECH_SPEC` NFR-05 · `PRD` §7 |
| NFR-01 "≤250MB idle/3 tabs" vs gate "10 tabs @ ≤250MB" | Both are now **≤250MB idle with 10 tabs**; + filter-set memory also counts | `TECH_SPEC` NFR-01/FR-12 · `PRD` §7/§8 |
| W0b: 15 assumptions + demand + teardown in 1 week | **W0 = 3 weeks**: W0-1 procure/verify/recruit · W0-2 technical spike · W0-3 demand+teardown+policy · **W0-4 optional D-1 rework buffer** | `W0_Validation_Plan` §1/§3 |
| W17–18: does not fit in the "17–21 days" slot | Fixed-SLA claim **removed**; W17–18 = closed test + application, **W19–20 external review buffer**; verify the official SLA in A-28 | `PRD` §8 · `W0_Validation_Plan` A-28 |
| P0 "≈30" is really 34; changelog D-02 unrelated; version date | **P0 = 35** (34 from v1.1 + new FR-56; FR-33b was P1, so deleting it does not change the P0 count) written explicitly; D-02 reference removed; same-day date note + v1.3-from-W0 rule | `PRD` §0/§6/§12 · header of this file |

---

## 2. Technical / policy gaps

| Review item | Fix |
|---|---|
| Remove `READ_MEDIA_*`; SAF needs no permission; Play photo/video declaration | **Removed** from allow-list; FR-47 SAF-only; [S30] | 
| FR-16 `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, FR-39 FGS type missing | `mediaPlayback` added; **no FGS for FR-39** — the server is bound only to the foreground Activity (this avoids the specialUse declaration) |
| Play Console FGS declaration form + video | W13–14 deliverable + `W0/protocols.md` P10 script [S3b] |
| Android 15 `dataSync` 6h/24h limit; user-initiated data transfer jobs (API 34+) | **FR-31 redesign:** primary = user-initiated data transfer job / WorkManager + **in-app progress**; `dataSync` FGS only as fallback with `onTimeout()` [S26][S27] |
| No notification shade on TV | Download progress **in-app** (FR-31 acceptance) |
| Google sign-in in embedded WebView = `disallowed_useragent`, UA bypass is against policy; A-07 compat → policy; FR-33 default desktop UA is also a risk | **A-07 = policy item** [S16][S17][S18]; **FR-33b (`; wv` experiment) deleted**; **FR-56 = honest "not supported" message**; FR-33 UA = **layout only**, guard on `accounts.google.com`; listed in `PRD` non-goals |
| FR-41 predictive keyboard in W2–3 is unrealistic; no baseline/protocol | **FR-41 = snippets + URL shortcuts + suggestions only (P0)**; **FR-41b custom IME = P1**; "≥30%" now comes with a **5 users × 3 forms** protocol (`W0/protocols.md` P6, A-33) |
| FR-43: WebViews usually share one renderer | FR-43 acceptance: callback on **every affected instance**, recreate both active + standby, test `chrome://crash` with **2 WebViews** (P4) |
| FR-13: in-memory Bundle → back/forward history is lost on process death; SPA scroll approximate | **Own nav-history list (URL stack + index) in Room**; back/forward restore in acceptance; SPA/infinite-scroll approximation written explicitly |
| FR-17 license: repo is MIT but sources are mixed (Peter Lowe/MVPS non-commercial); a problem for Pro; do not confirm "MIT" until A-17; official README; 100k domains RAM | **Firm "MIT" claim removed**; **permissive-only curated subset** (MIT/CC BY/CC0), source = official StevenBlack README [S21]; re-check before v2 Pro (A-17); **filter-set RAM counts in NFR-01**, subset cap ≤20k |
| D-10: DFM/SplitCompat complexity is too high for 2–4MB | **D-10 revised: Media3 bundled in both flavors**; NFR-08 = **one single target APK ≤20MB**; S28 only for "why we avoided it" |
| Safe Browsing default OFF = conscious tradeoff | `PRD` §11 decision 13 (founder) + A-18 |
| NFR-11: default favicons bundled, otherwise the first homepage makes a network call | **FR-37 = bundled default speed-dial favicons**; airplane-mode first-run acceptance |

---

## 3. Metrics that cannot be measured

| Review item | Fix |
|---|---|
| "Sessions/week median ≥3" — data never leaves the device | **Metric REMOVED**; replaced by a qualitative opt-in survey + voluntary CSV export (not a KPI) |
| "D7 retention via Play cohorts" = "retained installers", not usage | Label changed: **D7/D30 retained installers (install-retention, NOT usage)**; verify availability in A-29 |
| FR-41 form-time protocol | **5 users × 3 forms**, W0 baseline → same protocol in v1, `W0/protocols.md` P6 |

---

## 4. Plan / store realism

| Review item | Fix |
|---|---|
| 15 FRs in W1–3, W4–6 light | **Rebalanced:** W1–2 = 8 P0, W3–4 = 7 P0, W5–7 = 11 P0, W8–9 = 5, W10–12 = 4, W13–14 = 1+reviews, W15–16 = stores |
| Play TV form-factor opt-in + separate TV quality review (banner/D-pad/leanback rejection) | W15–16 checklist + [S4][S5][S6]; `PRD` §10 risk |
| The 12 testers need TV devices; paid services are risky | Community recruitment of **15–20 TV-owning testers** from W0-1; `W0/procurement-and-sources.md` |
| Chromecast discontinued; new Fire Sticks are Vega; confirm the exact model | Official model/OS table + "do not buy Vega" checklist in `W0/procurement-and-sources.md` §1; Google TV Streamer 4GB/$149.99 [S20]; A-32 |
| No rework buffer for the D-1 fail path | **W0-4 = 1 week optional rework buffer** |

---

## 5. Sources

| Review item | Fix |
|---|---|
| Core decisions still rely on secondary/SEO blogs (R6/R7/R10/R18/R24/R27–R29) | Official replacements: Amazon docs (S8–S15), TV Bro GitHub/Play (S29–S29c), Play vitals (S3a), Play Feature Delivery (S28), StevenBlack README (S21), AdGuard official (S22). Full replacement map in `W0/procurement-and-sources.md` §3 |
| R2 = duplicate of R1, `hl=en-GB_` garbled | **R2 deleted**, S1 only (`?hl=en`) |
| 3 claims the reviewer could not verify (Vega 2.0 Oct 2026, Downloader v2.0.2, target API 36) | **W0-1 official-URL verification tasks** in `W0_Validation_Plan` §4 + `W0/validation-results.md` Section C (S9/S14, S19, S1) |

---

## 6. Strategic note

| Review item | Fix |
|---|---|
| Fire wedge is weak: Google TV + AOSP primary, Fire OS secondary **before D-1** | In **`PRD` §0/§3/§5.2/§10/§11** the primary wedge is now Google TV + AOSP; legacy Fire OS secondary; interviews are also primary-weighted |
| 19-section PRD is heavy; split it; further review rounds add little | **Split into 3 docs:** `PRD_v1.2.md` (product), `TECH_SPEC_v1.2.md` (engineering), `W0_Validation_Plan_v1.2.md` (validation) + 4 `W0/` working files. **v1.3 only from `W0/validation-results.md`** |

---

## 7. W0 start (today)

1. `W0/validation-results.md` opened — master fill-in artifact.
2. `W0/procurement-and-sources.md` — exact models + official source checklist (W0-1).
3. `W0/protocols.md` — P1…P10 scripts (W0-2).
4. `W0/demand-and-competitor.md` — D-1 + TV Bro v3 teardown (W0-3).
5. **W1 blocked** until D-1…D-4 are signed off.
