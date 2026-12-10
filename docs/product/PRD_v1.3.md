# PRD — Next-Gen Android TV Browser (Product)
**Working title:** TVBrowse · **Version:** 1.3 (W1-start edition) · **Date:** 2026-12-04
**Status:** W0 closed (founder decision 2026-12-04). W1 Step 0 documents authorised; W1 coding starts only after **D-4** (founder approves v1.3). **Demand (D-1) DEFERRED, not validated.**
**Document set:** `PRD_v1.3.md` (this file) · `TECH_SPEC_v1.3.md` (sibling doc, parallel agent) · `docs/validation/W0_Validation_Plan_v1.2.md` · `docs/validation/validation-results.md` · `docs/validation/protocols.md` · `docs/research/procurement-and-sources.md` · `docs/research/demand-and-competitor.md` · `reports/W0/*` (W0 records) · `reports/W1/V1_3_CHANGE_LIST.md` (input for both v1.3 docs) · `TV_UI_BASELINE.md` (X-9).
**History:** `TV_Browser_PRD_v1.0.md`, `TV_Browser_PRD_v1.1.md`, `PRD_v1.2.md` (same-day iterations). **v1.3 is built from `reports/W1/V1_3_CHANGE_LIST.md` (D-4 input) — NOT from a desk review.** After D-4 approval, v1.3 is the binding spec and v1.2 becomes history (F-02).

---

## Status lines (v1.3 — binding after D-4)

> These five lines are verbatim in meaning from `reports/W1/V1_3_CHANGE_LIST.md` §A (S-1…S-5).

- **S-1** — **"Demand (D-1) DEFERRED, not validated."** Re-entry triggers: `reports/W0/D1_DEFERRAL_RECORD.md`.
- **S-2** — W0 closed by founder decision 2026-12-04. D-2 closed with accepted risks: A-01, A-05, A-12, A-13 and A-23 are UNVERIFIED; A-02, A-18 NOT TESTED; A-03 deferred (v1.1).
- **S-3** — D-3 policy: GO with changes (F-D1…F-D4).
- **S-4** — Status words follow AGENTS.md (PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED). No emoji status codes.
- **S-5** — Every `W0/...` path is replaced by the real path (`docs/validation/…`, `docs/research/…`, `reports/W0/…`, evidence root `reports/W0/logs/`).

---

## 0. One-page summary

| | |
|---|---|
| **Problem** | BrowseHere v8.0.770 = TCL fork of the Android 4.x AOSP Stock Browser (Java, minSdk 14/target 23, WebView, telemetry, legacy permissions; no ad-block engine / native player / downloader UI). 28 complaints → 7 clusters. |
| **Insight** | "Best" not because it is good — it is **pre-installed on TCL**. The 28 complaints are from TCL users; our wedge is different → **demand DEFERRED, not validated** (S-1; D-1 re-opens before paid spend / the closed test / a public listing). |
| **Primary wedge (v1.3 final)** | **Google TV / Android TV boxes + generic AOSP boxes = PRIMARY.** **Fire OS = sideload-only in v1 (no Amazon Appstore case); Vega OS = not supported** (APK can't run on Vega; needs a VPKG rewrite). **No F-Droid / no public repo in v1 (closed source)** — FD-2, FD-11. Roku excluded. |
| **Main competitor** | **TV Bro** — free, remote-first, with a custom licence (GitHub `NOASSERTION`, not OSS), tabs/bookmarks/history, ad-block + popup blocking, download manager, voice, UA switch and embedded video player. WebView and GeckoView are two separate apps: minSdk 24 for WebView, 26 for GeckoView. DoH and the PIN-protected kids profile arrived in v3.1.0 (2026-12-01). There is no separate phone companion app: the APK has a phone/tablet shell and sending works from a browser; the Play build’s phone sync is UNVERIFIED. Contextual menu arrived in v2.1.x; resumable downloads in v3.0.5. Source: `docs/research/A30-teardown.md` §2 (A-30). |
| **Our bet** | Kotlin + Compose for TV + System WebView (behind an engine abstraction) + D-pad-first input + **W1–2 = exactly 1 live WebView + in-memory tab model; Room / `TabState` / standby arrive in W5–7; hard ceiling 2 live** (X-2) + renderer-crash resilience + bundled ad-block + native player + **FR-14b browser-owned fullscreen media keys** (W-5) + **no app analytics, zero mandatory backend, v1 completely free** (U-2; crash reporting and external-service disclosures in §5.3). |
| **Honest limits** | YouTube/first-party ads will not be blocked · **Google sign-in is not supported** (Google OAuth policy blocks embedded WebView — we will not bypass it with a UA change; FR-56 honest message, P-C2) · no DRM/Netflix-in-WebView · Vega not supported · no F-Droid in v1. |
| **Scope** | **P0 = 36 for v1 (W1–W16)** — 35 P0 in v1.2 + **new FR-14b (P0, W3–4)**; **FR-42 reserved**. P1 = v1.1 (after RC). P2 = v2/explore. **Authoritative FR index + P0 count in `TECH_SPEC_v1.3.md`.** |
| **Config** | minSdk **26** · targetSdk **36** · compileSdk **37** (FD-5; compileSdk ≠ targetSdk allowed) · flavors `gms` + `nogms` · Media3 **bundled in both flavors** · `applicationId` placeholder **`dev.tvbrowse.browser`** in W1, final before first Play upload (≤W15) (FD-9). |
| **Timeline** | **W0 closed** (2026-12-04). **W1–16 build** → closed test + production-access review + buffer (P-C11) → **v1.1 (P1) +6–8 weeks** → **v2 (P2)**. No fixed review SLA is claimed. |
| **Cost** | Play $25 (FD-1, personal account) · domain ~$10–15/yr · **devices ≈ $400–600** (Google TV Streamer 4GB $149.99 or used unit; 1GB/2GB AOSP box; Fire OS 4K Plus/Max sideload) · no paid API · **closed source, no F-Droid (FD-11)**. |
| **First gate** | **D-4** = founder approves v1.3 (PRD + TECH_SPEC). W1 coding follows. D-1 (demand) stays DEFERRED until its re-entry triggers. |

---

## 1. Problem & evidence

Browsing on Android TV is designed with phone/PC assumptions despite having only D-pad + OK + Back, 1–2 GB RAM, a 10-foot screen and a Bluetooth remote that sleeps in 2–5 min. BrowseHere handles these with 2012 code → fullscreen video drop, LMK process kill, jerky/double cursor, weak ad-block, painful typing, no downloads, and broken sites such as Facebook/Google.

**Evidence caveat:** 28 complaints are from **TCL/BrowseHere** users. BrowseHere is not pre-installed on the target devices — pain points are transferable, **demand DEFERRED, not validated (S-1).**

| Source | Confidence |
|---|---|
| `reference/browsehere/BrowseHere_Reverse_Engineering.md` (static APK analysis) | Medium — APK was not executed |
| `reference/browsehere/Better_Android_TV_Browser.md` (20 architecture answers) | High — engineering baseline |
| `reference/browsehere/Users_Complaints_Regarding_BrowserHere_and_there_Solution.md` (28 → 7 pillars) | Medium-Low — root causes were inferred |
| Official Play / Amazon / Android / Google Identity docs (`docs/research/procurement-and-sources.md`) | High for platform/policy |

**JTBD:** *"Comfortably use my (legal/local) videos and links on TV, with the remote, without picking up my phone or seeing ads — and without my data going to a server."*

---

## 2. Goals & Non-goals

**Goals (v1)**
1. 100% navigable by D-pad, 60fps cursor + spatial jump + edge auto-scroll + browser-managed visible focus fallback when sites hide it (W-6); focus is drawn without a ring under FD-14, subject to the Haier checks (U-1).
2. Stable on 1–2 GB RAM: **W1–2 = exactly 1 live WebView + in-memory tab model; Room / `TabState` / standby arrive in W5–7; hard ceiling 2 live** (X-2). Disk-based tab + nav-history restore, the app does not crash on renderer kill.
3. Bundled ad-block + popup/new-window guard with **one benchmark = Turtlecute (`adblock.turtlecute.org`) app build vs plain-WebView control** (W-1) and honest coverage.
4. Native player for user-provided/direct streams (resolution/subtitles/seek) + **FR-14b browser-owned fullscreen media keys** (W-5).
5. No app analytics, minimal permissions, modern security defaults, **v1 free**; crash reporting and external-service disclosures are in §5.3 (U-2); **Safe Browsing ON by default in `gms` (disclosed in privacy notice + Settings), OFF in `nogms` shown as "not available on this device type"; `MetricsOptOut=true` in both flavors** (FD-6).
6. One codebase for **Google TV + AOSP (PRIMARY) + Fire OS sideload (SECONDARY, no Appstore case)**; Vega not supported; no F-Droid (FD-2, FD-11).

**Non-goals (v1)**
- Shipping our own *system WebView provider* (Android does not allow it). The app can bundle its own engine (GeckoView) → P2 gate, `TECH_SPEC` D-01.
- GeckoView / YouTube ad-block / DRM bypass / Netflix-in-WebView / **Google sign-in**.
- **UA manipulation to bypass Google OAuth** (`; wv` removal experiment deleted in v1.2; FR-33 UA = layout only; FR-56 honest message).
- **Vega OS port** · Roku/webOS/Tizen · TCL libs · Pie Menu.
- **Media PiP on TV (P-C1):** background playback = **audio only (v1.1)**; video pauses when the user leaves the app. No `FOREGROUND_SERVICE_MEDIA_PLAYBACK` in the v1 manifest (FD-4).
- Cloud accounts, sync, IAP/Pro, ad networks, paid APIs, `READ_MEDIA_*`, `REQUEST_INSTALL_PACKAGES` on Play build.
- Relying on "default browser" registration on Fire TV.
- **Custom predictive IME in v1** (FR-41b → P1).
- **F-Droid / public repo in v1** (closed source, FD-11).

---

## 3. Users & Demand validation (**D-1 DEFERRED**)

> **D-1 DEFERRED, not validated (S-1).** The W0 demand work — landing page, 14-day waitlist, 5–8 interviews, demand-validation TV Bro teardown — is **parked**. The optional A-30 public-source desk study was completed separately; it does not reopen D-1. D-1 re-opens **before whichever comes first**: any paid spend (devices beyond F-05, ads, paid services); the Play closed test (12 testers × 14 days); or the public store listing (W17). Re-entry triggers: `reports/W0/D1_DEFERRAL_RECORD.md`. The founder's accepted risk: W1 starts **without** demand evidence.

| Persona | Device | Need | In v1 |
|---|---|---|---|
| **A. Local-media / sideload utility** | AOSP box, Google TV box, **Fire OS (sideload only; Vega not supported)** | Own/self-hosted `.mp4`/`.m3u8`, USB files, APK sideload, subtitles. *Store copy must follow the banned-word list (`docs/research/policy-D3.md` §2) — "free movies/IPTV" etc. are banned.* | FR-22…28, FR-31 (files only) |
| **B. Couch browser** | Google TV / Android TV | Facebook, news, YouTube, search, forms | FR-33, FR-41, FR-50, FR-56 |
| **C. Privacy / ad-block user** | Google TV box, Mi Box, Fire OS sideload | Block ads/popunders, no tracking | FR-17…21, no app analytics; crash and service disclosures (§5.3, U-2) |

**Deferred D-1 deliverables** (protocol in `docs/research/demand-and-competitor.md`; parked):
1. Competitor review mining (top 10 missing themes). 2. 5–8 interviews. 3. Landing page + 14-day waitlist. 4. Store keyword check.
**Deferred GO/NO-GO (thresholds founder to confirm, parked with D-1):** ≥50 waitlist / 14 days **and** explicit switching intent in ≥5/8 interviews + 3 repeated pains **and** ≥3 verified differentiators vs TV Bro. **The 12-tester × 14-day closed test near release doubles as the deferred D-1 demand signal (FD-1).**

---

## 4. Product principles

1. **D-pad first** — every action uses Back + OK + D-pad.
2. **Memory discipline** — **W1–2 = 1 live WebView + in-memory tabs; standby (Room) in W5–7**; hard ceiling 2; **the in-memory filter-list set also counts toward the RAM budget**.
3. **Privacy as feature (U-2, FD-6, FD-16)** — no account or app analytics; disclose search suggestions, Safe Browsing and crash reporting as described in §5.3. **Zero app-initiated network calls on first run**; WebView/OS calls are disclosed and reported separately (NFR-11). Safe Browsing is ON by default in `gms`, OFF/unavailable in `nogms`; `MetricsOptOut=true` in both flavors (FD-6).
4. **Graceful degradation** — `WebViewFeature` guards; GMS features are absent in `nogms`.
5. **Engine abstraction** — `BrowserEngine` interface.
6. **Verify before claim** — no root cause / review SLA goes into marketing until measured / official (no "95%" claim anywhere — W-1).
7. **Honest coverage** — disclose the limitations on YouTube ads and Google sign-in.
8. **Store-policy-safe** — no copyright-download messaging, no DRM circumvention, no hidden installer. **Store-copy banned-word list (`docs/research/policy-D3.md` §2) is a release gate (P-C6).**

---

## 5. Competitive landscape & platform strategy

### 5.1 "Why switch?" (differentiator hypotheses — **verification deferred with D-1**)

| # | Differentiator | Current public-source evidence (A-30) |
|---|---|---|
| 1 | URL/search-first UI + 60fps cursor physics/spatial jump | TV Bro has an address bar with search suggestions and cursor modes, including direct navigation. Search-first is parity; 60fps differentiation is UNVERIFIED without device benchmarks (A-30 §3). |
| 2 | Renderer-kill + process-death resilience + explicit RAM budget | TV Bro implements `onRenderProcessGone` and saves tab state; a documented, measured RAM budget with tabs remains UNVERIFIED as a differentiator (A-30 §2–3). Our 0-app-exits claim cannot hold on single-process WebView (AU-C06 open). |
| 3 | TV-grade native HLS player: resolution/audio/subtitle UI | Both TV Bro and mrowser already have native Media3 players with quality, audio and subtitle controls; not a differentiator (A-30 §3). |
| 4 | Zero-telemetry + minimal-permission promise **in writing** | Different vs TV Bro on public evidence: TV Bro has broad permissions and a written privacy policy, but its privacy policy and Play Data safety disagree on analytics. Runtime behavior is NOT TESTED (A-30 §3). |
| 5 | Per-site rendering profiles + honest ad-block reporting | TV Bro and mrowser already have per-site settings; mrowser also describes ad-block limits. Parity on public evidence (A-30 §3). |
| 6 | Maintained `nogms` build (sideload/Fire OS) | TV Bro has Play and sideload flavors; its Amazon presence is UNVERIFIED. Our Fire OS v1 is **sideload-only**, no Appstore (FD-2; A-30 §3). |

The #4 zero-telemetry hypothesis is qualified by the actual crash-reporting and external-service disclosures in §5.3 (U-2); it is not an unconditional no-data-sent promise. If ≥3 differentiators are not verified → redefine the product (deferred with D-1). A-30 §3 found fewer than 3 verified as different on public evidence; the founder will decide the differentiation focus by W3 (§12). This does not reopen D-1 or block W1–2.

### 5.2 Platform reality

| Channel | Flavor | Status |
|---|---|---|
| Google Play / Google TV / Android TV | `gms` | **PRIMARY.** Play TV form-factor **opt-in + separate TV quality review** (320×180 opaque banner, 16:9 actual-UI screenshots, D-pad/leanback) — W15–16. Personal account: 12 testers/14 days closed test [S2] (FD-1). |
| Generic AOSP boxes / GitHub / sideload | `nogms` | **PRIMARY.** APK pipeline, Firebase-free build, user-triggered update check. **No F-Droid / no public repo in v1 (FD-11, closed source).** |
| Amazon Fire OS (legacy, sideload only) | `nogms` | **SECONDARY — sideload-only in v1 (FD-2).** No Amazon Appstore case. Exact models: 4K Plus 2025 `AFTMA08C15` (Fire OS 8), 4K Max 2nd gen. **4K Select 2025 / 4K 3rd gen 2026 / HD 2026 = Vega OS 2.0 → not supported (APK can't run on Vega).** Amazon restricts third-party browsers; sideload is the TV Bro model. |
| Amazon — Vega OS | — | **v1 excluded.** Linux/React Native, `.vpkg`, separate SDK, developer-mode sideload only. APK can't run; Cloud App Program excludes utilities + needs Amazon selection. |
| ~~Roku~~ | — | Not Android; browsers not allowed. |

**Policy:** Play allows in-app ad-block browsers (only inside the app) [S3]; however, **streaming apps that enable unauthorized downloading of copyrighted content** are prohibited [S3]. Google **blocks sign-in in embedded WebView** (`disallowed_useragent`) [S16][S17][S18] — therefore no UA bypass, only an honest message (FR-56, P-C2).

**FR-56 honest fallback message (P-C2, X-10) — product copy:**
- **Title:** *Google sign-in can't open here*
- **Body (≤3 lines, 10-foot):** *Google blocks its sign-in page inside apps with built-in browsers, to protect your account (code: disallowed_useragent). To continue, use this service's own TV app, or sign in on your phone or computer. If the site offers another sign-in method (email or code), you can use that instead.*
- **Button:** `[ OK ]` (default focus; D-pad Center/Back closes it). **No "open in another browser" button, no UA change, no Google logo.** Covers **every `accounts.google.com` sign-in incl. YouTube and Gmail**, on **main-frame navigations and redirects** (FD-8, X-10).

---

### 5.3 First-run Welcome and FR-08 search choice (D-7, U-2, U-3, FD-15, FD-16)

**Phase:** W1.3 one-time, D-pad-accessible Welcome; reference layout and tokens in `TV_UI_BASELINE.md` v1.1. It is part of the existing shell/search scope, not a new FR count. Show the engine choices without a preselected engine; any engine choice is explicit (FD-15). **Continue is allowed without choosing an engine**: it completes first run and opens Home with no engine selected. **Back on Welcome exits the app without marking first run complete**; Welcome is shown again on the next launch. The engine can be chosen or changed in Settings. Until a choice is made, bare words submitted in the address bar open the picker instead of searching; URL navigation remains available. Make no app-initiated network calls before first run ends, and do not send a search or suggestion request before an engine is chosen (FD-15, FD-16; Lead review P-2).

**Search suggestions (FD-16, U-2):** the preference is ON by default, with a clearly labelled option to turn it OFF on the first-run screen and in Settings. Explain before completion that typed text is sent to the chosen search engine for suggestions. No suggestion requests are made during first run; they start only after first-run completion, an engine choice, and only if the user leaves suggestions enabled. The preference may be set in W1.3; the suggestions UI/service arrives W5–7, alongside FR-29, not in W1.3 (Lead review §4). History suggestions are a separate local feature (FR-29).

**Privacy copy (U-2, FD-6, FD-16):**

> TVBrowse has no account and no app analytics. Search suggestions send what you type to your chosen search engine; you can turn suggestions off. Safe Browsing sends checks to Google when enabled; you can turn it off. On devices without Google services, Safe Browsing is unavailable.
>
> On Google Play builds, Google Play collects crash information through Android vitals. *(`gms` builds)*
>
> TVBrowse does not send crash reports. *(`nogms` builds)*

**W1.3 copy rule (Lead decision, PR #70 comment 7567363329):** the screen shows only the crash sentence for its flavor, and never document references. The optional crash-report controls (NFR-05, TECH_SPEC §5.4) are not built yet; when they ship, the copy adds them in the same PR ("On non-Google builds, crash reports are optional and sent only if you opt in"; "you can also choose to send detailed crash reports").

In `gms`, Safe Browsing is ON by default and the user can turn it off; in `nogms` it is OFF and shown as “not available on this device type” (FD-6, U-2). Controls and copy must not imply that turning either feature off disables Play vitals. First launch makes **0 app-initiated network calls**, including no suggestion calls; report WebView/OS calls such as Safe Browsing separately (NFR-11, FD-16). Store Data safety disclosures must match actual behavior (U-2).

**Acceptance:** first launch displays the disclosure, engine list with no selection and suggestions option ON; the user can turn suggestions OFF and select an engine with the D-pad. Continue without an engine completes first run and opens Home; Back on Welcome exits without completing first run, and the next launch shows Welcome again. Settings exposes the choice and available controls. With no engine selected, bare words open the picker; no app-initiated network call occurs before first-run completion, and no suggestion request occurs without an engine. Test both flavors and the `nogms` unavailable state; verify first-run app calls through the CI proxy (S-3). Runtime and physical-device checks: **NOT TESTED**.

---

## 6. Scope & priorities (canonical legend)

| Pri | When | Count | Where documented |
|---|---|---|---|
| **P0** | **v1 = W1–W16** | 35 in v1.2 + **new FR-14b** = **36**; **FR-42 reserved** | `TECH_SPEC_v1.3.md` Section 1 (authoritative) |
| **P1** | **v1.1 = after RC +6–8 weeks** | FR-09/10/16/18/19/25/27/31b/34/35/36/38/39/41b/47/51/52/53b/54 (**FR-16 = audio-only background, no PiP; FR-25 = play-only sniffer — P-C1/P-C3**) | same |
| **P2** | v2 / explore | FR-20/28/32/40, GeckoView gate, Vega decision | same |

> **Legend fix (carried):** no P1 item is in the W1–W16 roadmap. **New in v1.3:** FR-14b added (P0, W3–4); FR-42 marked **reserved**; full FR index + exact P0 count in `TECH_SPEC_v1.3.md`.

**Suggested cut-option:** native player (FR-23/24) + full downloader (FR-31) → v1.1; only `onShowCustomView` + "Open with" + basic `setDownloadListener` → ~11–12 weeks. (v1.3 W1–2 scope already smaller: 1 live WebView + in-memory tabs, X-2.)

---

## 7. Success metrics

| Metric | Target | Measurement — no server-side event |
|---|---|---|
| **Turtlecute ad-block score (W-1)** | App build vs **plain-WebView control** on same network/DNS, 3 runs each. Control baseline (W0) median **11% (9–16)**. **Target ≥70% (decided by W8, incl. the empty-200 validity question). No "95%" claim.** | CI + 3 manual runs (`TECH_SPEC_v1.3` FR-21) |
| Total PSS (app + renderer + GPU + filter-set) | ≤250MB idle with 10 tabs · ≤400MB 1080p HLS · ≤300MB peak on 1GB | `dumpsys meminfo` all PIDs + `gfxinfo`. **Single metric + device qualifier to be confirmed by W5 (AU-C16/C-17, aligns Play TV-ME ≤280MB on 1GB).** |
| 30-min scripted session | **0 app-process exits, 0 renderer-crash exits** | `docs/validation/protocols.md` |
| User-perceived crash rate | **internal target ≤0.3%** | Play Console Android vitals (`gms`) |
| Penalty floor (**not a target**) | 1.09% crash / 0.47% ANR / 8% per-device | official [S3a] |
| `nogms` crash signal | opt-in ACRA sample — **not a population claim** | self-hosted ACRA, clearly labeled |
| First-run network calls | **0 app-initiated calls** (WebView/OS calls separate, incl. Safe Browsing per FD-6); airplane-mode first launch shows Welcome / Home with no error and no third-party favicons (P-C5; Lead review P-1) | mitmproxy + CI emulator proxy (X-8, P5) |
| **D7/D30 "retained installers"** | **Target ≥25% at D7** (S-5) | Play Console statistics — install-retention, NOT usage; availability A-29 open |
| Usage signal (**not a KPI**) | qualitative | opt-in in-app survey + voluntary CSV export; "median sessions/week ≥3" metric removed |
| Form-time (FR-41) | ≥30% lower than the W0/W1 baseline | **5 users × 3 forms** protocol (A-33 → assigned W3–4, AU-C24) |
| Cold start (NFR-03) | **<2s measured on the release-like build from W1.1** (debug median on Haier ≈6.9s is NOT the target — W-10) | `reportFullyDrawn()` on release-like build |
| Play rating | **Target ≥4.2 after 500 installs** (S-5) | Store consoles |

---

## 8. Roadmap (rebalanced; W0 closed, P-C11 buffer added)

| Phase | Weeks | P0 load | Deliverable / gate |
|---|---|---|---|
| Core shell | W1–2 | 8 | **1 live WebView + in-memory tab model (X-2)** · FR-01/07/08/37/43/48/53-structure/56 · D-pad page load + renderer-crash survive. **FR-43 W1–2 acceptance = "the tab reloads its last URL after a renderer crash and the app stays alive"** (X-2) |
| Input | W3–4 | 8 (7 + **FR-14b**) | FR-02/03/04/05/06/**14b**/41/46 + **FR-33 defaults (FD-19)** · 60fps + double-cursor zero + **browser-owned fullscreen media keys (FR-14b, W-5)** · browser-managed visible focus fallback (W-6; FD-14 / U-1 Haier check) |
| Tabs / data / compat | W5–7 | **10** | **Room / `TabState` / standby arrive here (X-2)** · FR-11…15, 29/30/33 (per-site profiles)/49/50 · 10 tabs @ ≤250MB, 0 app-process exits/30min · low-RAM box test (F-05, AU-C06) |
| Ad-block | W8–9 | 5 | FR-17/21/44/45/55 · **Turtlecute ≥70% (W-1), target final by W8**, license NOTICE |
| Media | W10–12 | 4 | FR-22/23/24/26 · HLS + subtitles on both flavors |
| Downloads + policy copy | W13–14 | 1 + reviews | **FR-31 (files only, refuse `.m3u8`/`.mpd`/`blob:` — FD-3/P-C4)**, in-app progress, **store-copy pre-review vs banned-word list (P-C6)**, FGS declaration video (FR-31 `dataSync` only; FR-16 not in v1, FD-4) |
| Compat / flavors / stores | W15–16 | — | `nogms` sideload build, Play TV form-factor opt-in + TV assets, **Fire OS sideload package (no Appstore case, FD-2)**, D-pad/TalkBack audit, buffer |
| **Closed test → apply (P-C11)** | after W16 | — | **12 testers × 14-day closed test (FD-1, also deferred D-1 signal) + ≈7 days production-access review + ≥1 week review buffer (no SLA).** |
| v1.1 | +6–8 | P1 | FR-09/10/16/18/19/25/27/31b/34/35/36/38/39/41b/47/51/52/53b/54 (**FR-16 audio-only; FR-25 play-only**) |
| v2 | explore | P2 | FR-20/28/32/40, GeckoView gate, Vega decision |

> **W1–2 scope (X-2):** exactly 1 live WebView + in-memory tab model (current URL + nav list). Room / `TabState` / standby in W5–7. FR-43 W1–2 acceptance = tab reloads last URL after a renderer crash, app stays alive.
> **Navigation/Back (W-8, X-4):** WebView's own back/forward list is the truth; the app mirrors it (`doUpdateVisitedHistory` / `copyBackForwardList`). The app copy (memory W1–2, Room W5–7) is **only for restore** after a renderer crash or process death. Acceptance describes what the user sees (W-9).
> **Audit C-34 fix:** Tabs row count corrected 11 → 10.

---

## 9. Cost & monetization

| Item | Cost |
|---|---|
| Play account $25 (FD-1, **personal**) · domain/static ~$10–15/yr | ~$35–40/yr first year |
| **Test devices ≈$400–600 one-time** | Google TV Streamer (4GB, $149.99 [S20]) or used unit; 1GB/2GB AOSP box; Fire OS 4K Plus/Max (sideload); Shield/borrowed TVs. `docs/research/procurement-and-sources.md` |
| Play closed testing | 12 TV-owning testers × 14 days (FD-1); paid services risky |
| Paid APIs / crash reporting | $0 (Play vitals + self-hosted ACRA) |

**v1 = 100% free, no IAP/Pro/ads/data sale. Closed source, no F-Droid (FD-11).** Pro (v2) means 3 separate billing paths + network verification + privacy conflict → separate go/no-go decision. Donation link only on the About screen.

**Maintenance:** bundled filter refresh every release, WebView fragmentation, per-site quirks, Play/Amazon policy, target-API annual bump, Vega installed-base monitoring.

---

## 10. Risks (top)

| Risk | Mitigation |
|---|---|
| **Demand DEFERRED (D-1), not validated** | Accepted risk (S-1 / `reports/W0/D1_DEFERRAL_RECORD.md`); W1 starts without demand evidence; closed test doubles as signal (FD-1) |
| **TV Bro parity (A-30)** | A-30 §3 found fewer than 3 differentiators verified as different on public evidence; founder to decide focus by W3 (§12), without reopening D-1 or blocking W1–2. User-visible differences remain NOT TESTED. |
| **Fire wedge = sideload-only (FD-2), Vega not supported** | Primary wedge = Google TV + AOSP; Fire OS sideload only |
| **Google OAuth policy / `disallowed_useragent`** | FR-56 honest message (P-C2) on navigations **and** redirects (X-10); no UA bypass; default desktop UA only for layout |
| **Play/Amazon piracy-adjacent rejection** | FR-25 play-only / FR-31 files-only guardrails (P-C3/P-C4/FD-3), neutral speed dial (P-C5), **store-copy banned-word list as release gate (P-C6)** |
| **Play TV quality review rejection** | W15–16 dedicated checklist [S4][S5][S6] |
| **Ad-block license (aggregated sources mixed)** | A-17: permissive-only curated subset + official StevenBlack README [S21]; re-check before v2 Pro |
| **12 TV testers (closed test, FD-1)** | Recruit from W0-1; 15–20 buffer; avoid paid services |
| **YouTube ad expectation** | FR-55 honest copy; DNS/hosts cannot block it [S22] |
| **Safe Browsing — DECIDED (FD-6)** | **ON by default in `gms`, disclosed; OFF in `nogms` ("not available"); `MetricsOptOut=true` both.** Not an open tradeoff anymore |
| Typing cluster partial in v1 | FR-41 snippets/shortcuts P0; custom IME + phone remote P1 |
| **Single-process WebView (AU-C06, open)** | FR-43 "0 app exits" cannot hold on 32-bit low-RAM Android 8.1–10; device scope decided by W5 |
| **Memory metric/qualifier (AU-C16, open)** | One metric + device binding by W5; aligns Play TV-ME ≤280MB on 1GB |
| Scope / 35 P0 + FR-14b / unverified roots | W0 closed (S-2) + `TECH_SPEC_v1.3` assumptions register |

---

## 11. Founder decisions (DECIDED in v1.3)

> These were open in v1.2 §11 and are now **DECIDED** (founder chat "all recommendations are fine", 2026-12-03 to 2026-12-04; `reports/project-audit/FOUNDER_DECISIONS.md`). Recorded here per `V1_3_CHANGE_LIST.md` §B.

1. **FD-1 (F-D1):** **Personal** Play developer account. The 12-tester × 14-day closed test near release doubles as the deferred D-1 signal.
2. **FD-2 (F-D2):** **Fire OS sideload-only in v1.** No Amazon Appstore case; Vega not supported (AU-C09).
3. **FD-3 (F-D3):** **Keep FR-31 with the P-C4 rules** — files only, refuse `.m3u8` / `.mpd` / `blob:`.
4. **FD-4 (F-D4):** **FR-16 not in v1** (P1 / v1.1). No `FOREGROUND_SERVICE_MEDIA_PLAYBACK` in the v1 manifest (AU-C18: §4 split into v1 / v1.1).
5. **FD-5 (F-18, F-22):** **minSdk 26, targetSdk 36, compileSdk 37** (compileSdk ≠ targetSdk allowed).
6. **FD-6 (F-20):** **Safe Browsing ON by default in `gms`**, disclosed in privacy notice + Settings; OFF in `nogms` ("not available on this device type"); **`MetricsOptOut=true` both flavors**. Per-WebView setting from one owner (no manifest-only flag).
7. **FD-7 (F-25):** **Android 16 Back: migrate** to predictive-back-compatible AndroidX APIs (`OnBackPressedDispatcher`). No temporary opt-out. CI tests Back on API 36 (AU-C10).
8. **FD-8 (F-30):** **FR-56 covers every `accounts.google.com` sign-in**, including YouTube and Gmail, not only third-party OAuth (AU-C26).
9. **FD-9 (F-13):** Brand name / `applicationId`: **placeholder in W1 (`dev.tvbrowse.browser`)**; final name + ID decided **before the first Play upload (≤W15)**.
10. **FD-10 (F-31):** **Play App Signing.** Founder creates the upload key, keeps 2 backups before first upload. Debug builds use a committed, non-secret debug keystore.
11. **FD-11 (F-10):** **Closed source, private repo, no F-Droid** in v1 (AU-C13). Revisit before the repo is made public.
12. **FD-12:** **Human expert review, ½–1 day, after W1.1 and before W1.2 merges**, covering `TECH_SPEC_v1.3` §Architecture + the W1.1 skeleton PR. Founder picks reviewer + cost.

**Later founder decisions applied to this edition:**
- **FD-14 (U-1):** no focus ring or outline; focus style and Haier acceptance are in `TV_UI_BASELINE.md` v1.1 §4.
- **FD-15 (U-3):** first-run search-engine choice with no preselection; bare words open the picker until selected (§5.3).
- **FD-16 (U-2, U-3):** suggestions default ON, disclosed with an off option; requests start only after first run (§5.3).

---

## 12. Open items with deadline (v1.3 records them — NOT solved)

> From `V1_3_CHANGE_LIST.md` §F. These are recorded for visibility; no answer needed now.

| ID | Open question | Decide by | Owner |
|---|---|---|---|
| AU-C06 | Single-process WebView (32-bit low-RAM Android 8.1–10): FR-43 "0 app exits" cannot hold there. State the device scope | W5 (with F-05) | Tech + founder |
| AU-C07 | Popups (`onCreateWindow`) need a new WebView; the ceiling is 2. Transient 3rd instance or block | W8 | Tech |
| AU-C15 | Standby meaning (blank prewarm vs MRU live page), F-26, A-16 | W5 | Tech |
| AU-C16 / C-17 / C-38 | One memory metric (host + renderer by PID, PMF) and device qualifier. Align NFR-01 with Play TV-ME (≤280 MB on 1 GB). "0 kills" = "0 app-process exits" | W5 | Tech + QA |
| AU-C25 | JS-bridge rule (own origin only) vs features that need page→app events (visible focus, gesture timing; FD-14) | W3 | Tech |
| AU-C27 | FR-33 desktop-UA phase. **Decided by FD-19 (2026-12-09):** defaults in W3–4, per-site profiles in W5–7, with the FR-56 re-test (X-10) | Decided | Tech |
| AU-C22 / A-30 | TV Bro facts outdated (minAPI, companion, DoH/PIN version, `onRenderProcessGone`) | **Resolved by A-30** (`docs/research/A30-teardown.md` §2) | Research |
| Differentiation focus (A-30 §3) | Desk count: fewer than 3 differentiators verified as different on public evidence. Clearly different: #4 zero telemetry + minimal permissions in writing (vs TV Bro) and FR-39 LAN-only live remote (P1). Conditional / UNVERIFIED: #1 measured cursor, #2 measured RAM budget with tabs, #6 `nogms` on both stores. Already done by TV Bro / mrowser: #3 native HLS player, #5 per-site profiles + honest ad-block copy. Which differentiators should v1 focus on? Lead proposal: fullscreen video that works with the remote (FR-14b); fewer remote clicks and stable UI (FR-08 ≤3 interactions); long-session stability with a measured RAM budget (NFR-01/06); privacy and minimal permissions in writing (#4); LAN-only phone remote (FR-39, v1.1). Does not reopen D-1; not a W1–2 blocker. | W3 | Founder |
| AU-C23 | "Play allows ad-block browsers" rests on a 2016 source. Replace with current official policy text or mark UNVERIFIED | W8 | Research |
| AU-C24 | A-16 (standby latency vs LMK) and A-33 (form-time baseline) have no gate. A-16 → W5, A-33 → W3–4 (FR-41) | NOW (assign phases) | Product |
| AU-C29 | P1 conflates the BrowseHere reproduction with our FR-14 pass. Split P1 and define "video drop" | Before the closed test | QA |
| AU-C30 | Combined FR-19 / FR-45 popunder-redirect test page | W8 | QA |
| AU-C34 / C-35 / C-36 / C-37 / C-42 | Doc hygiene: Tabs row count (done, C-34), FR-55 phase, Safe Browsing reference = D-13, FR-42 "reserved", P10 row | NOW | Product / Tech / QA |
| AU-C31 / C-32 | Reference docs: "non-authoritative" banner, glossary for `E Q…` source tags | NOW (banner), W3 (glossary) | Product |
| AU-C02 / C-03 / C-04 / C-28 | D-1 wedge, thresholds, W0-4, waitlist. **Parked with D-1 (DEFERRED).** Re-opened by the D-1 triggers | D-1 re-entry | Founder |
| AU-C11 | D-2 protocols for A-03/A-12/A-13/A-23. Closed by W0 closure; checks move into W1 milestone acceptance (X-2, X-4, W-3) | Closed | — |
| AU-C01 | "Approved vs open". Solved by F-02: v1.3 is binding after D-4; open items listed only here | NOW | — |

---

## 13. Document map & next step

| File | What it contains |
|---|---|
| `PRD_v1.3.md` | Product: problem, goals, deferred demand, competitors, wedge, metrics, roadmap, cost, risks, **decided founder decisions (§11)**, **open items (§12)** |
| `TECH_SPEC_v1.3.md` | FR index (P0 count authoritative), NFR, architecture/ADR, **permissions allow-list (§4 split v1/v1.1)**, security, traceability — sibling doc |
| `TV_UI_BASELINE.md` | v1.1 focus treatment (FD-14), 10-foot tokens, overscan, loading/error states, interaction and press-budget definitions, Home + HUD (X-9, S-2) |
| `docs/validation/W0_Validation_Plan_v1.2.md` | W0 3-week plan, assumptions register, D-1…D-4 (now D-4 is the v1.3 approval) |
| `docs/validation/validation-results.md` | W0 master fill-in (QA-owned) |
| `docs/validation/protocols.md` | P1…P10 scripts (QA-owned; P10 rewritten no-PiP, P-C9) |
| `docs/research/procurement-and-sources.md` | Exact device models/OS + official source verification |
| `docs/research/demand-and-competitor.md` | Interview guide, D-1 scorecard, TV Bro teardown template (parked with D-1) |
| `docs/research/policy-D3.md` | D-3 policy desk research; **§2 store-copy banned-word list (release gate, P-C6)** |
| `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` | W0 closure, accepted risks (S-2) |
| `reports/W0/D1_DEFERRAL_RECORD.md` | D-1 deferral + re-entry triggers (S-1) |
| `reports/W0/D3_LEAD_MEMO.md` | D-3 = GO with changes (S-3) |
| `reports/W1/V1_3_CHANGE_LIST.md` | Input for both v1.3 docs |
| `reports/W1/W1_START_PLAN.md` | Step 0 (documents) → Step 1 (code after D-4) |

**Next step:** Lead cross-check (0.6) → founder D-4 approval → AGENTS.md §4/§5 update (stage = W1) → W1.1 skeleton.

---

### Key official sources (full list `docs/research/procurement-and-sources.md`)

[S1] Play target API: https://support.google.com/googleplay/android-developer/answer/11926878?hl=en · [S2] Play closed testing: https://support.google.com/googleplay/android-developer/answer/14151465?hl=en · [S3] Play policy (IP/FGS/etc.): https://support.google.com/googleplay/android-developer/answer/18265346 (consolidated, effective 2026-10-29; IP section https://support.google.com/googleplay/android-developer/answer/9888072) · [S3a] Android vitals: https://support.google.com/googleplay/android-developer/answer/9844486?hl=en · [S4] TV form-factor opt-in: https://support.google.com/googleplay/android-developer/answer/13295490?hl=en · [S5] TV quality guidelines: https://support.google.com/googleplay/android-developer/answer/18058043 · [S8]–[S15] Amazon Vega/Fire OS/app-submission docs (device filtering now https://developer.amazon.com/docs/app-submission/device-filtering-and-compatibility) · [S16]–[S18] Google Identity OAuth/embedded-WebView policy · [S20] Google Store Streamer · [S21] StevenBlack README · [S22] AdGuard official (YouTube ads) · [S23] Android `WebViewClient.onRenderProcessGone` · [S31] Chromium Safe Browsing README.

---

## 14. CHANGELOG (v1.2 → v1.3) — one line per change-list row

**A. Status lines**
- **S-1** — Applied. "Demand (D-1) DEFERRED, not validated" at top + §3 reframe.
- **S-2** — Applied. W0 closure line at top; §13 doc map.
- **S-3** — Applied. "D-3 policy: GO with changes (F-D1…F-D4)" at top.
- **S-4** — Applied. Status-word rule at top; no emoji codes anywhere in v1.3.
- **S-5** — Applied. All `W0/...` paths rewritten to `docs/validation/…`, `docs/research/…`, `reports/W0/…`, `reports/W0/logs/`.

**B. Founder decisions (DECIDED)**
- **FD-1** — Applied (§9, §8 closed-test row, §11).
- **FD-2** — Applied (§0 wedge, §2 goal 6, §5.2 channel table, §10).
- **FD-3** — Applied (§8 W13–14, §10; full FR-31 rule in TECH_SPEC v1.3).
- **FD-4** — Applied (§2 non-goals, §6 P1 note, §8 W13–14; §4 permission split in TECH_SPEC v1.3).
- **FD-5** — Applied (§0 config; resolves v1.2 open #5/#6).
- **FD-6** — Applied (§2 goal 5, §4 principle 3, §7 first-run, §10; NFR-11 in TECH_SPEC v1.3).
- **FD-7** — Applied (§11; FR-05/FR-06 detail in TECH_SPEC v1.3).
- **FD-8** — Applied (§5.2 FR-56 copy, X-10).
- **FD-9** — Applied (§0 config, §11).
- **FD-10** — Applied (§11).
- **FD-11** — Applied (§0 wedge, §2 non-goals, §5.2, §9).
- **FD-12** — Applied (§11; W1 plan).

**C. D-3 policy changes**
- **P-C1** — Applied in PRD (§2 non-goals, §6 P1 note, §8); full FR-16 rewrite in TECH_SPEC v1.3.
- **P-C2** — Applied. FR-56 message text in §5.2 (also X-10).
- **P-C3** — Applied (§6 P1 note, §10; full FR-25 in TECH_SPEC v1.3).
- **P-C4** — Applied (§8 W13–14, §10; full FR-31 in TECH_SPEC v1.3).
- **P-C5** — Applied (§10 neutral speed dial; FR-37 detail in TECH_SPEC v1.3).
- **P-C6** — Applied. Store-copy banned-word list = release gate (§4 principle 8, §8 W13–14, §10); full list `docs/research/policy-D3.md` §2.
- **P-C7** — Applied in TECH_SPEC v1.3 §4 (permission split v1/v1.1, `RUN_USER_INITIATED_JOBS`); PRD references §4 via TECH_SPEC.
- **P-C8** — Applied in TECH_SPEC v1.3 §5 (verbatim OAuth "secure browsers" sentence, device-flow note); PRD §5.2/§10 reference it.
- **P-C9** — Applied in `docs/validation/protocols.md` P10 (QA-owned); noted §13.
- **P-C10** — Applied (§3 persona A, §5.2 "Fire OS: sideload; Vega not supported").
- **P-C11** — Applied (§8 closed-test + buffer row after W16).
- **P-C12** — Applied (§ sources: S3 → answer/18265346 + IP answer/9888072; Amazon device-filtering URL).

**D. W0 results and lessons**
- **W-1** — Applied (§2 goal 3, §7 Turtlecute KPI, "no 95% claim" globally). d3ward removed.
- **W-2** — Applied (§10 A-01 UNVERIFIED note; FR-14 defensive; detail in TECH_SPEC v1.3 / release checklist).
- **W-3** — Applied (§8 low-RAM box test note; NFR-12 in TECH_SPEC v1.3).
- **W-4** — Applied (FR-12 process-level lifecycle owner; detail in TECH_SPEC v1.3 §3).
- **W-5** — Applied. **New FR-14b** (browser-owned fullscreen media keys, P0, W3–4) in §0, §2 goal 4, §8 Input row.
- **W-6** — Applied (§2 goal 1, §8 Input row: visible focus fallback); FD-14 later replaces the ring with the v1.1 focus treatment and Haier checks (U-1).
- **W-7** — Applied (§8: loading state + requested URL shown immediately; FR-07/FR-08 in TECH_SPEC v1.3).
- **W-8** — Applied (§8 Navigation/Back note; FR-06/FR-13 in TECH_SPEC v1.3).
- **W-9** — Applied (principle + acceptance wording; "user sees" framing in §8).
- **W-10** — Applied (§7 cold-start note: release-like build from W1.1).

**E. Architecture and W1 scope (expert review)**
- **X-1** — Applied in TECH_SPEC v1.3 §3 (5 modules).
- **X-2** — Applied (§2 goal 2, §8 W1–2 = 1 live WebView + in-memory tabs; Room/standby W5–7; FR-43 W1–2 acceptance).
- **X-3** — Applied in TECH_SPEC v1.3 §5 / FR-01 (security defaults W1.2).
- **X-4** — Applied (§8 Navigation/Back table; FR-06 in TECH_SPEC v1.3).
- **X-5** — Applied (§7 NFR-03 release-like build; NFR-10/FR-53 in TECH_SPEC v1.3; root README).
- **X-6** — Applied as §Testing note in TECH_SPEC v1.3 (Kotlin instrumented tests, API 36 emulator per PR, API 26 per milestone).
- **X-7** — Applied (debug diagnostics panel in TECH_SPEC v1.3 / W1 plan).
- **X-8** — Applied (§7 first-run network calls; P5 on CI proxy; NFR-11 separation in TECH_SPEC v1.3).
- **X-9** — Applied as separate `docs/product/TV_UI_BASELINE.md` (this PR).
- **X-10** — Applied (§5.2 FR-56 detection on navigations + redirects; re-test on UA change).

**F. Open items** — Recorded in §12 (AU-C06, C-07, C-15, C-16/17/38, C-22/A-30, C-23, C-24, C-25, C-27, C-29, C-30, C-31/32, C-34/35/36/37/42, C-01/02/03/04/28/11). AU-C22 / A-30 is resolved by the teardown; differentiation focus is a founder item due W3. Other questions remain recorded with their status.

**G. Explicitly unchanged** — D-01 System WebView for v1; D-02 engine abstraction; D-04 no backend/account/telemetry/IAP; D-06 no Pie Menu; D-07 policy limits; D-10 Media3 bundled. Roadmap phases W3–W16 unchanged except X-2 (data in W5–7), W-5 (media keys in W3–4), P-C11 (buffer).

**Amendment 2026-12-09 (Lead, founder decision FD-19):** §8 Input row adds the FR-33 defaults and the Tabs row keeps FR-33 per-site profiles; §12 AU-C27 marked decided; §5.3 crash sentence made flavor-specific for W1.3 (no promise of controls that are not built yet).
