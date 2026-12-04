# W0 — VALIDATION RESULTS (master fill-in)
**Owner:** QA agent (W1-0, step 0.1) · **Start date:** ____________ · **Last updated:** 2026-12-04 (W0 closed)
**Companion:** `../W0_Validation_Plan_v1.2.md` · **Rule:** har result ke saath evidence (screenshot/log path ya official URL) likhein. **v1.3 sirf is file se banegi.**

> **Status vocabulary (AGENTS.md §6, per audit item C-21):** use only `PASS` · `FAIL` · `BLOCKED` · `NOT TESTED` · `UNVERIFIED`. Mapping from the old emoji set: ⏳ pending / 🔍 in progress → `NOT TESTED` (or the specific status below); ✅ confirmed → `PASS` only if actually executed and passed; ❌ disproved → `FAIL`; ⚠️ partial → `NOT TESTED` or `UNVERIFIED` as noted per row. **Never write `PASS` for founder-manual-only evidence** (no logs) — use `UNVERIFIED`.
>
> **W0 closure rule:** closing W0 does **not** turn any `UNVERIFIED`/`NOT TESTED` item into `PASS`. These statuses are carried into v1.3 honestly (e.g. "Demand (D-1) DEFERRED, not validated" and "A-01 UNVERIFIED"). Source of every fill: `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` §2 and `reports/W0/D3_LEAD_MEMO.md` §6 / `docs/research/policy-D3.md`.

---

## A. Assumptions register (results)

| ID | Status | Result (1–2 lines) | Evidence (file path / URL) | FR/PRD me kya badla? |
|---|---|---|---|---|
| A-01 | UNVERIFIED | BT remote sleep → config change → fullscreen video drop. Founder by hand reports remote "perfect" (no counts, no logs). 3 ADB diagnostic trials showed no drop/recreation, but the diagnostic is **not** P1 evidence. | `reports/W0/logs/M3/Haier_MatrixTV_CE_28848eb/FOUNDER_REPORT.md` (physical-founder, Locked) + `reports/W0/P1_DIAGNOSTIC_LEAD_REVIEW.md` (diagnostic, not P1) | Keep D-09 `configChanges` lock + FR-13/FR-43 durability as **defensive**. Run a logged P1 (10 Locked + 3 Unlocked, physical remote) on the real app before the closed test (W15). |
| A-02 | NOT TESTED | TCL/BrowseHere first-run endpoints + telemetry not captured. | — (no competitor first-run capture done) | Competitor research only. Our own 0-call first run (NFR-11) is tested in W1 QA (P5). |
| A-03 | NOT TESTED | `shouldInterceptRequest` gives exact stream headers — v1.1 gate (MediaSniffer is P1). | — | Defer to v1.1. |
| A-04 | NOT TESTED | No W0 evidence. | — | — |
| A-05 | UNVERIFIED | "95%" and <30/300 ad-block baseline unmeasurable: d3ward is archived (BLOCKED). plain-WebView control on Turtlecute ×3 = **16 / 9 / 11 %** (median 11 %) on `28848eb`; BrowseHere and TV Bro were **not** measured. | `reports/W0/logs/M3/Haier_MatrixTV_CE_28848eb/FOUNDER_REPORT.md` (P2 plain-WebView control) | **No "95%" claim anywhere.** v1.3 takes F-H7 (KPI source → Turtlecute + plain-WebView control). The empty-200 validity question stays open (`protocols.md` P2). |
| A-06 | NOT TESTED | No W0 evidence. | — | — |
| A-07 (Google OAuth policy) | UNVERIFIED | Embedded-WebView Google OAuth is blocked by policy (`disallowed_useragent`); verified via official quotes (desk research). On-device behaviour **NOT TESTED**. | `docs/research/policy-D3.md` §1 (D-01/D-02/D-04/D-05/D-06) | FR-56 honest "Google sign-in can't open here" message (C-2); no UA trick, no "open in another browser" (TV-WB). |
| A-08 | NOT TESTED | No W0 evidence. | — | — |
| A-09 | NOT TESTED | No W0 evidence. | — | — |
| A-10 | NOT TESTED | No W0 evidence. | — | — |
| A-11 (target API 36) | PASS (desk: official policy page) | Mobile apps must target API 36 from 31 Aug 2026; TV apps must target ≥34 (new) / ≥33 (existing); extension to 1 Nov 2026. TECH_SPEC NFR-07 `targetSdk 36` satisfies both. | `reports/project-audit/MARKET_POLICY_AUDIT.md` (L22, G9, L255) | — |
| A-12 | UNVERIFIED | "Cheap boxes ship an old, non-updatable WebView" not confirmed: the Haier WebView **auto-updated 157 → 158** (30 Nov–4 Dec), so this device is unaffected. No cheap/low-RAM box was available (F-05 open). | `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` §2 (physical-log) | Keep min-WebView-version + missing-package guards. Test on a 1–2 GB box by W5 (F-05). |
| A-13 (nav-history) | UNVERIFIED | `saveState` scroll/form restore + need for a nav-history list. Emulator tab restore + one physical signal (`STACK_NAV diverges=true`, founder F2 stale root). WebView history alone is not a reliable Back model. | `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` §2 (emulator + physical-log `356c527`) | During the live session the WebView's back/forward list is the truth and the app mirrors it. The app copy (memory W1–2, Room W5–7) is only for restore after a renderer crash or process death (W-8, per `reports/W1/V1_3_CHANGE_LIST.md`). |
| A-14 | NOT TESTED | No W0 evidence. | — | — |
| A-15 | NOT TESTED | No W0 evidence. | — | — |
| A-16 | NOT TESTED | No W0 evidence. | — | — |
| A-17 (filter licenses) | NOT TESTED | No W0 evidence. | — | — |
| A-18 (Safe Browsing) | NOT TESTED | Safe Browsing on `nogms`: calls / slowdown / GMS dependency not timing-tested on device. | `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` §2 (static/emulator: harness defaults OFF, runtime toggle) | Founder decided (FD-6 / F-20, 2026-12-05): Safe Browsing ON in `gms` (disclosed), OFF in `nogms`, `MetricsOptOut=true` in both. Timing is measured in W1 P5. |
| A-19 (vitals/ACRA) | NOT TESTED | No W0 evidence. | — | — |
| A-20 (Amazon browser policy) | UNVERIFIED | Amazon restricts third-party browser apps on Fire TV; Vega OS can't run APKs (needs VPKG). Founder decided **Fire OS sideload-only, Vega not supported** (F-D2). | `docs/research/policy-D3.md` §1 (D-26/D-27/D-28) + `reports/W0/D3_LEAD_MEMO.md` §6 (F-D2) | Fire OS = sideload or case-gated store; Vega not reachable with APK. |
| A-21 (store copy) | UNVERIFIED | Play IP policy bans encouraging infringement; verified via official quotes (desk). Reviewer outcome **UNKNOWN**. Founder kept FR-31 with C-4 rules (F-D3). | `docs/research/policy-D3.md` §1 (D-11/D-13/D-30) + `reports/W0/D3_LEAD_MEMO.md` §6 (F-D3) | FR-31 files only, refuse streams (C-4); banned-word list → release gate (C-6). |
| A-22 (minSdk 26) | NOT TESTED | No W0 evidence. | — | — |
| A-23 (Bundle size) | UNVERIFIED | `saveState` Bundle size / `TransactionTooLargeException` 256 KB cap — emulator only (`SESSION_RESTORE_BUNDLE` logging + guard). | `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` §2 (emulator) | Keep the 256 KB cap. App-owned `TabState` in Room is primary, the Bundle is only a hint. |
| A-24 (device cost) | NOT TESTED | No W0 evidence. | — | — |
| A-25 (Vega) | NOT TESTED | No W0 evidence (Vega claims unverified). | — | — |
| A-26 (d3ward reproducibility) | BLOCKED | d3ward reproducible on TV WebView — **BLOCKED** (archived, no score). Replacement (Turtlecute) measured: 3 complete runs, range **9–16 %** (7 points). Wi-Fi / Private DNS state was not recorded. | `reports/W0/logs/M3/Haier_MatrixTV_CE_28848eb/FOUNDER_REPORT.md` (Turtlecute ×3) + `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` §2 (A-26) | F-H7 in v1.3. Record network/DNS state + benchmark SHA on every run (`protocols.md` P2). |
| A-27 (Play account type) | UNVERIFIED | Personal vs organization requirements verified (desk); the explicit "exempt" sentence is **UNVERIFIED**. Founder chose **personal** (F-D1). | `docs/research/policy-D3.md` §1 (D-19/D-20/D-21/D-22) + `reports/W0/D3_LEAD_MEMO.md` §6 (F-D1) | Personal account: 12-tester × 14-day closed test near release (also the deferred D-1 demand signal). |
| A-28 (review SLA) | UNVERIFIED | No official Play / Android TV review SLA found (desk; marked UNKNOWN in source). Buffer recommended. | `docs/research/policy-D3.md` §1 (D-23/D-24; UNKNOWN) | Schedule buffer ~3 weeks per review cycle (C-11). |
| A-29 (retained installers metric) | NOT TESTED | No W0 evidence. | — | — |
| A-30 (TV Bro v3) | NOT TESTED | No TV Bro v3 teardown done (D-1 deferred). | — | Differentiators unproven until A-30 is checked. |
| A-31 (FGS declaration) | UNVERIFIED | FGS form fields / video requirements verified (desk); UIDT declaration need **UNVERIFIED**. Founder: **FR-16 not in v1** (F-D4) → no `mediaPlayback` FGS in the v1 manifest. | `docs/research/policy-D3.md` §1 (D-14/D-15/D-16/D-17) + `reports/W0/D3_LEAD_MEMO.md` §6 (F-D4) | P10 script rewritten (C-9, no PiP); FR-31 file download only (C-4); FR-16 audio-only if shipped. |
| A-32 (2GB baseline device) | NOT TESTED | No W0 evidence. | — | — |
| A-33 (form-time baseline) | NOT TESTED | No W0 evidence. | — | — |

---

## B. Technical test results

| Test | Protocol | Device | Run | Result | Log path |
|---|---|---|---|---|---|
| BT remote sleep x10 (video drop) | `protocols.md` P1 | Haier MatrixTV CE | founder-manual + Codex ADB diagnostic | **NOT TESTED** (founder-manual + Codex ADB diagnostic are **not** P1 evidence) | `reports/W0/logs/M3/Haier_MatrixTV_CE_28848eb/FOUNDER_REPORT.md` (founder-manual, Locked) · `reports/W0/logs/M3/Haier_MatrixTV_CE_356c527/p1/DIAGNOSTIC_REPORT.md` + `reports/W0/P1_DIAGNOSTIC_LEAD_REVIEW.md` (Codex ADB diagnostic, not P1 evidence) · `reports/W0/logs/M3/FOUNDER_MANUAL_2026-11-30.md` (history only) |
| d3ward baseline — BrowseHere | P2 | Haier MatrixTV CE | — | **NOT TESTED** (d3ward archived / BLOCKED — see `protocols.md` P2) | — |
| d3ward baseline — TV Bro | P2 | Haier MatrixTV CE | — | **NOT TESTED** (d3ward archived / BLOCKED — see `protocols.md` P2) | — |
| Ad-block control — plain-WebView (Turtlecute) | P2 | Haier MatrixTV CE `28848eb` | 1 (×3 runs) | **16% / 9% / 11%** (median 11 %), blocklist OFF, harness = plain WebView. Not a d3ward score; control only. | `reports/W0/logs/M3/Haier_MatrixTV_CE_28848eb/FOUNDER_REPORT.md` (P2 plain-WebView control) |
| 30-min LMK session | P3 | | | **NOT TESTED** | |
| `chrome://crash` with **2 WebViews** | P4 | | | **NOT TESTED** | |
| First-run network capture | P5 | | | **NOT TESTED** | |
| Form-time baseline (5 users × 3 forms) | P6 | | | **NOT TESTED** | |
| Service-worker interception | P7 | | | **NOT TESTED** | |
| Cross-origin popup / delayed popunder | P8 | | | **NOT TESTED** | |
| D-pad-only walkthrough (competitor apps) | P9 | | | **NOT TESTED** | |
| Cold start (T-18) | Device checklist T-18 | Haier MatrixTV CE `254b46d` | 5 | **NOT TESTED** (measured on **debug** build only — median **6,910 ms**, not representative of NFR-03 < 2 s; needs the `.bench` build) | `reports/W0/logs/M2/Haier_MatrixTV_CE_254b46d/FOUNDER_REPORT.md` (T-18 median 6,910 ms) · `reports/W0/logs/M2/Haier_MatrixTV_CE_254b46d/LEAD_ANALYSIS.md` ("about 6.9 s … not representative of release") |

**Baseline numbers to record:** total PSS (app+renderer+GPU) idle 10 tabs ______ MB · 1080p HLS ______ MB · 1GB device peak ______ MB · cold start **6,910 ms (debug build, NOT representative — NFR-03 needs the `.bench` build)** · ad-block plain-WebView control (Turtlecute) **16 / 9 / 11 % (median 11 %)** · form median ______ s.

---

## C. Official-source verification (3 unverifiable claims)

| Claim | Official URL check kiya? | Current wording | Verdict |
|---|---|---|---|
| Vega 2.0 (Oct 2026) + VPKG release tracks | ☐ | | |
| Downloader v2.0.2 (Mar 2026) browser de-registration | ☐ | | |
| target API 36 (31 Aug 2026) + TV ≥34 | ☑ | mobile 36, TV ≥34 (new) / ≥33 (existing); extension to 1 Nov 2026 | **PASS (desk: official policy page)** — `reports/project-audit/MARKET_POLICY_AUDIT.md` (L22, G9, L255) |

**Duplicate/garbled references cleanup:** ☐ R2 duplicate hata diya · ☐ `hl=en-GB_` fix · ☐ secondary → official mapping `procurement-and-sources.md` me complete.

---

## D. Demand & differentiation (D-1 scorecard)

> **D-1 verdict: DEFERRED (founder decision 2026-12-03, risk accepted).** Not a GO and not a PASS. See `reports/W0/D1_DEFERRAL_RECORD.md`. Numbers are **not filled** (deferral = no demand evidence). Each part below is **NOT TESTED** at deferral.

| Item | Target | Actual | Evidence |
|---|---|---|---|
| Waitlist signups (14 din) | ≥50 | NOT TESTED (D-1 deferred 2026-12-03; risk accepted) | `reports/W0/D1_DEFERRAL_RECORD.md` |
| Channel split | Google TV ___ / AOSP ___ / Fire OS ___ | NOT TESTED | `reports/W0/D1_DEFERRAL_RECORD.md` |
| Interviews | 5–8 (+2–3 Fire OS) | NOT TESTED | `reports/W0/D1_DEFERRAL_RECORD.md` |
| Explicit switching intent | ≥5/8 | NOT TESTED | `reports/W0/D1_DEFERRAL_RECORD.md` |
| Repeated pain points | ≥3 (list karein) | NOT TESTED | `reports/W0/D1_DEFERRAL_RECORD.md` |
| Verified differentiators vs TV Bro v3 | ≥3 of 6 | NOT TESTED (no teardown; A-30) | `reports/W0/D1_DEFERRAL_RECORD.md` |
| **D-1 verdict** | **GO / NO-GO → W0-4 rework** | **DEFERRED (founder decision 2026-12-03, risk accepted)** | `reports/W0/D1_DEFERRAL_RECORD.md` |

**Top 10 "kya missing hai" themes (review mining):** 1. ____ 2. ____ 3. ____ 4. ____ 5. ____ 6. ____ 7. ____ 8. ____ 9. ____ 10. ____

**TV Bro v3 teardown:** `demand-and-competitor.md` me matrix bharein. Kya hamare 6 differentiator hypotheses me se kaunse bache? ______________________

---

## E. Policy / platform / store checklist

| Item | Result | Evidence |
|---|---|---|
| Google OAuth embedded-WebView policy (FR-56 wording) | UNVERIFIED (policy verified desk; on-device NOT TESTED) | `docs/research/policy-D3.md` §1 (A-07) |
| Amazon browser registration / default-browser (A-20) | UNVERIFIED (founder: Fire OS sideload-only, Vega not supported) | `docs/research/policy-D3.md` §1 (A-20) + `reports/W0/D3_LEAD_MEMO.md` §6 (F-D2) |
| Store-copy piracy pre-review (A-21) — banned keywords list | UNVERIFIED (word list ready; real listing NOT TESTED) | `docs/research/policy-D3.md` §2 + §3 (C-5/C-6) |
| Play account type + closed test requirement (A-27) | UNVERIFIED (personal chosen; explicit exempt sentence UNVERIFIED) | `docs/research/policy-D3.md` §1 (A-27) + `reports/W0/D3_LEAD_MEMO.md` §6 (F-D1) |
| Play TV form-factor opt-in + TV quality checklist (banner 320×180 opaque, 16:9 screenshots, D-pad) | NOT TESTED | — |
| FGS declaration form requirements + demo video script (A-31) | UNVERIFIED (form fields verified desk; UIDT declaration UNVERIFIED; P10 rewritten C-9) | `docs/research/policy-D3.md` §1 (A-31) + `protocols.md` P10 |
| Photo/video permissions removed from manifest plan | NOT TESTED | — |
| Play production / TV review SLA — koi official number mila? (A-28) | UNVERIFIED (no SLA; UNKNOWN) | `docs/research/policy-D3.md` §1 (A-28) |

---

## F. Procurement log

| Device | Exact model / build | OS | Ordered | Arrived | Cost | Verified (Vega nahi) |
|---|---|---|---|---|---|---|
| 2GB baseline | | | | | | ☐ |
| Google TV Streamer / current-gen | | | | | | ☐ |
| Fire OS (secondary wedge) | | Fire OS 8 / API 30 | | | | ☐ **model check** |
| 1GB AOSP box | | | | | | ☐ |
| Shield / built-in Google TV | | | | | | ☐ |
| *(optional)* Vega unit | | Vega OS 2.0 | | | | ☐ |

**Total spend:** ________ · **Testers recruited (TV-owning):** ____ / 15–20

---

## G. Gates & sign-off

| Gate | Verdict | Date | Notes |
|---|---|---|---|
| **D-1** demand + differentiation | **DEFERRED** (risk accepted; not validated) | 2026-12-03 | `reports/W0/D1_DEFERRAL_RECORD.md`. Reopen before paid spend, the closed test, or public listing. |
| **D-2** technical roots | **CLOSED by founder decision, risks accepted** | 2026-12-04 | `reports/W0/W0_TECHNICAL_FINAL_REPORT.md`. No D-2 root cause disproved; most items UNVERIFIED/NOT TESTED → W1 verification tasks. |
| **D-3** policy/platform | **GO with changes** | 2026-12-03 | `reports/W0/D3_LEAD_MEMO.md` §6 (F-D1…F-D4; C-1…C-12). |
| **D-4** scope freeze → **W1 start** | **Open** | — | PRD/TECH_SPEC v1.3 → founder approval → W1 code (`reports/W1/W1_START_PLAN.md`). |

**Changes to carry into v1.3 (sirf yahan se):**
1. D-3 policy changes C-1…C-12 + founder decisions F-D1…F-D4 (`reports/W0/D3_LEAD_MEMO.md` §3–§6; `docs/research/policy-D3.md` §3).
2. W0 lessons L1–L10 (`reports/W0/W0_TECHNICAL_FINAL_REPORT.md` §3).
3. "D-1 DEFERRED, not validated" line at the top of PRD/TECH_SPEC v1.3 (`reports/W0/D1_DEFERRAL_RECORD.md`).
4. A-01/A-12 risk notes: keep D-09 lock + min-WebView guards; logged physical P1 before W15; 1–2 GB box decision by W5 (F-05).
