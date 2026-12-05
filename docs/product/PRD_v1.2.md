# PRD — Next-Gen Android TV Browser (Product)
> Translated to English on 2026-12-03. Original wording: commit `8b55834`. Line numbers cited by older reports refer to that commit.

**Working title:** TVBrowse · **Version:** 1.2 (W0-start edition) · **Date:** 2026-11-27
**Status:** Review fixes done → **W0 started; W1 (coding) is blocked until this document is updated with the W0 results**
**Document set:** `PRD_v1.2.md` (this file) · `TECH_SPEC_v1.2.md` · `W0_Validation_Plan_v1.2.md` · `W0/` working files · `CHANGELOG_v1.2.md`
**History:** `TV_Browser_PRD_v1.0.md`, `TV_Browser_PRD_v1.1.md` (same-day iterations — so the date is the same; the revision ID differs. **v1.3 will be built only from the real W0 results, not from desk reviews.**)

---

## 0. One-page summary

| | |
|---|---|
| **Problem** | BrowseHere v8.0.770 = TCL fork of the Android 4.x AOSP Stock Browser (Java, minSdk 14/target 23, WebView, telemetry, legacy permissions; no ad-block engine / native player / downloader UI). 28 complaints → 7 clusters. |
| **Insight** | It is "best" not because it is good — it is **pre-installed on TCL**. The 28 complaints come from TCL users; our wedge is different → **demand is still unverified** (Section 3, D-1 gate). |
| **Primary wedge (changed in v1.2)** | **Google TV / Android TV boxes + generic AOSP boxes = PRIMARY.** **Legacy Fire OS = SECONDARY** (Vega OS and the Amazon browser policy keep shrinking this base). This decision was taken **before D-1**. Roku excluded. |
| **Real competitor** | **TV Bro** — free, OSS, remote-first, tabs/bookmarks/history, ad-block + popup blocking, download manager, voice, UA switch, embedded video player, WebView+GeckoView. In Nov 2026 **v3.0.x** also added a phone companion app, DoH, profiles, contextual menu, resumable downloads → W0 teardown is mandatory. |
| **Our bet** | Kotlin + Compose for TV + System WebView (behind an engine abstraction) + D-pad-first input + 1 active WebView (+1 optional standby, hard ceiling 2) + renderer-crash resilience + bundled ad-block + native player + **zero telemetry, zero mandatory backend, v1 completely free**. |
| **Honest limits** | YouTube/first-party ads will not be blocked · **No Google sign-in support** (Google OAuth policy blocks embedded WebViews — we will not bypass it with the UA) · No DRM/Netflix-in-WebView · no "95%" claim. |
| **Scope** | **P0 = v1 (W1–W16) = 35 FR** · **P1 = v1.1 (after RC)** · **P2 = v2/explore**. Full FR index in `TECH_SPEC_v1.2.md`. |
| **Config** | minSdk 26 (proposal) · targetSdk 36 · flavors `gms` + `nogms` · Media3 **bundled in both flavors** (no DFM/SplitCompat). |
| **Timeline** | **W0 = 3 weeks** (+ optional W0-4 rework buffer) → **W1–16 build** → W17–18 closed test + production application → **W19–20 external review buffer**. No fixed review SLA claim. |
| **Cost** | Play $25 · Amazon free · domain ~$10–15/yr · **devices ≈ $400–600** (Chromecast discontinued → Google TV Streamer $149.99 or a used 2GB unit) · no paid API. |
| **First gate** | **W0** = technical assumptions + demand (D-1) + competitor teardown + official-source/policy check + procurement. No code freeze without it. |

---

## 1. Problem & evidence

Browsing on Android TV is designed with phone/PC assumptions, but the TV has only D-pad + OK + Back, 1–2 GB RAM, a 10-foot screen, and a Bluetooth remote that sleeps after 2–5 min. BrowseHere handles all of this with 2012 code → fullscreen video drops, LMK process kills, a jerky/double cursor, weak ad-block, painful typing, no downloads, and broken sites such as Facebook/Google.

**Evidence caveat:** the 28 complaints come from **TCL/BrowseHere** users. BrowseHere is not pre-installed on the target devices — the pain points are transferable, but **demand is not proven**.

| Source | Confidence |
|---|---|
| `BrowseHere_Reverse_Engineering.md` (static APK analysis) | Medium — the APK was not executed |
| `Better_Android_TV_Browser.md` (20 architecture answers) | High — engineering baseline |
| `Users_Complaints_...md` (28 → 7 pillars) | Medium-Low — root causes were inferred |
| Official Play / Amazon / Android / Google Identity docs (full list `W0/procurement-and-sources.md`) | High for platform/policy |

**JTBD:** *"On the TV, without picking up my phone, using the remote, without ads, I want to comfortably use my own (legal/local) videos and links — and my data should not go to any server."* (translated from Roman Urdu)

---

## 2. Goals & Non-goals

**Goals (v1)**
1. 100% navigable with the D-pad, 60fps cursor + spatial jump + edge auto-scroll.
2. Stable on 1–2 GB RAM: max 2 live WebViews, disk-based tab + **nav-history** restore, no app crash when the renderer is killed.
3. Bundled ad-block + popup/new-window guard with **a single benchmark (d3ward)** and honest coverage.
4. Native player for user-provided/direct streams (resolution/subtitles/seek).
5. Zero telemetry by default, minimal permissions, modern security defaults, **v1 free**.
6. Google TV + legacy Fire OS + AOSP sideload from one codebase.

**Non-goals (v1)**
- Shipping our own *system WebView provider* (Android does not allow it). **But** the app can bundle its own engine (GeckoView) → P2 gate, `TECH_SPEC` D-01.
- GeckoView / YouTube ad-block / DRM bypass / Netflix-in-WebView / **Google sign-in**.
- **UA manipulation to bypass Google OAuth** (`; wv` removal experiment **removed** — FR-33b deleted).
- **Vega OS port** (separate OS/SDK/`.vpkg`) · Roku/webOS/Tizen · TCL libs · Pie Menu.
- Cloud accounts, sync, IAP/Pro, ad networks, paid APIs, `READ_MEDIA_*`, `REQUEST_INSTALL_PACKAGES` on Play build.
- Relying on "default browser" registration on Fire TV.
- **Custom predictive IME in v1** (FR-41b → P1).

---

## 3. Users & Demand validation (D-1 gate)

| Persona | Device | Need | In v1 |
|---|---|---|---|
| **A. Local-media / sideload utility** | AOSP box, Google TV box, legacy Fire OS | Own/self-hosted `.mp4`/`.m3u8`, USB files, APK sideload, subtitles. *Keywords such as "free movies/IPTV" are banned in store copy.* | FR-22…28, FR-31 |
| **B. Couch browser** | Google TV / Android TV | Facebook, news, YouTube, search, forms | FR-33, FR-41, FR-50, FR-56 |
| **C. Privacy / ad-block user** | Google TV box, Mi Box, legacy Fire OS | Ads/popunders stopped, no tracking | FR-17…21, zero telemetry |

**W0 deliverables** (protocol in `W0/demand-and-competitor.md`):
1. Competitor review mining: TV Bro Play/GitHub reviews, Amazon Silk reviews, r/FireTV, AFTVnews comments → top 10 missing themes. Question: *"Why would someone leave TV Bro and take this?"* (translated from Roman Urdu)
2. **5–8 interviews** with Google TV + AOSP box users (primary wedge), 2–3 legacy Fire OS (secondary).
3. Landing page + waitlist for 14 days, channel-wise signups (Google TV / AOSP / Fire OS).
4. Store keyword check (Play + Amazon) for "TV browser adblock" etc.

**Go/No-Go D-1 (founder to confirm the thresholds):** ≥50 waitlist signups / 14 days **and** explicit switching intent in ≥5/8 interviews + 3 repeated pain points **and** ≥3 verified differentiators vs TV Bro (Section 5). **Fail path:** revise wedge → **W0-4 (1-week rework buffer)**; only then does W1 start.

---

## 4. Product principles

1. **D-pad first** — every action with Back + OK + D-pad.
2. **Memory discipline** — the WebView is an optional part of a tab; max 2 live; **the in-memory filter-list set also counts in the RAM budget**.
3. **Privacy as feature** — zero user data collection, opt-in analytics, **no feature makes a network call on first run** (default favicons bundled).
4. **Graceful degradation** — `WebViewFeature` guards; GMS features absent in `nogms`.
5. **Engine abstraction** — `BrowserEngine` interface.
6. **Verify before claim** — no root cause / "95%" / review-SLA goes into marketing until it is measured/official.
7. **Honest coverage** — stating the YouTube ads and Google sign-in gaps is mandatory.
8. **Store-policy-safe** — no copyright-download messaging, no DRM circumvention, no hidden installer.

---

## 5. Competitive landscape & platform strategy

### 5.1 "Why switch?" (differentiator hypotheses — verify in W0)

| # | Differentiator | What TV Bro does today |
|---|---|---|
| 1 | URL/search-first UI + 60fps cursor physics/spatial jump | No URL bar/search on home, Back opens the menu (Play review complaint); cursor improvements are in v3 but no 60fps spec |
| 2 | Renderer-kill + process-death resilience + explicit RAM budget | no documented `onRenderProcessGone` policy / 30-min LMK budget |
| 3 | TV-grade native HLS player: resolution/audio/subtitle UI | has an "embedded optimized video player" — **feature-parity check in W0 is required** |
| 4 | Zero-telemetry + minimal-permission promise **in writing** | it is OSS/transparent, privacy positioning differs |
| 5 | Per-site rendering profiles + honest ad-block reporting | has UA switch + configurable ad-block list → parity risk |
| 6 | Maintained `nogms` build on both stores | Play + sideload; Amazon presence to verify in W0 |

**⚠️ W0 finding (already):** TV Bro **v3.0.x (Nov 2026)** has a *phone companion app*, custom DNS/DoH, profiles with PIN, contextual menu, direct navigation mode, new TV-optimized ad blocker, resumable downloads, embedded video player. So our phone remote (FR-39) is **not a killer feature but a parity feature** — do not build a marketing claim on it. **If ≥3 differentiators are not verified → redefine the product.**

### 5.2 Platform reality

| Channel | Flavor | Status |
|---|---|---|
| Google Play / Google TV / Android TV | `gms` | **PRIMARY.** Play TV form-factor **opt-in + separate TV quality review** (320×180 opaque banner, 16:9 actual-UI screenshots, D-pad/leanback) — in W15–16 [S4][S5][S6]. New personal accounts: 12 testers/14 days closed test [S2]. |
| Generic AOSP boxes / GitHub / F-Droid | `nogms` | **PRIMARY.** APK pipeline, Firebase-free build, user-triggered update check. |
| Amazon Appstore — **legacy Fire OS only** (e.g. 4K Plus 2025 `AFTMA08C15` Fire OS 8, 4K Max 2nd gen) | `nogms` | **SECONDARY.** According to Amazon's official device specs, 4K Select 2025, 4K 3rd gen 2026, HD 2026 = **Vega OS 2.0**; Android APKs do not run on them [S10][S11]. Amazon has said it will keep launching Fire OS devices, but the new sticks are on Vega [S12]. Strict browser policy: Downloader v2.0.2 (Mar 2026) removed browser registration on Fire TV [S19]. |
| Amazon — **Vega OS** | — | **v1 excluded.** Linux/React Native, `.vpkg`, separate SDK, developer-mode sideload only [S8][S9][S13]. The Amazon Appstore now offers separate release tracks for Fire OS (APK/AAB) and Vega (VPKG) [S14]. Cloud app streaming exists for select apps, but local network/USB/PiP are unsupported [S15]. |
| ~~Roku~~ | — | Not Android, does not allow browsers. |

**Policy:** Play allows in-app ad-block browsers (blocking only inside themselves) [S7], but prohibits **streaming apps that enable downloading copyrighted content without authorization** [S3]. Google **blocks sign-in in embedded WebViews** (`disallowed_useragent`) and treats it as against OAuth policy [S16][S17][S18] — so no UA bypass, an honest message instead (FR-56).

---

## 6. Scope & priorities (canonical legend)

| Pri | When | Count | Where it is written |
|---|---|---|---|
| **P0** | **v1 = W1–W16** | **35 FR** | `TECH_SPEC_v1.2.md` Section 1 |
| **P1** | **v1.1 = +6–8 weeks after RC** | FR-09/10/16/18/19/25/27/31b/34/35/36/38/39/41b/47/51/52/53b/54 | same |
| **P2** | v2 / explore | FR-20/28/32/40, GeckoView gate, Vega port | same |

> **Legend fix:** **no** P1 item is in the W1–W16 roadmap (FR-47/51/52/53b/54 are now in v1.1 only). Each FR's `Phase` column is in `TECH_SPEC`.

**Suggested cut-option (if 16 weeks is not approved):** native player (FR-23/24) + full downloader (FR-31) → v1.1; P0 keeps only `onShowCustomView` + "Open with" + basic `setDownloadListener` → ~11–12 weeks, but fewer differentiators.

---

## 7. Success metrics (unmeasurable ones removed)

| Metric | Target | Measurement — no server-side event |
|---|---|---|
| d3ward ad-block score | ≥70% (final after W0 baseline) | CI + 3 manual runs |
| Total PSS (app + renderer + GPU) | ≤250MB idle **with 10 tabs** · ≤400MB 1080p HLS · ≤300MB peak on 1GB | `dumpsys meminfo` all PIDs + `gfxinfo` |
| 30-min scripted session | **0 LMK kills, 0 renderer-crash exits** | `W0/protocols.md` |
| User-perceived crash rate | **internal target ≤0.3%** | Play Console Android vitals (`gms`) |
| Penalty floor (**not a target**) | 1.09% crash / 0.47% ANR / 8% per-device | official [S3a] |
| `nogms` crash signal | opt-in ACRA sample — **not a population claim** | self-hosted ACRA, clearly labeled |
| First-run network calls | 0 (app code) | mitmproxy |
| **D7/D30 "retained installers"** | ≥25% at D7 | **Play Console statistics — label: this is app install- retention, NOT USAGE** |
| Usage signal (**not a KPI**) | qualitative | opt-in in-app survey + voluntary CSV export of on-device counters; **"median sessions/week ≥3" metric REMOVED** (data never leaves the device) |
| Form-time (FR-41) | ≥30% lower than the W0 baseline | **5 users × 3 forms usability protocol** (`W0/protocols.md`) |
| Play rating / store mix | ≥4.2 after 500 installs | Store consoles |

---

## 8. Roadmap (rebalanced; final after W0)

**W0 = 3 weeks** (W0-1 procurement + official sources · W0-2 technical spike · W0-3 demand + teardown + policy) + **optional W0-4 = D-1 fail rework buffer**.

| Phase | Weeks | P0 load | Deliverable / gate |
|---|---|---|---|
| Core shell | W1–2 | 8 | FR-01/07/08/37/43/48/53-structure/56 · D-pad page load + renderer-crash survive |
| Input | W3–4 | 7 | FR-02/03/04/05/06/41/46 · 60fps + double-cursor zero |
| Tabs / data / compat | W5–7 | 11 | FR-11…15, 13 nav-history, 29/30/33/49/50 · 10 tabs @ ≤250MB, 0 kills/30min |
| Ad-block | W8–9 | 5 | FR-17/21/44/45/55 · d3ward ≥70%, license NOTICE |
| Media | W10–12 | 4 | FR-22/23/24/26 · HLS + subtitles on both flavors |
| Downloads + policy copy | W13–14 | 1 + reviews | FR-31, in-app progress, A-21 store-copy pre-review, FGS declaration video |
| Compat / flavors / stores | W15–16 | — | `nogms` build, Play TV form-factor opt-in + TV assets, Amazon submission, **closed test launch (12 TV-owning testers)**, D-pad/TalkBack audit, buffer |
| Closed test → apply | W17–18 | — | 14-day clock complete → production access application |
| **External review buffer** | **W19–20** | — | Play production + TV quality review, Amazon review. **No fixed "17–21 days" SLA claim** — verify the official number (A-28). |
| v1.1 | +6–8 | P1 | FR-09/10/16/18/19/25/27/31b/34/35/36/38/39/41b/47/51/52/53b/54 |
| v2 | explore | P2 | FR-20/28/32/40, GeckoView gate, Vega decision |

> **Load imbalance fix:** the 15 items of W1–3 are now in W1–2 (8) + W3–4 (7); the heavy tab/renderer/persistence work is in W5–7. The **W0-4 buffer** is kept for the D-1 fail path.

---

## 9. Cost & monetization

| Item | Cost |
|---|---|
| Play account $25 · Amazon free · domain/static ~$10–15/yr | ~$35–40/yr first year |
| **Test devices ≈$400–600 one-time** | Google TV Streamer (4GB, $149.99 [S20]) or used Chromecast 2GB; Fire OS 4K Plus/4K Max exact model verify; 1GB AOSP box; Shield/borrowed TVs; optional Vega unit. `W0/procurement-and-sources.md` |
| Play closed testing | $0 community recruitment (15–20 TV-owning testers); paid services risky |
| Paid APIs / crash reporting | $0 (Play vitals + self-hosted ACRA) |

**v1 = 100% free, no IAP/Pro/ads/data-sale.** Pro (v2) means 3 separate billing paths + network verification + a privacy conflict → separate go/no-go decision (Section 11). Donation link only on the About screen.

**Maintenance:** bundled filter refresh every release, WebView fragmentation, per-site quirks, Play/Amazon policy, annual target-API bump, Vega installed-base monitoring.

---

## 10. Risks (top)

| Risk | Mitigation |
|---|---|
| **Demand ≠ evidence** | D-1 + W0-4 buffer |
| **TV Bro parity (phone companion, DoH, profiles, player in v3)** | Verify the 6 differentiators in W0; if fewer than ≥3 hold, redefine |
| **Fire wedge shrink (Vega + Amazon policy)** | **Primary wedge already moved to Google TV + AOSP**; Fire OS secondary |
| **Google OAuth policy / `disallowed_useragent`** | FR-56 honest message; no UA bypass; default desktop UA for layout only |
| **Play/Amazon piracy-adjacent rejection** | FR-25/31 guardrails, persona reframe, W13–14 copy pre-review, A-21 |
| **Play TV quality review rejection** (banner/D-pad/leanback/screenshots) | W15–16 dedicated checklist [S4][S5][S6] |
| **Ad-block license (aggregated sources mixed, some non-commercial)** | A-17: permissive-only curated subset + official StevenBlack README [S21]; re-check before v2 Pro |
| **Recruiting 12 TV testers** | Community recruitment from W0-1, 15–20 buffer; avoid paid services |
| **YouTube ad expectation** | FR-55 honest copy; DNS/hosts cannot stop it [S22] |
| Safe Browsing default OFF = privacy↔security tradeoff | **Conscious decision → Section 11 (D-6)** |
| Typing cluster partial in v1 | FR-41 snippets/shortcuts P0; custom IME + phone remote P1 |
| Scope / 35 P0 / unverified roots | W0 freeze + `W0_Validation_Plan` assumptions register |

---

## 11. Open decisions (founder)

1. Name/brand · 2. **Confirm wedge: Google TV + AOSP primary (recommended)** · 3. v1 free (recommended) · 4. 16 weeks vs cut-option · 5. minSdk 23→26 · 6. Confirm targetSdk 36 in Play Console · 7. Play account personal vs organization (closed-test exemption) · 8. Vega port in v2 or skip · 9. Stream sniffer/download-video scope (policy) · 10. Filter list = permissive-only curated subset + d3ward benchmark · 11. FR-39 phone remote P1 (parity feature) · 12. Device budget ~$400–600 · 13. **Safe Browsing default OFF (privacy) vs ON-with-disclosure (security)** — conscious tradeoff, final after the A-18 result in W0-2.

---

## 12. Document map & next step

| File | What it is |
|---|---|
| `PRD_v1.2.md` | Product: problem, goals, demand, competitors, wedge, metrics, roadmap, cost, risks, decisions |
| `TECH_SPEC_v1.2.md` | 35 P0 + P1/P2 FR tables, NFR, architecture/ADR, **permissions allow-list**, security, traceability |
| `W0_Validation_Plan_v1.2.md` | W0 3-week schedule, assumptions register, device matrix, official-source checklist, D-1 |
| `W0/validation-results.md` | **Master fill-in artifact for W0** — the results will be written here |
| `W0/protocols.md` | BT sleep, d3ward, 30-min LMK, renderer crash, first-run capture, 5×3 form usability |
| `W0/procurement-and-sources.md` | Exact device models/OS + official source verification checklist |
| `W0/demand-and-competitor.md` | Interview guide, waitlist/D-1 scorecard, TV Bro v3 teardown template |
| `CHANGELOG_v1.2.md` | Item-by-item fix map for this review |

**Next step now:** open `W0/validation-results.md` and start W0-1 (procurement + official sources). **v1.3 will be built from the W0 results — no more desk reviews.**

---

### Key official sources (full list in `W0/procurement-and-sources.md`)

[S1] Play target API: https://support.google.com/googleplay/android-developer/answer/11926878?hl=en · [S2] Play closed testing: https://support.google.com/googleplay/android-developer/answer/14151465?hl=en · [S3] Play policy (IP/FGS/etc.): https://support.google.com/googleplay/android-developer/answer/17517561 · [S3a] Android vitals: https://support.google.com/googleplay/android-developer/answer/9844486?hl=en · [S4] TV form-factor opt-in: https://support.google.com/googleplay/android-developer/answer/13295490?hl=en · [S5] TV quality guidelines: https://support.google.com/googleplay/android-developer/answer/18058043 · [S8]–[S15] Amazon Vega/Fire OS/app-submission docs · [S16]–[S18] Google Identity OAuth/embedded-WebView policy · [S21] StevenBlack README · [S22] AdGuard official (YouTube ads) · [S20] Google Store Streamer.
