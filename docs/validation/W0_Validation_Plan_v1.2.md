# W0 VALIDATION PLAN — v1.2 (W0-start edition)
> Translated to English on 2026-12-04. Original wording: commit `8b55834`. Line numbers cited by older reports refer to that commit.

**Date:** 2026-11-27 · **Owner:** founder + 1 Android dev · **Status:** **W0 started** · **Blocks:** W1 (coding)
**Companions:** `PRD_v1.2.md` · `TECH_SPEC_v1.2.md` · `W0/validation-results.md` (master fill-in) · `W0/protocols.md` · `W0/procurement-and-sources.md` · `W0/demand-and-competitor.md`

> **Rule:** v1.3 will be built only from the real results in `W0/validation-results.md`. No more desk reviews. Any assumption not resolved here must be resolved before its `Gate` phase — otherwise the code spec for that phase is tentative.

---

## 1. Why W0 = 3 weeks (not 1 or 2)

In v1.1, W0b had 15 assumptions + demand + teardown in one week — the same overloading was happening again. Now there are **3 separate tracks**, and device-dependent work happens only after procurement:

| Track | Weeks | Work | Dependency |
|---|---|---|---|
| **W0-1 — Procure + verify + recruit** | 1 | Order exact device models/OS, shipping lead time; complete the **official-source checklist** (`W0/procurement-and-sources.md`); recruit **15–20 TV-owning closed-test testers**; confirm Play account type; landing page live | No device needed — **start today** |
| **W0-2 — Technical spike** | 2 | Device-dependent assumptions A-01/02/03/05/12/13/18/23/26 + scripts from `W0/protocols.md`: BT sleep, d3ward x3, 30-min LMK, `chrome://crash` 2 WebViews, first-run mitmproxy, 5×3 form baseline | Devices in hand |
| **W0-3 — Demand + teardown + policy** | 3 | D-1 (waitlist + 5–8 interviews + review mining), TV Bro v3 teardown, A-07 Google OAuth policy, A-20/A-21/A-22/A-24/A-25/A-27/A-28/A-29/A-31/A-33 | Landing page 14-day clock **starts in W0-1** |
| **W0-4 — optional rework buffer** | +1 | **D-1 fail path**: revise wedge/requirements, PRD v1.3 draft | Only if D-1 fails; if it passes, W1 starts earlier |

**Today's Day-1 checklist (W0-1):**
- [ ] Open `W0/validation-results.md`, write owner/date
- [ ] Place the order using the exact model numbers in `W0/procurement-and-sources.md` (**make sure no Vega model arrives**)
- [ ] Verify the 3 "unverifiable" claims in the official source checklist (Section 4)
- [ ] Waitlist landing page live + 14-day clock start
- [ ] Invite 15–20 testers who own a TV device (for the closed test; avoid paid services)
- [ ] Play Console: account type (personal/organization), target API page, TV form-factor page, check the FGS declaration form

---

## 2. Assumptions register (33 rows; fill the status in `W0/validation-results.md`)

| ID | Claim / question | Gate | Track | Status |
|---|---|---|---|---|
| A-01 | BT remote sleep → config change → fullscreen video drop (Complaints #1) | W5 | W0-2 | ⏳ |
| A-02 | TCL endpoints live / telemetry (RE §6) | W0 | W0-2 | ⏳ |
| A-03 | `shouldInterceptRequest` gives the exact stream headers (#21 / Pillar 2, **not #25**) | v1.1 | W0-2 | ⏳ |
| A-04 | Auto-PiP on Home keeps the process alive (#4) | v1.1 | W0-2 | ⏳ |
| A-05 | "95%" and <30/300 baseline (#28) — d3ward/canyoublockit on both apps | W0 | W0-2 | ⏳ |
| A-06 | Netflix deep-link opens the exact title (#12) | v1.1 | W0-2 | ⏳ |
| **A-07 (changed)** | ~~fix OAuth by removing `; wv`~~ → **POLICY ITEM**: Google blocks sign-in in embedded WebViews (`disallowed_useragent`); the UA trick is against policy. Verify official docs + the wording of the FR-56 message | W1 | W0-3 | ⏳ [S16][S17][S18] |
| A-08 | OpenSubtitles free? (quota/ToS) | v2 | W0-3 | ⏳ |
| A-09 | `REQUEST_INSTALL_PACKAGES` on Play | v2 | W0-3 | ⏳ |
| A-10 | Google Sign-In/Drive on Fire TV | v2 | W0-3 | ⏳ |
| A-11 | targetSdk 36 / TV ≥34 official schedule | W0 | W0-1 | ⏳ [S1] |
| A-12 | Old non-updatable WebView on cheap boxes | W0 | W0-2 | ⏳ |
| A-13 | `saveState` scroll/form restore + need for a **nav-history list** | W5 | W0-2 | ⏳ |
| A-14 | `MULTI_PROFILE` availability | v1.1 | W0-2 | ⏳ |
| A-15 | Local WebSocket server can run foreground-only (no FGS) | v1.1 | W0-2 | ⏳ |
| A-16 | 1 active + 1 standby vs 2–3 live (switch latency vs LMK) | W5 | W0-2 | ⏳ |
| **A-17 (changed)** | **The StevenBlack repo is MIT, but the aggregated sources are mixed**: CC BY-NC-SA 4.0 (MVPS), "non-commercial with attribution" (Dan Pollock), CC BY-SA 4.0, CC0. Which permissive-only subset? What about the non-commercial terms in Pro (v2)? Check the official README + `data/` licenses | W8 | W0-3 | ⏳ [S21] |
| A-18 | Safe Browsing call/slowdown on `nogms`; GMS dependency | W0 | W0-2 | ⏳ [S31] |
| A-19 | Play vitals threshold + ACRA self-hosted/F-Droid | W1 | W0-3 | ⏳ [S3a] |
| A-20 | Does Amazon now allow browser registration/default? (Downloader v2.0.2) | W0 | W0-3 | ⏳ [S19] |
| A-21 | Stream sniffer + downloader + `.m3u8` persona → Play/Amazon copy reject? | W13 | W0-3 | ⏳ [S3] |
| A-22 | How much install base is lost at minSdk 26 | W0 | W0-3 | ⏳ [S29] |
| A-23 | `saveState` Bundle size / `TransactionTooLargeException` + 256KB cap | W5 | W0-2 | ⏳ |
| A-24 | Real cost of the device matrix (~$400–600) | W0 | W0-1 | ⏳ |
| A-25 | Vega installed base / when a port is worth it; **Fire OS is still launching** (Amazon blog) | W0 / v2 | W0-3 | ⏳ [S10][S12] |
| A-26 | d3ward reproducible on TV WebView (3 runs variance) | W0 | W0-2 | ⏳ |
| A-27 | Play account personal (12×14 days) or organization (exempt) | W0 | W0-1 | ⏳ [S2] |
| **A-28 (new)** | **Is there an official SLA number or not** for Play production/TV-quality review — the "17–21 days" claim was removed; W19–20 buffer kept | W17 | W0-3 | ⏳ |
| **A-29 (new)** | Is the **"retained installers" / D7 metric** available for the TV form factor in Play Console? (label = install-retention, not usage) | W15 | W0-3 | ⏳ |
| **A-30 (new)** | TV Bro **v3.0.x (Nov 2026)** features — phone companion, DoH, profiles, contextual menu, player, resumable downloads — confirm from Play listing + GitHub releases. **Do ≥3 differentiators remain?** | W0 (D-1) | W0-3 | ⏳ [S29a][S29b] |
| **A-31 (new)** | What video + description the FGS declaration form will ask for `mediaPlayback` + fallback `dataSync` | W13 | W0-3 | ⏳ [S3b] |
| **A-32 (new)** | Chromecast (2GB) discontinued → which gives the low-RAM baseline: a used unit or Google TV Streamer (4GB, $149.99) | W0 | W0-1 | ⏳ [S20] |
| **A-33 (new)** | Can the form-time baseline protocol (5 users × 3 forms) be measured in W0 without the app? (paper/competitor-app proxy) | W3 | W0-2 | ⏳ |

---

## 3. Go / No-Go gates

| Gate | When | Decision |
|---|---|---|
| **D-1 (demand + differentiation)** | W0-3 end | ≥50 waitlist / 14 days **and** ≥5/8 interviews switching intent + 3 repeated pains **and** ≥3 verified differentiators vs TV Bro → **GO**. Fail → **W0-4 rework buffer**, revise wedge/scope |
| **D-2 (technical)** | W0-2 end | If any root cause in A-01/02/03/05/12/13/18/23/26 proves wrong, change that FR in `TECH_SPEC`, then W1 |
| **D-3 (policy/platform)** | W0-3 end | A-07/A-20/A-21/A-27/A-28/A-31 clear; finalize store copy and permissions |
| **D-4 (scope freeze)** | W0-4 end | PRD v1.3 + Tech Spec v1.3 publish → **W1 start** |

---

## 4. Official-source checklist (3 claims the reviewer could not verify personally)

| Claim | Official source | What to confirm | Status |
|---|---|---|---|
| **Vega 2.0 (Oct 2026) + VPKG / release tracks** | Amazon Dev blog `vega-2-0-sdk-launch` (Oct 2026) + App Submission release notes (Nov 16 2026) + Vega run-apps docs | Current wording, which devices are Vega, whether Android APKs can run | ⏳ W0-1 |
| **Downloader v2.0.2 (Mar 2026) browser de-registration** | AFTVnews official version history | Exact changelog wording + Amazon policy reason | ⏳ W0-1 |
| **target API 36 schedule (31 Aug 2026) + TV ≥34** | Play Console Help `answer/11926878` | Current wording, TV exception, extension deadline has passed | ⏳ W0-1 |

The other secondary/SEO references (R6/R7/R10/R18/R24/R27–R29 from v1.1) have been replaced with official ones — full mapped list in `W0/procurement-and-sources.md`. **The R2 duplicate and the garbled `hl=en-GB_` URL were removed.**

---

## 5. Device matrix (exact models `W0/procurement-and-sources.md`)

| Device | Why | Note |
|---|---|---|
| **2GB Google TV baseline** — used Chromecast w/ Google TV (2GB) or 1GB/2GB AOSP box | NFR-01/06 low-RAM | Chromecast discontinued [S20]; **Google TV Streamer has 4GB, not for the low-RAM test** |
| Google TV Streamer (4GB, $149.99) | Current-gen Google TV + TV quality review | Official Google Store [S20] |
| **Fire OS device — exact model verify**: 4K Plus 2025 `AFTMA08C15` (Fire OS 8 / API 30) or 4K Max 2nd gen | Secondary wedge, `nogms`, 1GB-ish | **4K Select 2025 `AFTCA002`, 4K 3rd gen 2026 `AFTCR001`, HD 2026 `AFTCL001` = Vega OS 2.0 → do not order** [S10][S11] |
| Nvidia Shield / Sony-TCL-Hisense built-in Google TV | OEM remote + config-change | Borrow / retail demo |
| Cheap AOSP box (no Play) | Old WebView + sideload | — |
| Emulator API 26/30/34/36 | Compatibility sweep | free |
| *(optional)* Vega Stick 4K Select | A-25 port feasibility | Separate SDK/.vpkg |

---

## 6. W0 deliverables

| File | Output |
|---|---|
| `W0/validation-results.md` | Result of every A-row + evidence link/screenshot path; D-1..D-4 sign-off |
| `W0/protocols.md` | Actual logs from the scripts: BT sleep x10, d3ward x3, 30-min LMK, `chrome://crash` 2 WebViews, mitmproxy first-run, 5×3 form baseline |
| `W0/procurement-and-sources.md` | Ordered models + invoices + official-source verification status |
| `W0/demand-and-competitor.md` | Interview notes, waitlist numbers, TV Bro v3 feature matrix, verdict on the 6 differentiators |
| **→ `PRD_v1.3.md` / `TECH_SPEC_v1.3.md`** | Only from these results, in W0-4 |

---

### Key official sources (full list in `W0/procurement-and-sources.md`)
[S1] https://support.google.com/googleplay/android-developer/answer/11926878?hl=en · [S2] https://support.google.com/googleplay/android-developer/answer/14151465?hl=en · [S3] https://support.google.com/googleplay/android-developer/answer/17517561 · [S3a] https://support.google.com/googleplay/android-developer/answer/9844486?hl=en · [S3b] https://support.google.com/googleplay/android-developer/answer/13392821?hl=en · [S16] https://developers.google.com/identity/openid-connect/reference · [S17] https://developers.google.com/identity/siwg/best-practices · [S18] https://developers.google.com/identity/protocols/oauth2/resources/best-practices · [S19] https://www.aftvnews.com/downloader/history/ · [S20] https://store.google.com/product/google_tv_streamer?hl=en-US · [S21] https://github.com/StevenBlack/hosts/blob/master/readme.md · [S29a] https://github.com/truefedex/tv-bro/releases · [S29b] https://github.com/truefedex/tv-bro/blob/master/README.md · [S31] https://chromium.googlesource.com/chromium/src.git/+/master/android_webview/browser/safe_browsing/README.md
