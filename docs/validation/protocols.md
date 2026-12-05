# W0 — TEST PROTOCOLS
**Use with:** `validation-results.md` Section B · `../W0_Validation_Plan_v1.2.md`
**Rule:** save each protocol's raw log to `reports/W0/logs/` and write the path in the results table. A number counts as "measured" only when the raw log exists.
**Status vocabulary (AGENTS.md §6, audit item C-21):** protocol results recorded in `validation-results.md` use only `PASS` · `FAIL` · `BLOCKED` · `NOT TESTED` · `UNVERIFIED` — no emoji status codes.

---

## P1 — BT remote sleep / config-change (A-01, C#1)
**Device:** Google TV + TCL/Hisense built-in, BT remote.
1. Play a fullscreen HTML5 video (1080p, 10 min).
2. Leave the remote idle for 2–5 min so it sleeps/disconnects; capture `adb logcat -v time | grep -E 'ActivityManager|BrowserActivity|onHideCustomView|config'`.
3. **10 repetitions**; each time note: Activity recreate? `onHideCustomView`? video drop?
4. Repeat with USB/Bluetooth mouse connect/disconnect.
**Pass for FR-14:** 0/10 video drops. **If no recreate** → A-01 ❌ and mark FR-14 as "defensive only", removing / re-scoping it from W5.

## P2 — Ad-block baseline (A-05, A-26, FR-21) — **PROPOSAL · PENDING FOUNDER APPROVAL**
> **STATUS (current): BLOCKED.** d3ward AdBlock Test (`d3ward.github.io/toolz/adblock.html`) is archived and returns no score — confirmed across 3 M1 runs on Haier MatrixTV CE (see `reports/W0/logs/M1/Haier_MatrixTV_CE_cb73e80/FOUNDER_REPORT.md` §6, issue **I-2**). **No ad-block % claims are permitted until the founder approves the replacement below.**
>
> **Founder conflict to resolve (do NOT edit PRD/TECH_SPEC here):** `PRD_v1.2.md` and `TECH_SPEC_v1.2.md` FR-21 mandate *"ek hi benchmark = d3ward AdBlock Test (%), KPI ≥70%"*. d3ward is dead, so that KPI is currently unmeasurable. Approving a replacement below implies the founder also re-baselines the KPI source. PRD/TECH_SPEC edits are owned by product/tech lead, not QA.

**Proposed PRIMARY benchmark — `https://adblock.turtlecute.org` (Turtlecute33/adblocktest)**
- **Live?** ✅ Yes — repo active (latest commit 13 Nov 2026; README updated Aug 2026). Served from `adblock.turtlecute.org` (GitHub Pages / Cloudflare).
- **Numeric score?** ✅ Yes — one-click test returns a **percentage** ("percentage of connections blocked") with a liquid score ball + color bands (red/amber/green). Three categories: Cosmetic Filter, Script Loading, Host — same shape as d3ward.
- **Android TV WebView compatibility?** ⚠️ **UNVERIFIED.** We have **not** executed this page in an Android TV WebView, so we cannot assert it renders and scores correctly on a TV WebView (WebView 157 / low-RAM device). It is a pure client-side static page whose score is derived from whether probe connections / script loads are blocked (d3ward's exact mechanism) and requires JS enabled; this *should* work, but TV-WebView rendering of the score UI is **UNVERIFIED** until a real run is performed. Requires JS on and connection-failure detection (no aggressive safe-browsing interference). Same plain-WebView reference flow already used in M1.
- **License / terms:** Source `github.com/Turtlecute33/adblocktest` is a **fork of `d3ward/toolz`** (177 commits ahead of `d3ward:toolz:master`). **Licensed CC BY-NC-SA 4.0** (same as upstream d3ward). Free + open-source. No ToS page imposes usage restrictions beyond the CC license; results are computed locally, nothing is uploaded. Minor monetization: a static "sponsorship" box only (run-time ad creatives removed in the Nov 2026 cleanup).
- **Usage scope (important):** this benchmark is a **test/validation target only**. **Do NOT bundle Turtlecute/d3ward lists or code in the TVBrowser product.** We measure against the live test page; we do not vendor its filter lists or scripts. (CC BY-NC-SA is non-commercial — bundling into a commercial product is out of scope regardless.)
- **Why primary:** it *is* d3ward's test, kept online — lowest-friction, highest-faithfulness replacement; preserves the "one numeric % per run" format the plan/PRD expect.

**Qualitative only (NOT a score source):** `canyoublockit.com` — live Simple / eXtreme / Advanced suites, but qualitative pass-fail, no single numeric %. Retained only as a complementary qualitative check per FR-21; no % is claimed from it.

**Rejected / not proposed (for the record):**
- `adblocktester.pages.dev` — **DROPPED as secondary: unverified provenance and licence.** An earlier draft proposed it; removed pending founder/lead confirmation of its licence claim and independent origin. Not used.
- `adblock-tester.com` (the /100 site, "v3.1.1", 11 services/22 checks) — live & numeric, **but affiliate-monetized (Total Adblock referral links)** → undisclosed commercial bias; not suitable as a neutral QA benchmark. (Its ToS at adblock-testers.com states results are "informational only, not a measure of effectiveness.")
- `blockads.fivefilters.org` — live but **boolean** (blocking enabled / partial / none), no numeric %.
- `d3ward.github.io` — **archived / dead**, no score. (The reason for this proposal.)

**Proposed protocol (mechanics unchanged from prior P2; swap the URL to `https://adblock.turtlecute.org`):**
1. Same device, same network, desktop UA, JS on, whitelist off, fresh profile.
2. **Network control (plain-WebView reference):** on the device, set **Private DNS = OFF** so the measurement isolates *browser-level* blocking and is not skewed by device/network DNS filtering. Document the Wi-Fi / DNS provider used each run.
3. Apps: BrowseHere, TV Bro (pinned Play/GitHub build versions), + one plain WebView reference (harness blocklist **OFF** = plain-WebView reference, per `prototype/HARNESS_BRIEF.md` §5.7).
4. **3 runs each** on `https://adblock.turtlecute.org`; record score + screenshot + variance log.
5. **Per run, record the benchmark commit SHA** — the `Turtlecute33/adblocktest` commit the page is built from (currently `5be43eb`) — so each result is tied to a known, reproducible benchmark version.
6. Note failing categories (network / cosmetic / popup / first-party / per-service) from the site's own breakdown.
7. Raw logs + screenshots → `reports/W0/logs/` (evidence root, F-12); path in `validation-results.md` Section B.

**Control-score interpretation:** the plain-WebView reference is the *control* (browser-level blocking only, harness blocklist OFF). If that control scores **well above 0%**, it signals network/DNS-level filtering is already blocking ads/trackers on this device/network — i.e. the score reflects filtering *outside* the browser, not the app. Such a result **must not be compared across different Wi-Fi / networks** (Private DNS and provider DNS differ). Re-run on a neutral network if the control is unexpectedly high.

**Open validity question (flag for founder/lead — do NOT resolve in this PR):**
- **`shouldInterceptRequest` / empty-200 caveat.** TVBrowser (and some TV browsers) block via `WebViewClient.shouldInterceptRequest`, which can return an *empty 200 response* instead of letting the request fail. The benchmark detects "Blocked" only when the connection actually fails; with an empty-200 shim the request *succeeds*, so the page may report those items as **Not Blocked** even though the ad was suppressed. This could *understate* the true block rate and make cross-app comparison invalid. Decision needed: does the benchmark's failure-detection work against our interception method, or should we add a probe that distinguishes an empty-200 shim from a real block? **UNRESOLVED.**

**Record:** BrowseHere ___/___/___ · TV Bro ___/___/___ · plain-WebView ___/___/___ · variance ___ · upstream-SHA ___. **No "95%" claim** until the founder approves and a real measured baseline exists.
**Founder decision required:** (a) approve PRIMARY `https://adblock.turtlecute.org` (CC BY-NC-SA, non-commercial — confirm product use is limited to external testing only, no bundling); (b) re-baseline the ≥70% KPI source in PRD/TECH_SPEC (out of QA scope); (c) confirm whether the plain-WebView reference or the app builds is the headline number; (d) resolve the `shouldInterceptRequest`/empty-200 validity question.

## P3 — 30-min scripted LMK session (NFR-01, NFR-06, FR-12)
**Devices:** 1GB device + 2GB baseline. Capture `dumpsys meminfo <pkg>` (ALL PIDs incl. `:webview`/renderer) + `gfxinfo` + `logcat ActivityManager`.
1. 10 tabs open (mix: news, SPA, video page).
2. 3 heavy site loads → 10 min 1080p HLS → Home/restore x3 → BT sleep x10 → `chrome://crash` (P4).
3. Every 5 min, write down the total PSS = app + renderer + GPU + **filter-list in-memory delta**.
**Pass:** 0 process kills, 0 app exits, ≤250MB idle/10 tabs on 2GB, ≤300MB peak on 1GB.

## P4 — Renderer crash with 2 WebViews (FR-43)
1. **2 live WebViews** (active + standby) in the same renderer process — confirm (`adb shell ps -A | grep webview`).
2. On the active one, call `loadUrl("chrome://crash")`.
3. Verify: did the callback fire for **both** instances? Did both remove+destroy+recreate? Is the app alive? `return true`?
4. Crash-loop guard: on the 3rd crash show the error page (max 2 recreates).
5. Also test the `didCrash()==false` (LMK) path with forced memory pressure.
**Pass:** 0 app exits; both tabs restored with `TabState` + nav-history.

## P5 — First-run network capture (NFR-11, FR-37, A-02, A-18)
1. Fresh install, airplane mode ON → homepage/favicons should appear (**0 calls**).
2. Network ON, first-run with mitmproxy/Charles: log every app-initiated request (URL, trigger).
3. Also capture BrowseHere's first-run/new-tab/voice (are the A-02 endpoints live?).
4. In `gms`: capture Safe Browsing ON (default, FD-6) vs OFF, capture both; in `nogms`: confirm disabled + compare page-load timing.
**Pass:** 0 app-initiated calls at first run; OS/WebView calls alag note.

## P6 — Form-time usability baseline (FR-41, A-33)
**Protocol:** **5 users × 3 forms** (search box, login-ish text field, long comment field) = 15 timed tasks.
- If no app exists, the **proxy** is TV Bro / BrowseHere with the same forms, same remote, same instructions. Baseline in W0; compare in v1 with the same protocol.
- Each task: start = field focus, end = submit/enter. Write down the median + range. Screen recording optional.
- **Target (v1, not W0):** median ≥30% kam is baseline se.
**W0 deliverable:** baseline median ___ s + per-user sheet + protocol notes (which field has the most pain).

## P7 — Service-worker interception (FR-44)
1. `WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST` check on each device.
2. On an SW-backed news/PWA site, count blocked with vs without `ServiceWorkerClientCompat`.
3. On unsupported WebViews, crash/flicker? Is the coverage gap disclosed in Settings?
**Pass:** on supported devices the blocked count increases; on unsupported ones, 0 crashes.

## P8 — Cross-origin popup / delayed popunder (FR-45, FR-19)
1. Test pages: same-origin `window.open` (gesture), cross-origin `window.open` (gesture), delayed 1200ms popunder (non-gesture), `target=_blank`, redirect chain.
2. Expected: same-origin gesture → new tab; **cross-origin gesture → confirm prompt**; delayed/non-gesture → block + toast; redirect → FR-19 toast.
3. Confirm: no duplicate logic between FR-19 and FR-45; the per-site allow-list works.
**Pass:** 0 unwanted tabs/redirects; 0 false blocks on legitimate same-origin links.

## P9 — D-pad-only & TV quality walkthrough (Play TV review prep)
- For each competitor app and (when available) our own prototype: complete 10 core actions using **only D-pad + OK + Back**.
- Note: focus visibility, overscan, 10-foot text, banner/screenshot observations.
- The Play TV quality checklist items [S4][S5][S6] will take their evidence from here.

## P10 — FGS declaration video script (A-31, FR-16/FR-31) — per policy-D3 C-9
The Play Console FGS declaration asks for a demo video [S3b]. Script (C-9: **no PiP step**; FR-31 = **file downloads only**, refuse streams):
1. **`dataSync` download (only if the API 26–33 fallback ships; required in practice; minSdk 26):** the user opens a test page they control → selects a file link → download-confirm dialog → OK → in-app progress → Home → reopens the app → progress resumed → completion. Then use `adb shell device_config put activity_manager data_sync_fgs_timeout_duration <ms>` to show a graceful stop ("paused, tap to resume"). **No streaming-site or video-player download** (FR-31 refuses `.m3u8`/`.mpd`/`blob:`).
2. **UIDT (API 34+, no declaration found — UNVERIFIED):** same file-download flow as internal evidence for "user-initiated / network transfer / stops when done" (policy-D3 D-14/D-16).
3. **`mediaPlayback` (only if FR-16 ships):** user starts **audio** playback on a page → Home → **Now Playing card** appears → D-pad pause/play → returns. Then show **video pauses** when leaving the app. **No PiP step.**
4. For each FGS type, the form text: description, deferred impact, interrupted impact (in the user's language).
**Note:** FR-16 background video PiP is **not in v1** (F-D4); no `FOREGROUND_SERVICE_MEDIA_PLAYBACK` in the v1 manifest. Video always pauses on `onStop` (C-1). Source: `docs/research/policy-D3.md` §3 (P10).

---

### Logs index
| Protocol | Log path | Result in `validation-results.md` |
|---|---|---|
| P1…P10 | `reports/W0/logs/...` | Section B |
