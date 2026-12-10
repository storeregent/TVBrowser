# TECH SPEC — Next-Gen Android TV Browser (Engineering)

**Version:** 1.3.4 (amendment of 1.3.3, 2026-12-10: FD-20, FD-21, the `PageScript` owner and the W1.3b pushState observation; see §11 "v1.3.3 → v1.3.4") · **v1.3.3** (amendment of 1.3.2, 2026-12-09: FD-19 and the W1.3a Lead decisions applied; see §11 "v1.3.2 → v1.3.3") · **v1.3.2** (amendment of 1.3.1, 2026-12-07: FD-14, FD-15, FD-16 applied and the Lead decisions for W1.3; see §11 "v1.3.1 → v1.3.2"; v1.3.1 was the 2026-12-05 amendment for Engineering Standards P-1…P-12 and FD-13) · **Inputs dated:** up to 2026-12-04 for v1.3, 2026-12-05 for v1.3.1 (`reports/W1/V1_3_CHANGE_LIST.md`) · **Companion:** `docs/product/PRD_v1.3.md` (Product, Step 0.3), `docs/validation/W0_Validation_Plan_v1.2.md`, `docs/validation/protocols.md`
**Base:** copy of `docs/technical/TECH_SPEC_v1.2.md` (v1.2 is not edited). **Binding rule (F-02, AU-C01):** this file was a **DRAFT for founder approval D-4**; **D-4 was approved on 2026-12-05** (`reports/project-audit/FOUNDER_DECISIONS.md`), so v1.3 is the binding spec and v1.2 is history. **Engineering Standards** (`docs/technical/ENGINEERING_STANDARDS.md`, binding for every W1+ PR) add checks on top of this file; this file wins on conflict. Open questions live **only** in §9 "Open items with deadline". Everything else is written as decided.
**Legend (canonical):** `P0 = v1 (W1–W16)` · `P1 = v1.1 (after RC)` · `P2 = v2/explore`. Every FR has a `Phase` column. **P0 = 36 FR** (v1.2 had 35; +FR-14b new in v1.3; FR-42 is "reserved" and not counted).

### Status lines

| ID | Status |
|---|---|
| S-1 | **Demand (D-1) DEFERRED, not validated.** Re-entry triggers: `reports/W0/D1_DEFERRAL_RECORD.md` (before any paid spend, before the Play closed test, before the public store listing, whichever comes first). |
| S-2 | W0 closed by founder decision 2026-12-04. D-2 closed with accepted risks: A-01, A-05, A-12, A-13 and A-23 are UNVERIFIED; A-02, A-18 NOT TESTED; A-03 deferred (v1.1). Source: `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` §1–2. |
| S-3 | D-3 policy: GO with changes (F-D1…F-D4). Source: `reports/W0/D3_LEAD_MEMO.md` §6. |
| S-4 | Status words follow AGENTS.md: **PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED**. No emoji status codes anywhere in this file (AU-C21). Every result also states its evidence class: static, emulator, or physical device. |
| S-5 | No `W0/...` placeholder paths. Real paths: `docs/validation/…` (plan, protocols, results), `docs/research/…` (sources, policy), `reports/W0/…` (W0 reports), evidence root **`reports/W0/logs/`** (AU-C20). |

### Founder decisions (DECIDED)

| ID | Decision | Applied in | Date |
|---|---|---|---|
| FD-1 (F-D1) | Personal Play developer account. The 12-tester × 14-day closed test near release doubles as the deferred D-1 signal. PRD-owned; recorded here only because it fixes the release path (§3 build config) | §3, §8 | 2026-12-03 |
| FD-2 (F-D2) | Fire OS **sideload-only** in v1. No Amazon Appstore case. Vega not supported (AU-C09) | D-08 | 2026-12-03 |
| FD-3 (F-D3) | Keep FR-31 with the P-C4 rules: files only, refuse `.m3u8` / `.mpd` / `blob:` | FR-31 | 2026-12-03 |
| FD-4 (F-D4) | FR-16 not in v1 (P1 / v1.1). No `FOREGROUND_SERVICE_MEDIA_PLAYBACK` in the v1 manifest. §4 is split into v1 / v1.1 (AU-C18) | FR-16, §4 | 2026-12-03 |
| FD-5 (F-18, F-22) | **minSdk 26, targetSdk 36, compileSdk 37.** compileSdk ≠ targetSdk is allowed. compileSdk 36 held back Compose BOM 2026.08.00+ (Compose 1.12) and activity 1.13 in the harness (`prototype/w0-harness/README.md`, version notes 2026-11-28) | NFR-07, §3 | 2026-12-04 |
| FD-6 (F-20) | **Safe Browsing ON by default in `gms`**, disclosed in the privacy notice and in Settings. In `nogms` it is OFF and Settings shows "not available on this device type". **`MetricsOptOut=true` in both flavors.** Mechanism: a per-WebView setting applied by one owner (`WebViewFactory` in `WebViewProcessOwner`), not a manifest-only flag | D-13, NFR-11, §5, §5.1 | 2026-12-04 |
| FD-7 (F-25) | **Android 16 Back: migrate** to the predictive-back-compatible AndroidX API (`OnBackPressedDispatcher` / `OnBackPressedCallback`). No temporary opt-out (`android:enableOnBackInvokedCallback="false"` is not used). CI tests Back on API 36 (AU-C10); since FD-13 this runs in the emulator job at milestone acceptance and on Lead request, not on every PR | FR-05, FR-06, NFR-07, §3.5, §7 | 2026-12-04 |
| FD-8 (F-30) | **FR-56 covers every `accounts.google.com` sign-in**, including YouTube and Gmail, not only third-party OAuth (AU-C26) | FR-56, D-12 | 2026-12-04 |
| FD-9 (F-13) | Brand name / `applicationId`: **placeholder `dev.tvbrowse.browser` in W1**. The final name and ID are decided **before the first Play upload (≤W15)** | §3.6 | 2026-12-04 |
| FD-10 (F-31) | **Play App Signing.** The founder creates the upload key and keeps 2 backups before the first upload. Debug and release-like builds use a **committed, non-secret debug keystore** | §3.6, §5 | 2026-12-04 |
| FD-11 (F-10) | **Closed source, private repo, no F-Droid** in v1 (AU-C13). Revisit before the repo is made public | §5 | 2026-12-04 |
| FD-12 | **Human expert review, ½–1 day, after W1.1 and before W1.2 merges.** It covers §3 Architecture of this file plus the W1.1 skeleton PR. The founder picks the reviewer and the cost | §3 (review target), §7.5 | 2026-12-04 |
| FD-13 | **Faster CI, APK still from GitHub.** Every push runs a **fast job** (build of both flavors, unit tests, static analysis, source/manifest checks) with Gradle caching and **uploads the APKs** as before. The **emulator job** runs only at **milestone acceptance** or **on Lead request** (PR label `run-emulator`, or a manual workflow run), not on every push or PR. The founder keeps installing the APK downloaded from GitHub. Replaces "API 36 emulator on every PR" | §3.6, §7.2, §7.6 | 2026-12-05 |
| — (Standards) | **Engineering Standards approved**, including TECH_SPEC proposals **P-1…P-12**: build-only tools detekt + ktlint (through detekt `formatting`); ruff + shellcheck as CI-only tools for the remaining Python/shell tooling (P-8); coverage gate 80 % line / 70 % branch for `:core:*` | §3.3, §3.4, §3.6, §5, §5.1, §5.4, FR-43, §7 | 2026-12-05 |
| FD-14 | **Focus style without a ring** (founder-directed): focused icons turn `accent` `#FFC83D`; focused text controls, cards and the search field get a brighter surface and a 1.02× lift over 180 ms. Haier sofa check (about 3 m, identified within 1 s) at every milestone that adds focusable UI (`docs/product/TV_UI_BASELINE.md` §4) | FR-03, FR-15, §3.2 `:core:ui` | 2026-12-06 |
| FD-15 | **The user chooses the search engine on first launch; no engine is preselected.** The choice can be changed in Settings | FR-08, §9.2 T-1 | 2026-12-06 |
| FD-16 | **Search suggestions ON by default, disclosed on the first-run screen**, with an option to turn them off there and in Settings. No suggestion request before first run completes; first launch makes 0 app calls | FR-08, NFR-11, §9.2 T-1 | 2026-12-06 |
| FD-19 | **FR-33 defaults in W3–4:** desktop user agent for layout only, ~1280 px viewport and a default page zoom ship with the cursor and focus indication; per-site profiles stay in W5–7. Supersedes the AU-C27 phase | FR-33, §9.1 AU-C27 | 2026-12-09 |
| FD-20 | **Cursor first on web pages:** a page opens in cursor mode (FR-02); focus mode (FR-03) and scroll mode (FR-46) are chosen in the HUD menu and the last choice is remembered | FR-02, FR-03, FR-46 | 2026-12-10 |
| FD-21 | **No Fire TV remote check in W3–4:** Fire TV key codes stay in the FR-05 table and JVM test; the physical check is NOT TESTED (risk accepted) until a Fire TV device is available, and is needed before any Fire OS sideload release is announced | FR-05 | 2026-12-10 |

---

## 0. What changed in v1.3 (summary)

| Area | Change | Rows |
|---|---|---|
| Status and decisions | Status lines S-1…S-5 and FD-1…FD-12 at the top | S-*, FD-* |
| Architecture | §3 rewritten: 5 starting modules, dependency rules, single owners, MVI, diagram, build config | X-1, X-5, W-4, FD-5, FD-9, FD-10 |
| Navigation / Back | §3.5 Back table: WebView history is the live truth, the app copy is for restore only | W-8, X-4, FD-7 |
| W1–2 scope | 1 live WebView + in-memory tab model; FR-43 W1–2 acceptance | X-2 |
| Lifecycle / media | FR-12 rewritten (process-level timers); new FR-14b (browser-owned fullscreen media keys, W3–4) | W-4, W-5 |
| Policy (D-3) | FR-16, FR-25, FR-31, FR-37, FR-55, FR-56, §4, §5 | P-C1…P-C8, P-C12 |
| Security | §5.1 security defaults table + enforcing unit test | X-3, FD-6 |
| Permissions | §4 split into v1 / v1.1; `RUN_USER_INITIATED_JOBS`; fallback API 26–33 | FD-4, P-C4, P-C7 |
| NFR | NFR-01 metric "decide by W5"; NFR-03 on release-like build; NFR-07 = FD-5; NFR-11 app vs WebView/OS calls | W-10, X-8, AU-C16 |
| Testing | New §7 Test strategy + diagnostics panel | X-6, X-7, X-8 |
| Open items | New §9 with deadlines; AU-C27 decided (FR-33 = W5–7) | Section F |
| Acceptance wording | Acceptance describes what the user sees; plumbing checks are labelled "guard" | W-9 |
| History | §11 CHANGELOG, one line per change-list row | all |

---

## 1. Functional requirements

> **Acceptance rule (W-9):** the *Acceptance* column says what the **user sees**. Internal checks that support it are marked **Guard:** and never replace the user-visible check.
> **Source tags** (`E Q…`, `C#…`, `Review §…`) are kept from v1.2. Their glossary is due by W3 (AU-C32, Product-owned).

### 1.1 Core / Input

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-01 | Single-Activity shell. The web view is shown through a `BrowserEngine` interface (§3). Only `:engine:webview` imports `android.webkit` | P0 | W1–2 | The app opens to Home and a typed URL shows the page. **Guard:** `FakeEngine` unit tests pass; CI import check finds no `android.webkit` outside `:engine:webview` | E Q1, X-1 |
| FR-02 | Virtual cursor: `Choreographer` 60 fps velocity, 150 ms micro-precision → cubic acceleration → friction. **Default input mode on web pages (FD-20)**; the user's mode choice (cursor, focus, scroll) is remembered | P0 | W3–4 | The cursor moves smoothly and a small `[X]` close button can be hit. **Guard:** NFR-02 | C#15A |
| FR-03 | Spatial/focus mode: directional jump between `a`, `button`, `input`, `[tabindex]`. **Plus a browser-drawn focus indication (FD-14 style: no ring, outline or glow; `TV_UI_BASELINE.md` §4) / cursor fallback when a site hides D-pad focus** (W-6, W0 N6) | P0 | W3–4 | On a 5-link test page each link can be selected with the D-pad. On YouTube (focus hidden by the site in W0) the user always sees where focus is | E Q4, W-6 |
| FR-04 | Auto-hide after 3.5 s idle (video 1.5 s). Hide at once on `SOURCE_MOUSE`, show again on D-pad | P0 | W3–4 | With a hardware mouse there are **never 2 cursors** on screen | C#14 |
| FR-05 | Key normalisation (`DPAD_CENTER` / `ENTER` / `NUMPAD_ENTER` / `BUTTON_A` → select). No dependency on a Menu key. **Back is not a key event:** with targetSdk 36 on Android 16, `KEYCODE_BACK` is not dispatched and `onBackPressed` is not called [AD7]. Back is handled only through `OnBackPressedDispatcher` (FD-7, §3.5) | P0 | W3–4 (Back path from W1.3) | Select works with a Google TV remote; Fire TV key codes are covered by the JVM key-table test, and the physical Fire TV remote check is NOT TESTED (FD-21). Back behaves as §3.5 on an API 36 emulator and on the Haier | E Q6, FD-7 |
| FR-06 | Back priority (FD-7, §3.5): fullscreen → popup/menu/dialog → WebView history (`goBack()`) → browser screen → Home → exit. Each step is one `OnBackPressedCallback` whose `isEnabled` comes from `UiState` [AD8]. Long-press OK = context menu on a link or element (W3–4); anywhere else, and always in W1.3, long-press OK opens the HUD menu (FR-07). **"Open in Incognito" is HIDDEN in v1** (with FR-35/P1) | P0 | W1.3 (4 Back cases) + W3–4 (menus, context menu) | The 4 cases in §3.5 behave as the table says. v1 context menu shows: new/background tab, download, copy URL | E Q4, C#6, W-8 |
| FR-07 | Top auto-reveal HUD toolbar (cursor at the top edge, or Back). **No Pie Menu.** **A loading indicator is shown from the moment a navigation starts** (W-7). **Focus mode, before the cursor exists (W1.3, Lead decision 2026-12-07):** the HUD reveals *without focus* on every main-frame navigation start and on Back (it shows the URL and loading state, then hides 3.5 s after the page is visible); it **takes focus** on (a) DPAD_UP that the page did not handle (`WebViewClient.onUnhandledKeyEvent`; UNVERIFIED on sites that consume every key), (b) long-press OK, which opens the HUD menu, and (c) the Menu key where the remote has one (a shortcut only; FR-05). (b) is the page-independent path | P0 | W1–2 | Fully navigable with the D-pad. After the user opens a site, the user sees a loading state at once and never the old page presented as the new one (W0 N1/N4) | E Q5, C#6, W-7 |
| FR-08 | Search-first URL entry + engine picker. **The address bar shows the requested URL immediately** (W-7). **Engine choice (FD-15):** the first-run screen lists the engines with none preselected; the choice can be changed in Settings; until an engine is chosen, bare words open the picker and URLs still navigate. **Suggestions preference (FD-16):** ON by default, disclosed on the first-run screen, can be turned off there and in Settings; no suggestion request before first run completes. The suggestion UI and requests arrive with FR-29 (see §9.2 T-1) | P0 | W1–2 (entry; first run and engine choice in W1.3b) + W5–7 (suggestions) | A site opens in **≤3 interactions** from Home, with no stale page or URL. "Interaction" is defined in `docs/product/TV_UI_BASELINE.md` (Product-owned, X-9, AU-C41). Suggestions appear in <100 ms (W5–7) | E Q4, C#2, W-7, X-9 |
| FR-09 | Configurable key remapping | P1 | v1.1 | "Blue = new tab" works | E Q6 |
| FR-10 | Media keys → `<video>` JS; adaptive scrub (10 s → 30 s → 1 min on hold) | P1 | v1.1 | YouTube-style scrub bar. (One-step-per-press seeking in fullscreen is already P0 in FR-14b) | C#15B |
| FR-41 | **Typing mitigation (scope reduced): saved text snippets + URL/search shortcuts + suggestions ONLY.** No custom IME, no JS text injection | P0 | W3–4 | **5 users × 3 forms:** median completion time ≥30 % lower than the A-33 baseline (`docs/validation/protocols.md`). The A-33 baseline is measured in W3–4 (AU-C24) | C#2,#16,#27 |
| FR-41b | Custom predictive on-screen IME (WebView input uses the system IME; selection, password fields, autofill and JS injection would all need handling) | P1 | v1.1 | Separate spec + usability test; not in v1 at all | Review §2 |
| FR-46 | Edge auto-scroll (smooth scroll when the cursor is at the edge) + scroll-only mode | P0 | W3–4 | At 1080p the user reaches the end of a long page without 20+ clicks | E Q4 |
| FR-56 | **Google sign-in honest fallback (FD-8, P-C2, X-10).** Scope: **every** navigation to `accounts.google.com` (YouTube, Gmail, third-party "Sign in with Google"). Detection on **main-frame navigations and redirects**: `shouldOverrideUrlLoading` (called for page-, user- and HTTP-redirect-initiated navigations, not for app `loadUrl()` [AD2]) **plus** the app's own `loadUrl` path (address bar, Home tiles). The navigation is cancelled and this message is shown (text from `docs/research/policy-D3.md` §3 draft):<br>Title: **Google sign-in can't open here**<br>Body: *"Google blocks its sign-in page inside apps with built-in browsers, to protect your account (code: disallowed_useragent). To continue, use this service's own TV app, or sign in on your phone or computer. If the site offers another sign-in method (email or code), you can use that instead."*<br>Button: **[ OK ]** only (default focus; Center or Back closes it). **No "open in another browser" button, no UA change, no Google logo** (policy-D3 D-02, D-06 TV-WB, D-13) | P0 | W1–2 (W1.3) | On YouTube "Sign in", on Gmail, and on a third-party "Sign in with Google" button, the user sees this message with OK focused, closes it with Center or Back, and stays on the previous page. No other button is shown. **Re-run this acceptance whenever the default UA changes** (FR-33, X-10) | Review §2, policy-D3 C-2, FD-8 |

### 1.2 Tabs / memory / lifecycle

> **W1–2 scope (X-2, AU-C14):** W1–2 has **exactly 1 live WebView and an in-memory tab model** (current URL + nav-history mirror). Room, `TabState`, the optional standby WebView and process-death restore arrive in **W5–7**.

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-11 | `TabManager` (§3.4): tab model separate from WebView; **hard ceiling 2 live = 1 active + 1 optional standby**. The meaning of "standby" (blank prewarm vs MRU live page) is open: §9 AU-C15, A-16, decide by W5 | P0 | W5–7 (W1–2: 1 live WebView, X-2) | With 10 tabs open, switching to any tab shows its page; memory stays inside NFR-01. **Guard:** ≤2 live WebViews in the diagnostics panel | E Q10, C#4, X-2 |
| FR-12 | **Process-level WebView lifecycle (W-4, L1, AU-C15 first half).** `pauseTimers()` / `resumeTimers()` act on **all WebViews in the process** [AD1], so **only `WebViewProcessOwner`** calls them: pause when the app goes to the background, resume when it comes back to the foreground. **No per-WebView, per-tab or per-pool `pauseTimers()`.** Per-instance `onPause()` / `onResume()` for a hidden WebView is allowed, but `onPause()` does not pause JavaScript [AD1]. Only the active WebView renders; non-active tabs above the FR-11 ceiling are destroyed (teardown order per [AD6]); `onTrimMemory` eviction (W5–7). **Video pauses when the user leaves the app** (policy-D3 D-06 TV-NP, treated as a must, P-C1). The exact mechanism for pausing page video on leave is UNVERIFIED and is proven by the device test | P0 | W1–2 (timer owner, W1.2) + W5–7 (eviction) | (1) Press Back to exit while a YouTube video plays, relaunch, start a video: **it plays** (L1 regression, W1.2). (2) Press Home while a video plays: the video does not keep playing; return: the page responds to input. Memory target: NFR-01 | C#4,#7,#18,#20,#23, W-4 |
| FR-13 | **Restore-only copy of navigation state (W-8, AU-C12).** During a live session the WebView back/forward list is the truth (§3.5). The app mirrors it on `doUpdateVisitedHistory` via `copyBackForwardList()` [AD2][AD1]. The copy lives **in memory in W1–2** and in **Room (`TabState` + nav-history + thumbnail) from W5–7**. It is used **only to restore** after a renderer crash or process death. The 1 MB `savedInstanceState` budget is shared by all WebViews; any `saveState` Bundle stays in memory or uses `WebViewCompat.saveState(maxSizeBytes)` [AD5], never an unbounded Parcel. The restore mechanism (state snapshot vs replaying the URL list) is chosen in the FR-13 design note **by W5** | P0 | W1–2 (memory mirror) + W5–7 (Room, process death) | Press Home, wait 10 min (or force process death), reopen: the same page is shown, scroll is **approximately** the same (SPA / infinite-scroll pages may differ; the app never promises exact scroll), Back goes to the previous page, Forward works where it worked before. A page with a very large history does not crash the app | C#4, Review §2, W-8 |
| FR-14 | **Defensive** sleep/wake durability (W-2): `configChanges` lock (D-09); `onConfigurationChanged` does not touch the WebView or custom view; durability comes from FR-13 + FR-43. A-01 is UNVERIFIED | P0 | W5 | A Bluetooth remote sleeps/wakes 10× during a playing video: the video and page are still there. Before the closed test, a **logged physical P1 run on the real app** is recorded (release checklist; P1 split is open, §9 AU-C29) | C#1, W-2 |
| **FR-14b (new)** | **Browser-owned fullscreen media keys (W-5, L2).** When a page enters fullscreen (`onShowCustomView`, always paired with `onHideCustomView` [AD10]), the browser puts focus on the focusable descendant inside the custom view (Chromium `FullScreenView` forwards `requestFocus` / `dispatchKeyEvent` into the content; source cited in `prototype/w0-harness/README.md`), not on the wrapper. `InputController` maps: OK/Center and Play/Pause → toggle play/pause; Left/Right and Rewind/Fast-forward → seek −10 s / +10 s, clamped to the media length; **one action per press, key repeats consumed**; if the page has no controllable media element, exactly one native DOWN/UP is replayed to the page; a short on-screen label shows the result. Back leaves fullscreen first (FR-06). The minimal custom-view enter/exit needed here moves forward from FR-22 to W3–4 (§9.2 T-3) | P0 | W3–4 (Input) | In fullscreen on YouTube and on a plain `<video>` test page: OK pauses and resumes and the user sees **"Paused" / "Playing"**; Left/Right jump back/forward and the user sees **"−10s" / "+10s"**; holding Right moves one step only; on a page without a usable video the page still reacts to the key and the user sees **"No video control"**; Back leaves fullscreen and the video continues in the page. Checked on the Haier, and on the API 36 emulator for the `<video>` page | L2, W-5, M2.8–M2.10.3 |
| FR-15 | Grid tab switcher, max 8–12 tabs, focus visible | P0 | W5–7 | At 10 feet the user can see which tab has focus (TV UI baseline §4 focus style, FD-14) | E Q10 |
| FR-16 | **Background audio only (P-C1, FD-4).** MediaSession + Now Playing card; `FOREGROUND_SERVICE_MEDIA_PLAYBACK` FGS (Play Console FGS declaration + demo video [S3b]). **No media PiP on TV**: TV builds do not set `supportsPictureInPicture` for media (policy-D3 D-06 TV-IE, D-07). **Video pauses when the user leaves the app** (TV-NP, must) | P1 | v1.1 (not in v1; no `mediaPlayback` FGS in the v1 manifest) | Audio from a page continues after Home and the user sees a Now Playing card that can pause/play. Video always pauses when the user leaves | C#4, policy-D3 C-1, AU-C08 |
| FR-43 | **`onRenderProcessGone` recovery (owner: `WebViewProcessOwner`).** Several WebViews of one app can share one renderer process, and the callback runs **for each affected WebView** [AD2]. Each dead WebView is removed and destroyed, references are cleared, a new WebView is created from the restore copy (FR-13), and the callback returns `true` (returning `false` crashes or kills the app [AD2]). **Crash-loop guard:** at most 2 recoveries per 60 s sliding window, measured with `SystemClock.elapsedRealtime()`, never the wall clock (P-11); the 3rd crash in that window shows an error page that the user can dismiss with the D-pad. API 26+. Device scope on single-process WebView is open: §9 AU-C06 | P0 | W1–2 (1 WebView, X-2) + W5–7 (active + standby) | **W1–2 (X-2):** after a renderer crash (`chrome://crash` typed in the URL bar of a debug build) **the tab reloads its last URL and the app stays alive** (emulator + Haier, diagnostics panel photo). **W5–7:** the same with 2 live WebViews plus forced memory pressure: the app does not exit and both tabs come back [S23] | Review §2, X-2 |

### 1.3 Ad-block / popups / windows

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-17 | **v1 filter list:** curated `hosts.txt` bundled in the APK, **permissive-only subset** (MIT / CC BY / CC0 sources only, from the official StevenBlack README source-licence table [S21]). The repo/script is MIT, but the aggregated data includes CC BY-NC-SA / "non-commercial with attribution" → **do not write "MIT" until A-17 is resolved**. In-app `NOTICE` + attribution + version/date. `shouldInterceptRequest` trie. **Updates only with an app release in v1; no network call. The in-memory set counts towards NFR-01** → subset cap (target ≤20k entries) and memory measured | P0 | W8–9 | On the ad test pages the user sees ads removed and a blocked count; a per-site "allow ads" toggle restores ads on that site; the NOTICE screen is reachable from About. **Guard:** NFR-04, list size + RAM delta report | E Q12, C#28 |
| FR-18 | Cosmetic filtering (`addDocumentStartJavaScript` + fallback) | P1 | v1.1 | No visible flicker | C#9 |
| FR-19 | **Cross-origin REDIRECT guard only** (gesture timestamp + 800 ms + toast "Press Back to allow"). `onCreateWindow` / new-window logic lives **only in FR-45** | P1 | v1.1 | On a streaming test site an ad redirect is stopped and the user sees the toast; no overlap with FR-45 (combined test page: §9 AU-C30) | C#17 |
| FR-20 | EasyList/EasyPrivacy + signed weekly mirror (user-triggered/opt-in, never on first run); `adblock-rust` JNI only if a benchmark or p95 bottleneck needs it; **re-check non-commercial source terms before v2 Pro** | P2 | v2 | Licence review PASS | C#28 |
| FR-21 | **Ad-block KPI (W-1, F-H7):** d3ward is dead. KPI = **Turtlecute** (`adblock.turtlecute.org`) score of the **app build vs the plain-WebView control** on the same network/DNS, 3 runs each. Control baseline measured in W0: **median 11 % (9–16)**. **No "95%" claim anywhere.** The ≥70 % target and the empty-200 validity question are decided **by W8** (§9) | P0 | W8–9 | The Turtlecute score of the app is reported next to the control, 3 runs each, with the median; the gap is the KPI | C#28, W-1 |
| FR-44 | Service-worker coverage: `ServiceWorkerControllerCompat` + `SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST` guard, set before the first WebView; if unsupported, skip and disclose the coverage gap | P0 | W8–9 | On a service-worker site the blocked count goes up; on an old WebView the app does not crash [S24][S25] | Review §2 (v1.1) |
| FR-45 | **Single owner of `window.open` / `target=_blank` (P0):** gesture + **same-origin** → new tab; gesture + **cross-origin** → **confirmation prompt** ("Site wants to open [domain] — Allow/Block") *even with a gesture*; gesture age >800 ms (delayed popunder) or no gesture → block + toast; per-site allow-list. `onCreateWindow` is handled here. `onCreateWindow` has no trustworthy opener and needs a new WebView [AD10]; the 2-WebView ceiling conflict is open: §9 AU-C07 (W8) | P0 | W8–9 | On 5 test pages including a delayed popunder, the user sees no ad tab and no redirect chain, and sees the prompt for cross-origin popups | Review §1 |
| FR-55 | Honest ad-block copy: in-app and in the listing, **YouTube / first-party ads are not blocked** (same content domains; DNS/hosts blocking breaks playback [S22]). **Release gate:** every store-copy change is checked against the banned/risky word list in `docs/research/policy-D3.md` §2 (P-C6). GeckoView+uBlock = P2 explore | P0 | W8–9 (in-app copy, aligned to PRD §8, AU-C35) + W13–16 (listing gate) | The user sees the "YouTube ads are not blocked" sentence in the app. **Guard:** listing review against policy-D3 §2 = PASS before each upload | Review §2 (v1.1), P-C6 |

### 1.4 Media

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-22 | `onShowCustomView` / `onHideCustomView` (paired [AD10]), system UI hidden, `FLAG_KEEP_SCREEN_ON`, autoplay requires a user gesture (`mediaPlaybackRequiresUserGesture=true`, the platform default [AD3]). The basic enter/exit used by FR-14b arrives in W3–4 | P0 | W10–12 (W3–4 basic, FR-14b) | Fullscreen in/out is stable on 5 video sites; the screen does not sleep during playback | E Q7 |
| FR-23 | Direct / **user-provided** media URLs → **Media3/ExoPlayer bundled in every flavor** (no dynamic feature module / SplitCompat / two packaging paths — D-10 revised) | P0 | W10–12 | The user can choose HLS resolution (Auto/360/720/1080), audio track and seek, in both `gms` and `nogms` | C#8,#13 |
| FR-24 | Subtitles: in-stream VTT/SRT + local file pick; track UI | P0 | W10–12 | Subtitles on/off in 1 click | C#13 |
| FR-25 | Stream sniffer, **play-only (P-C3).** Guardrails: (a) it only offers **"Play in full-screen player"** and **never** offers save/download for a detected media URL; (b) no list of "detected streams"; (c) hidden on DRM/EME pages; (d) no auto-trigger, only after a user action on that page; (e) not mentioned in store copy. No auth/DRM bypass | P1 | v1.1 (after A-03) | A-03 PASS; the user never sees a download option for a detected stream | C#21, policy-D3 C-3 |
| FR-26 | "Open with" intent to another installed player, always available (the listing does not name player brands, policy-D3 §2.2) | P0 | W10–12 | For an unsupported codec the user sees a clear message and the "Open with" option | E Q9 |
| FR-27 | Netflix/Prime URL → `ACTION_VIEW` deep link, otherwise a clean message | P1 | v1.1 | No black screen | C#12 |
| FR-28 | OpenSubtitles API (key/quota/ToS conflict with "no paid APIs") | P2 | v2 | A-08 | C#13 |

### 1.5 Data / downloads / compat / privacy

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-29 | Room (bookmarks, history+FTS4, downloads, `TabState`, nav-history), DataStore, thumbnails in `cacheDir`. Arrives with `:core:data` (§3.2) | P0 | W5–7 | History suggestions appear in <100 ms | E Q11 |
| FR-30 | Bookmarks import/export (Netscape HTML + JSON) | P0 | W5–7 | A Chrome export imports on the TV and the bookmarks show | C#5 |
| FR-31 | **Downloader, files only (FD-3, P-C4, AU-C05).** A download starts only when **the page itself starts a file download** (`setDownloadListener` / `Content-Disposition: attachment`) or the user enters a direct file URL. **Refuse** media manifests and streams (`.m3u8`, `.mpd`, `blob:`, MSE) with a neutral message. No download button on video players. Engine: **user-initiated data transfer (UIDT) job on API 34+** — needs `RUN_USER_INITIATED_JOBS`, `setUserInitiated(true)` and a notification; a user stop of the job kills the app process [AD9]. **Fallback on API 26–33** (memo finding 1; minSdk 26): WorkManager long-running work / `dataSync` FGS [AD9]. The `dataSync` declaration + video are required because they depend on targetSdk, not on the device. `Service.onTimeout()` handling is kept defensively [S26][S27]; whether the Android 15 `dataSync` time limit can ever hit the API 26–33 fallback is UNVERIFIED. **In-app progress UI** (TV has practically no notification shade). Filename sanitising; no APK auto-open | P0 | W13–14 | The user selects a file link → confirms → sees in-app progress; presses Home and returns → progress continued → file complete. A `.m3u8` / `.mpd` / `blob:` link shows the neutral "can't be downloaded" message. No download button appears on any video player | C#11, Review §2, policy-D3 C-4 |
| FR-31b | Multi-thread + SAF `ACTION_OPEN_DOCUMENT_TREE` (USB/SD) + custom folder | P1 | v1.1 | The file is written to USB | C#11 |
| FR-32 | APK "Install" helper — **`nogms`/sideload only**, no `REQUEST_INSTALL_PACKAGES` in the Play build | P2 | v2 | A-09 | C#11 |
| FR-33 | Per-site rendering: **default desktop UA + ~1280 px viewport + zoom 50–300 % + `textZoom`**, per-domain profile in Room, 1-click site settings. **UA is for LAYOUT only — never a Google OAuth bypass (FR-56).** The `; wv` removal experiment (FR-33b) stays **deleted**. **Phase (FD-19, supersedes AU-C27):** the defaults (desktop UA for layout, ~1280 px viewport, a default page zoom) ship in **W3–4** with FR-02 and FR-03; per-domain profiles, remembered zoom and site settings stay in **W5–7** with Room (FR-29). W1.3 uses the WebView default UA. Changing the default UA triggers the FR-56 re-test (X-10) | P0 | W3–4 (defaults) + W5–7 (per-site) | **W3–4:** on Google search results, facebook.com and 1 other site from the test list at 1080p, the desktop layout is served, the main column fits the screen without horizontal scrolling, and body text meets the TV UI baseline minimum size; FR-56 still shows its message on `accounts.google.com`. **W5–7:** a zoom change is remembered on revisit | C#3,#10,#22, Review §2, AU-C27 |
| FR-34 | 10-foot Reader Mode (`Readability.js`) | P1 | v1.1 | 28 sp dark view | C#27 |
| FR-35 | Incognito: `MULTI_PROFILE` → fallback `setDataDirectorySuffix` separate process; the FR-06 menu item ships with it | P1 | v1.1 | No cookie leak between profiles | E Q13 |
| FR-36 | Voice search `RecognizerIntent` — **P1, `gms` only**; hidden in `nogms` | P1 | v1.1 | No crash on Fire TV | E Q15 |
| FR-37 | Local Home: Compose speed dial or `WebViewAssetLoader`; no remote `browserZip.zip`. **Neutral default (P-C5):** no piracy, IPTV, "TV sites" or brand presets and **no bundled third-party favicons**; W1.3 Home = focused search box + a Settings-only dock (no tiles); "Add site" or letter tiles arrive with FR-29. Store screenshots use our own demo pages. Saved tiles persist with FR-29 (see §9.2 T-2) | P0 | W1–2 (Home) + W5–7 (saved tiles) | **Airplane mode + first run:** the user sees the one-time Welcome screen (FD-15/16) and then Home with the search box, no error, and the app makes 0 network calls (NFR-11). No third-party brand appears on Home | E Q14/17, Review §2, policy-D3 C-5 |
| FR-38 | Customisation: engine picker, OLED theme, cursor size/colour/speed, wallpaper, speed-dial grid | P1 | v1.1 | All settings reachable with the D-pad | C#19 |
| FR-39 | Phone web-remote (local WebSocket + QR + PWA): live keyboard/trackpad/send link/media. **No FGS — the server is bound only while the app is in the foreground**; opt-in, no cloud. TV Bro has no separate companion app and sends only text/links/files (A-30 §2 C22-b, §3): send-link is parity; the LAN-only live keyboard/trackpad/media control is still different (A-30 §3) | P1 | v1.1 | 30-min Doze test; form text typed on the phone appears on the TV | C#2,#16,#26 |
| FR-40 | Cloud sync — `gms` only, opt-in | P2 | v2 | Privacy disclosure shown | C#26 |

### 1.6 Browser basics

| ID | Requirement | Pri | Phase | Acceptance | Source |
|---|---|---|---|---|---|
| FR-42 | **Reserved.** Never defined in any version; the ID is not reused (AU-C37) | — | — | — | Audit C-37 |
| FR-47 | File upload `onShowFileChooser` + SAF `ACTION_OPEN_DOCUMENT` — **no `READ_MEDIA_*`** | P1 | v1.1 | A file can be selected on 3 forms | Review §2 |
| FR-48 | Site permission prompts: **geolocation unsupported in v1** (no location permission declared; if a site asks, the user sees a clear "not supported" message). Notifications and `onPermissionRequest` (camera/mic) → user prompt + per-site allow/deny. `CAMERA` / `RECORD_AUDIO` declared with `<uses-feature … required=false>` (§4). Decisions last for the session in W1–2 and are persisted with `:core:data` in W5–7 (§9.2 T-2) | P0 | W1–2 (prompt) + W5–7 (persisted) | The user always sees a prompt before camera/mic is used (never a silent grant); Deny works; a revoked site asks again. **Guard:** Play TV device filter not triggered (`required=false`) | Review §1/§2 |
| FR-49 | Clear browsing data UI (cookies/cache/history/form/site settings) | P0 | W5–7 | After clearing, the user is signed out of a test site (no residual cookie) | E Q19 |
| FR-50 | History UI: FTS search, delete individual/range | P0 | W5–7 | With 1,000 entries, search results appear in <100 ms | E Q11 |
| FR-51 | Default-browser intent filter (`VIEW` http/https + `BROWSABLE`) — **Google TV only**; no assumption for Fire OS | P1 | v1.1 only | On Android TV a link opens in the app; Fire TV degrades gracefully | Review §1 |
| FR-52 | Sideload updates: user-triggered "Check for updates" → static `version.json` + signed SHA-256 → install intent; no auto-download, no first-run call | P1 | v1.1 only | A tampered APK is rejected with a message | Review §3 |
| FR-53 | **No hardcoded strings from W1**; all user-facing strings in resources (structure only) | P0 | W1 (W1.1 CI check) | With the pseudolocale enabled, every visible string on Home and in the HUD is pseudo-translated. **Guard:** CI pseudolocale/hardcoded-text check (X-5) | Review §3, X-5 |
| FR-53b | `ur` (RTL) translation | P1 | v1.1 | RTL layout + 10-foot sizes | Review §3 |
| FR-54 | Find-in-page (D-pad friendly) | P1 | v1.1 only | Highlight + next/prev | E Q4 |

> **Legend check:** FR-47/51/52/54 and `ur` are **not in the W1–W16 roadmap** — all v1.1. FR-41b is also P1. FR-16 is P1 (FD-4).

---

## 2. Non-functional requirements

| ID | Metric | Target | Measurement |
|---|---|---|---|
| NFR-01 | Total memory of app + WebView renderer + GPU + filter-list set. **The metric itself is open: decide by W5** (§9 AU-C16/C-17/C-38) | Provisional: ≤250 MB idle with 10 tabs (1 active + 1 standby), ≤400 MB 1080p HLS (2 GB device). Must also meet Play **TV-ME: ≤280 MB total (Anon+Swap + Graphics + File) on 1 GB low-RAM TVs**, ≤200 MB Anon+Swap + Graphics strongly recommended (policy-D3 D-06, D-08) | Host **and renderer by PID** (WebView memory is mostly native and lives in the renderer process [AD6]); `dumpsys meminfo` per PID + `gfxinfo` + filter-set delta. Final method by W5 |
| NFR-02 | Cursor pacing | ≥55 fps, no frame >32 ms | Choreographer / Perfetto |
| NFR-03 | Cold start **on the release-like build** (W-10, AU-C33) | <2 s | `reportFullyDrawn()`; 5 cold starts per milestone on the release-like build (from W1.1), median reported. The W0 debug median ≈6.9 s on the Haier is **not** a baseline for this target |
| NFR-04 | Ad-block overhead | <1 ms/request p95 | Instrumented callback |
| NFR-05 | **Two separate metrics:** (a) **internal quality target = user-perceived crash rate ≤0.3 %** (`gms`, Play vitals); (b) `nogms` = opt-in ACRA **sample** of crash-free sessions (not a population claim). **1.09 % / 0.47 % / 8 % are Play penalty floors, not targets** [S3a] | ≤0.3 % · ACRA opt-in labelled | Play Console + self-hosted ACRA |
| NFR-06 | 30-min scripted LMK session: 10 tabs → 3 loads → 10 min 1080p → Home/restore ×3 → BT sleep ×10 + `chrome://crash` with 2 WebViews | **0 app-process exits** ("0 kills" means 0 app-process exits; the deliberate renderer crash does not count, AU-C38). Device scope on single-process WebView: §9 AU-C06 | `docs/validation/protocols.md` P4; evidence under `reports/W0/logs/` convention |
| NFR-07 | **minSdk 26 · targetSdk 36 · compileSdk 37 (FD-5).** Back via `OnBackPressedDispatcher`, tested on API 36 (FD-7). 32- and 64-bit ABIs and 16 KB page size (policy-D3 D-06 TV-G6) | As stated | Gradle config; CI matrix (§7.2); `apkanalyzer` ABI check |
| NFR-08 | **One size target, both flavors:** APK ≤20 MB (Media3 bundled) — no DFM/split target | ≤20 MB | `apkanalyzer` |
| NFR-09 | D-pad-only coverage 100 % | 100 % | TalkBack + audit |
| NFR-10 | Permissions only from the **§4 allow-list** (including `CAMERA`, `RECORD_AUDIO`, FGS types, `uses-feature`) | 0 extra entries | CI check on the **merged** manifest of every flavor/build type, from W1.1 (X-5) |
| NFR-11 | **Zero network calls from app code** on first run and idle (X-8). Two classes are reported separately: **(a) app calls** — must be 0 (favicons none/bundled FR-37, filter list bundled FR-17, no analytics); **(b) WebView/OS calls** — listed, not counted as app calls, and disclosed: Safe Browsing in `gms` (FD-6; WebView Safe Browsing uses Play Services and real-time checks from M126 [S31]), WebView component and Play Services updates. `MetricsOptOut=true` in both flavors [AD4] | (a) = 0; (b) listed + disclosed | P5 on the CI emulator behind a capturing proxy + packet capture; airplane-mode first launch on the Haier (§7.4) |
| NFR-12 | No crash on old or missing WebView (W-3; A-12 UNVERIFIED: the Haier WebView auto-updated 157 → 158). Minimum-version and missing-WebView guards | 0 crashes | `WebViewFeature` guards; missing/old WebView shows a clear message; low-RAM box test by W5 (F-05) |

---

## 3. Architecture & decisions

> §3 is the review target of FD-12 (human expert review after W1.1, before W1.2 merges). The W0 harness (`prototype/w0-harness/`) is **reference only**: no code is copied into `app/` without a rewrite and tests (L9).

### 3.1 Diagram

```
                       ┌───────────────────────────── :app ─────────────────────────────┐
                       │ MainActivity (single Activity) · Hilt graph · flavors gms/nogms │
                       │ build types debug / releaseLike / release · manifest            │
                       └──────┬──────────────────────┬───────────────────────┬──────────┘
                              │                      │                       │
                 ┌────────────▼───────────┐  ┌───────▼────────┐  ┌───────────▼──────────────┐
                 │ :feature:browser       │  │ :core:ui       │  │ :engine:webview          │
                 │ BrowserScreen (Compose │  │ TV theme, focus│  │ (ONLY android.webkit /   │
                 │ for TV) ◄── UiState    │  │ ring, strings, │  │  androidx.webkit user)   │
                 │ BrowserViewModel (MVI) │  │ EngineSurface  │  │ SystemWebViewEngine      │
                 │ InputController        │  │ (interface)    │  │ WebViewProcessOwner      │
                 │  keys + BackCallbacks  │  └───────▲────────┘  │  ├ timers (process-wide) │
                 └───────┬────────────────┘          │           │  ├ renderer recovery     │
                         │ Intent / EngineCommand    │           │  └ WebViewFactory        │
                         ▼                           │           │    (SecurityDefaults)    │
                 ┌──────────────────────────────┐    │           └──────┬───────────────────┘
                 │ :core:engine (pure Kotlin)   │◄───┼──────────────────┘ implements
                 │ BrowserEngine · EngineEvent  │    │
                 │ TabManager · NavMirror       │    └── :engine:webview implements EngineSurface
                 │ testFixtures: FakeEngine     │
                 └──────────────────────────────┘
   added later:  :core:data (Room/DataStore, W5–7) · :feature:home · :feature:settings
```

Runtime flow: remote key / Back → `InputController` → `Intent` → `BrowserViewModel` reducer → new immutable `UiState` (Compose renders) and/or `EngineCommand` → `BrowserEngine` → `SystemWebViewEngine` → WebView. WebView callbacks → `EngineEvent` (`PageStarted`, `HistoryChanged`, `RendererGone`, …) → `TabManager` / ViewModel → `UiState`.

### 3.2 Modules (X-1)

| Module | Starts | Contains | May depend on |
|---|---|---|---|
| `:app` | W1.1 | `MainActivity`, Hilt `@HiltAndroidApp`, DI bindings, manifest, flavors, build types | all modules (wiring only, no feature logic) |
| `:core:engine` | W1.1 | Pure Kotlin/JVM: `BrowserEngine` interface, `EngineEvent` / `EngineCommand`, `TabManager`, `NavMirror`, URL validation, FR-56 URL matcher. `FakeEngine` in the **`testFixtures`** source set (test-only, never in the APK; Lead triage "fixtures only in test source sets") | Kotlin stdlib, coroutines only. **No Android SDK** |
| `:engine:webview` | W1.1 | `SystemWebViewEngine`, `WebViewProcessOwner`, `WebViewFactory` + `SecurityDefaults` applier, `EngineSurface` implementation (`AndroidView`) | `:core:engine`, `:core:ui`, `androidx.webkit` |
| `:core:ui` | W1.1 | Compose for TV theme, focus style (FD-14, no ring), 10-foot type scale (from `docs/product/TV_UI_BASELINE.md`), shared components, `EngineSurface` interface, string resources | Compose, tv-material |
| `:feature:browser` | W1.1 | `BrowserScreen`, `BrowserViewModel`, `UiState`, `InputController`, Back callbacks, HUD, URL entry, FR-56 dialog, empty Home (W1) | `:core:engine`, `:core:ui` (later `:core:data`). **Never `:engine:webview`** |
| `:core:data` | first milestone that persists data: **W1.3b** with DataStore Preferences only (first-run state, engine choice, suggestions and Safe Browsing preferences; Lead decision 2026-12-07). Room arrives **W5–7** (FR-13, FR-29, X-2) | Room (TabState, nav-history, bookmarks, history+FTS), DataStore, repositories behind interfaces in `:core:engine` | `:core:engine` |
| `:feature:home` | when Home grows beyond the W1 empty Home + search box (saved tiles, FR-37 with FR-29) — expected W5–7 | Home / speed dial | `:core:engine`, `:core:ui`, `:core:data` |
| `:feature:settings` | with the first settings screen: **W1.3b** (search engine FD-15, suggestions FD-16, Safe Browsing FD-6, privacy notice, About and licences). Site permissions (FR-48) join in W5–7 | Settings, About/NOTICE | `:core:engine`, `:core:ui`, `:core:data` |

The PR that adds a module updates this table.

### 3.3 Dependency rules

1. `android.webkit.*` and `androidx.webkit.*` are imported **only** in `:engine:webview`. Enforced by a CI check over sources (a Gradle/grep task; no new dependency). Violations block the merge. **The same source check also enforces (P-9):** no `addJavascriptInterface`; no `KEYCODE_BACK` handling and no `onBackPressed` override (FD-7); no `GlobalScope`, `runBlocking` or `Thread.sleep` in `main` sources; no `getDeclaredMethod` / `getMethod` / `getDeclaredField` / `setAccessible` in `main` (rule 6); `pauseTimers` / `resumeTimers` only in `WebViewProcessOwner` (§3.4, L1); `android.util.Log` only in the logger implementation (§5.4); no literal dependency versions in `*.gradle.kts` (versions live in `gradle/libs.versions.toml`).
2. `:feature:*` never depends on `:engine:webview`; it talks to `BrowserEngine` and renders the engine through the `EngineSurface` interface from `:core:ui`.
3. `:core:engine` has no Android dependency, so `TabManager`, `NavMirror`, reducers, URL validation and Back decisions are tested as JVM unit tests with `FakeEngine`.
4. No global mutable singletons for app state (the harness `AppState` pattern is replaced by the ViewModel / state owners; Lead triage `e1467ad`). Process-scoped owners are Hilt `@Singleton`s with a single, named responsibility (§3.4).
5. **No main-thread disk I/O.** In `debug`, StrictMode **thread policy** `detectAll()` (at minimum disk reads, disk writes, network and custom slow calls) and **VM policy** `detectLeakedClosableObjects`, `detectActivityLeaks`, `detectLeakedRegistrationObjects`, all with `penaltyLog` (P-3; the harness detected only writes and missed every read). Instrumented CI runs **fail** on StrictMode violations that come from the app package. WebView calls are made on the UI thread [AD1].
6. No hidden/reflection APIs (Lead triage). Feature checks use `WebViewFeature.isFeatureSupported` (NFR-12).
7. No new major dependency without Lead/founder approval (AGENTS.md). The stack below is the approved set. **Approved build-only / CI-only tools (2026-12-05):** detekt (Apache-2.0, Gradle plugin) with ktlint (MIT) through detekt `formatting` — one plugin, not both (P-1); ruff (MIT) and shellcheck (GPL-3.0, used as a CI tool only, never linked or shipped) for the remaining Python and shell tooling (P-8); JaCoCo ships with Gradle and is not a new dependency (P-2). The W1.1 PR confirms the licences of the versions it pins. None of these tools ships in the APK. **Approved for W1.3 (Lead, 2026-12-07):** `androidx.datastore:datastore-preferences` (Apache-2.0, AndroidX) in `:core:data` from W1.3b; the **Figtree** typeface (SIL OFL 1.1) as a bundled font resource in `:core:ui` (no downloadable fonts, which would make a network call), with its licence shown in Settings → About.

### 3.4 Single owners

| Owner | Module | Owns (nobody else may do this) |
|---|---|---|
| **`WebViewProcessOwner`** (`@Singleton`) | `:engine:webview` | (1) **Process-level timers:** the only caller of `pauseTimers()` / `resumeTimers()` (global for all WebViews [AD1]); driven by app foreground/background (single Activity `onStart`/`onStop`, or `ProcessLifecycleOwner`; the W1.2 PR picks one and states it). (2) **Renderer recovery for every WebView instance** (FR-43): receives `onRenderProcessGone` for each affected instance [AD2], tears down, recreates through `WebViewFactory`, applies the crash-loop guard (≤2 per 60 s, window measured with `elapsedRealtime`, not the wall clock; P-11), reports counts to the diagnostics panel. (3) **WebView creation** through `WebViewFactory`, which applies §5.1 `SecurityDefaults` including the flavor's Safe Browsing value (FD-6). (4) WebView version / missing-WebView guard (NFR-12). (5) Renderer priority policy (`setRendererPriorityPolicy` [AD4]) when standby arrives (W5–7) |
| **`TabManager`** | `:core:engine` | The tab model, separate from WebViews: tab list, active tab, per-tab current URL and nav-history mirror (`NavMirror`). W1–2: one tab, in memory (X-2). W5–7: Room-backed, ≤2 live WebViews (FR-11), eviction decisions |
| **`InputController`** | `:feature:browser` | All remote key mapping (FR-05), cursor/focus mode switching (FR-02/03/04), fullscreen media keys (FR-14b), and the **Back callback stack** on `OnBackPressedDispatcher` (FD-7, §3.5). No other class registers Back callbacks or handles media keys |
| **`PageScript`** (W3–4) | `:engine:webview` | The only caller of `evaluateJavascript`. Scripts are fixed, reviewed constants; no page data, URL or user text is concatenated into a script; results are parsed as bounded JSON and ignored if invalid. Used for the FR-03 focus bounds and FR-14b media control. Never sets form-field values (FR-41: no JavaScript text injection). No `addJavascriptInterface` anywhere. Enforced by a source-policy rule |

**Configuration changes (P-4, D-09, FR-14).** The single Activity declares in `android:configChanges` that it handles at least: `keyboard`, `keyboardHidden`, `navigation`, `uiMode`, `screenSize`, `smallestScreenSize`, `screenLayout`, `density`, `fontScale`, `locale`, `layoutDirection`. The W1.1 PR states the exact list. `onConfigurationChanged` never recreates or reparents the WebView or the custom view. **One instrumented test per handled change** asserts that the WebView page and a fullscreen video are still there afterwards (user-visible: same page, video still playing). A-01 stays UNVERIFIED; these tests are emulator evidence only.

**State model:** MVI. `BrowserViewModel` exposes `StateFlow<UiState>`; `UiState` is an immutable Kotlin `data class` (no mutable collections inside). The UI sends `Intent`s; a pure reducer produces the next state; one-off effects (toasts, dialogs) go through a `Channel`/`SharedFlow`. **DI:** Hilt. **Concurrency:** Kotlin coroutines + Flow; disk and network on `Dispatchers.IO`; WebView on Main.

### 3.5 Navigation / Back model (W-8, X-4, FD-7)

**Rule:** during the live session **WebView's own back/forward list is the truth**. The app mirrors it on `doUpdateVisitedHistory` using `copyBackForwardList()` [AD2][AD1] into `NavMirror`. The app copy (memory in W1–2, Room from W5–7) is used **only to restore** after a renderer crash or process death (AU-C12). This corrects W0 lesson L5 ("nav-history in Room is the Back model").

**Back callback stack** (`OnBackPressedCallback`s, AndroidX Activity ≥1.6 is predictive-back compatible [AD8]; highest priority first; `isEnabled` derived from `UiState`): (1) fullscreen custom view → exit fullscreen; (2) dialog/menu/HUD (incl. FR-56 message) → close it; (3) `canGoBack()` → `goBack()`; (4) browser screen with no history → show Home; (5) Home → callback disabled, system finishes the Activity. No `onBackPressed` override, no `KEYCODE_BACK` handling (not dispatched on Android 16 with targetSdk 36 [AD7]).

| # | Case | User action | WebView back/forward list (truth) | App copy (restore only) | What the user sees (acceptance, W1.3) |
|---|---|---|---|---|---|
| 1 | **Back on a page** | On page B (opened from page A), presses Back | `canGoBack()` = true → `goBack()`; list index moves to A | Mirror updated from `copyBackForwardList()` after `doUpdateVisitedHistory`; never drives the navigation | Page A is shown; the address bar shows A's URL at once with a loading state until A is visible (W-7) |
| 2 | **Back at the first page** | On the first page of the session (nothing behind it), presses Back | `canGoBack()` = false → no WebView call | Unchanged | Home is shown. Back again on Home exits the app. Relaunching shows Home (W1: no session restore yet) |
| 3 | **Home → open a new site** | From Home, opens site C (typed or tile) after having browsed A → B earlier | C becomes a **new root**: the earlier A/B entries are dropped from WebView history (harness M2.5 F2 approach: a Home navigation makes a new root in both histories). Mechanism (W1.3a, emulator evidence): `LoadUrl(newRoot = true)` arms the reset; the first non-reload main-frame `doUpdateVisitedHistory` after it calls `clearHistory()`; a main-frame error disarms it. Two earlier timings (`onPageCommitVisible`, and the first history update after `onPageStarted`) failed on the API 36 emulator | Reset to [C] | C is shown with C's URL at once and no stale page (W-7). Back on C shows **Home**, never A or B |
| 4 | **Restore after a renderer crash** | The renderer dies (W1: `chrome://crash` in a debug build) while on page B | The dead WebView and its list are gone; a new WebView is created by `WebViewProcessOwner` | **Used:** W1–2 reloads the last URL (B) from the in-memory copy (X-2). W5–7: back/forward restored per the FR-13 design note (by W5) | B reloads by itself and the app stays open; the diagnostics panel shows "Renderer crashes recovered: 1". **W1–2 limit (stated):** B is now the first page, so Back goes to Home (case 2). From W5–7, Back returns to A |

Process death (W5–7) follows case 4 with the Room copy.

**Back landing guard (I-1, W1.3a; Lead decisions in PR #69).** Some sites send the user forward again when Back lands on them (an automatic `href` navigation to the URL just left). Rules:
- Back arms the URL being left. While armed, the engine **cancels** only a main-frame request to that URL whose `hasGesture` is `false`. It never cancels a request with `hasGesture = true`, and it never issues an extra `goBack()`.
- Any user input (key, touch, generic motion, visible IME), `LoadUrl`, `Reload`, a later commit of a different URL, host teardown and renderer replacement disarm it. A new Back re-arms it. There are no timers.
- It is disabled only while touch exploration is enabled; other accessibility services do not disable it. It is enabled in release builds.
- Limits: POST navigations are out of scope (WebView does not call `shouldOverrideUrlLoading` for POST), and so are touch-exploration sessions.
- Observation (WebView 143, API 36 emulator): after a new root with a `pushState` during load (no user activation) and one from a timer, the history had **2 or 3 entries** across runs (W1.3a/W1.3b emulator evidence), so the number is not deterministic. The invariants held in every run: the root is first, the timer entry is present, and Back reaches Home in one press. Tests assert these invariants, not the entry count.

### 3.6 Build configuration (X-5, FD-5, FD-9, FD-10)

| Item | Value |
|---|---|
| SDK levels | minSdk 26 · targetSdk 36 · compileSdk 37 (FD-5) |
| `applicationId` | `dev.tvbrowse.browser` — **placeholder** until the final name/ID decision ≤W15 (FD-9). Any flavor suffix is decided together with the final ID |
| Flavors (from W1.1) | `gms` and `nogms` (dimension `distribution`). Differences in v1: Safe Browsing value (FD-6), Play-Services-only features (FR-36 v1.1, FR-40 v2), crash reporting (NFR-05) |
| Build types (from W1.1) | `debug` (diagnostics panel, debug-only test hooks, StrictMode, `chrome://` test URLs allowed); **`releaseLike`** (R8 minify + resource shrink, `debuggable=false`, no diagnostics panel, no test hooks, signed with the committed debug keystore so a new build **installs over the previous one without uninstall**); `release` (Play App Signing; upload key held by the founder with 2 backups, never in the repo; FD-10) |
| Signing | Committed, non-secret debug keystore for `debug` and `releaseLike` (FD-10). No secret in the repo |
| CI checks from W1.1 — **fast job, every push** (FD-13) | Gradle caching on. Build both flavors (`debug` and `releaseLike`) **once per commit and variant** and **upload the APKs** as artifacts (the founder installs from GitHub). Unit tests. Source checks of §3.3 rule 1 including the P-9 list. Permission allow-list check on the merged manifest (NFR-10). Pseudolocale / hardcoded-text check (FR-53). **Static analysis (P-1):** detekt with a committed config, ktlint through detekt `formatting`, Android Lint with `warningsAsErrors`, Kotlin `allWarningsAsErrors`. **Coverage gate (P-2):** `:core:*` line ≥ 80 %, branch ≥ 70 %, no drop of more than 1 point per PR (Gradle's built-in JaCoCo). **Python/shell tooling (P-8):** `ruff` with a committed config and `shellcheck` at default severity, for the remaining scripts only (for example `tools/repo/`). **No-debug-code check (P-10):** the `releaseLike` APK contains no debug hook or test fixture classes (harness pattern: the `DEBUG_P1_CLOCK` absence check). No double build of the same variant and no `BUILD_TIME`-style cache busting (Lead triage `e1467ad`) |
| CI checks — **emulator job, milestone acceptance and on Lead request only** (FD-13) | Runs only on a manual workflow run or when the PR has the label **`run-emulator`**; **not on every push or PR**. Downloads the fast job's artifact (no rebuild) and runs the instrumented tests (§7.1) on the **API 36** emulator; at milestone acceptance also on **API 26** (§7.2). Includes the P-4 configuration-change tests, the §5.1 readback tests and the P-3 StrictMode check. Infra failures are BLOCKED, not FAIL (§7.3) |
| Workflow hardening (P-5) | Top-level `permissions: contents: read`; a `concurrency` group with `cancel-in-progress` for PRs; `timeout-minutes` on every job; third-party actions pinned to full commit SHAs; build once and reuse the artifact; every emulator suite and job timeout classified BLOCKED vs FAIL (§7.3) |
| Build reproducibility (P-12) | The Gradle wrapper is pinned with `distributionSha256Sum` from W1.1. Whether to adopt Gradle dependency verification (`gradle/verification-metadata.xml`) is open: §9.1 |
| README | Real root `README.md` from W1.1: build, flavors, install over previous build, where evidence goes |

**Stack:** Kotlin · Coroutines/Flow · Compose for TV (tv-material) · single Activity · MVI · Hilt · `androidx.webkit` · Room/DataStore (W5–7) · OkHttp (only when a P1 network feature needs it) · Media3 (bundled) · `WebViewAssetLoader` · ACRA (`nogms`, opt-in, self-hosted). Version reference verified in the harness (2026-11-28): AGP 9.5.1, Gradle 9.6.0, Kotlin 2.4.21, androidx.webkit 1.18.0, tv-material 1.1.0, Compose BOM 2026.08.00+, activity 1.13. The W1.1 PR pins the exact versions. AOSP `Controller` / `TabControl` / `PieMenu` are not copied; **TV Bro = study reference + competitor** (no code copying).

### 3.7 Decisions

| # | Decision | Reason / revisit |
|---|---|---|
| D-01 | v1 = System WebView. Android does not let an app ship its own *system WebView provider* — **but an app may bundle its own engine (GeckoView)** (TV Bro / TV Akhi) | P2 gate: uBlock-grade demand, or ≥3 top sites break (unchanged) |
| D-02 | Engine abstraction is mandatory (`BrowserEngine`, §3.2) | D-01 P2 path (unchanged) |
| D-03 | Permissive-only curated hosts subset first; EasyList/Rust only if a benchmark/p95 bottleneck appears | A-17 licence result; re-check before v2 Pro |
| D-04 | No backend/account/telemetry/IAP in v1 | v2 separate decision (unchanged) |
| D-05 (revised) | **No media PiP on TV** (policy-D3 D-06 TV-IE, D-07). State restore (FR-13) + renderer recovery (FR-43) are the real durability fix | P-C1 |
| D-06 | No Pie Menu; HUD + long-press | — (unchanged) |
| D-07 | No DRM bypass / Netflix-in-WebView / **Google-OAuth UA bypass** / YouTube ad-blocking | Policy [S3][S16][S17] (unchanged) |
| D-08 (revised) | `nogms` from day one; **Google TV + AOSP primary. Fire OS: sideload-only in v1, no Amazon Appstore case; Vega not supported** (FD-2) | Revisit after v1 |
| D-09 | `configChanges` lock as a workaround; durability from FR-13 + FR-43. Kept **defensive** because A-01 is UNVERIFIED (W-2) | Logged physical P1 before the closed test |
| **D-10 (revised)** | **Media3 bundled in both flavors.** DFM/SplitCompat/two packaging paths save only 2–4 MB for much more complexity [S28] | — (unchanged) |
| D-11 (revised) | **minSdk 26, targetSdk 36, compileSdk 37 (FD-5).** minSdk 26 because `onRenderProcessGone`, `setSafeBrowsingEnabled` and renderer priority are API 26+. TV Bro v3.1.1: minSdk 24 (GeckoView build 26), targetSdk 37 (`docs/research/A30-teardown.md` T1/T2). This replaces the v1.2 claim "TV Bro minAPI 26" (AU-C22) | FD-5 |
| **D-12** | Google sign-in unsupported + honest message, for **every** `accounts.google.com` sign-in (FD-8); UA for layout only | [S16][S17][S18], policy-D3 D-01/D-02 |
| **D-13 (decided)** | **Safe Browsing ON in `gms` (disclosed), OFF in `nogms`, `MetricsOptOut=true` in both; per-WebView setting from `WebViewFactory`** (FD-6). (v1.2 cross-references to "D-6" mean this decision, AU-C36) | FD-6 |
| **D-14 (new)** | Back only through `OnBackPressedDispatcher`; no opt-out from predictive back (FD-7) | [AD7][AD8] |
| **D-15 (new)** | One process-level WebView lifecycle owner (`WebViewProcessOwner`) for timers, creation and renderer recovery (W-4, L1) | [AD1][AD2] |
| **D-16 (new)** | WebView history = live truth; app copy = restore only (W-8) | §3.5 |
| **D-17 (new)** | W1–2 = 1 live WebView + in-memory tab model; persistence and standby in W5–7 (X-2) | §1.2 |

---

## 4. Permissions allow-list (canonical, split v1 / v1.1)

NFR-10: CI compares the **merged** manifest (all flavors and build types) with these tables. Anything not listed blocks the merge. A permission enters the manifest only in the PR of the feature that needs it.

### 4.1 v1 manifest (W1–W16)

| Permission / declaration | Purpose | Notes |
|---|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Pages; offline/network state UI | From W1.1 |
| `CAMERA` | FR-48 `onPermissionRequest` video capture | **`<uses-feature android:name="android.hardware.camera" android:required="false"/>` is mandatory**, otherwise Play filters out TV devices |
| `RECORD_AUDIO` | FR-48 audio capture | `uses-feature microphone required=false`. Not needed for `RecognizerIntent` (FR-36, v1.1) |
| `<uses-feature android:name="android.hardware.touchscreen" android:required="false"/>`, leanback launcher, 320×180 opaque banner | TV form factor | [S4][S5][S6] |
| `RUN_USER_INITIATED_JOBS` | **FR-31 UIDT on API 34+** | Required for UIDT [AD9]; a normal permission (policy-D3 C-7). W13–14 (AU-C05) |
| `FOREGROUND_SERVICE` | Base for the FR-31 fallback FGS | W13–14 |
| `FOREGROUND_SERVICE_DATA_SYNC` | **FR-31 fallback on API 26–33** (WorkManager long-running work / `dataSync` FGS) | Play Console FGS declaration + demo video required (it depends on targetSdk, not on the device) [S3b]. `onTimeout()` handled defensively [S26][S27]. W13–14 |
| `POST_NOTIFICATIONS` (API 33+) | The notification that UIDT requires [AD9]; download progress | TV has practically no shade → progress is **in-app** (FR-31). W13–14 |

Library-added permissions count: if a library (e.g. WorkManager) merges a permission that is not in this table (for example `WAKE_LOCK` or `RECEIVE_BOOT_COMPLETED`; which ones exactly is UNVERIFIED here), the FR-31 PR either removes it with `tools:node="remove"` after checking the library still works, or asks the Lead to add it to this table. It is never merged silently.

### 4.2 v1.1 additions (NOT in the v1 manifest)

| Permission | Purpose | Notes |
|---|---|---|
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | **FR-16 background audio only** (no PiP on TV) | FD-4, P-C7. Play FGS declaration + video showing audio playback, Home, the Now Playing card, and video pausing on leave; no PiP step (policy-D3 P10 script, QA-owned) |

### 4.3 Never declare

- `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO` — file upload uses SAF `ACTION_OPEN_DOCUMENT`, which needs no permission; Play's photo/video policy asks for a declaration [S30].
- `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` — geolocation unsupported in v1 (FR-48). If added in a later version: both permissions + runtime prompt, and a separate FGS location type if ever needed.
- `GET_ACCOUNTS` / `USE_CREDENTIALS` / `MANAGE_ACCOUNTS`, contacts/profile, NFC, `WRITE_SETTINGS`, sync settings, wallpaper, launcher shortcut, `com.android.browser.permission.*`, `WRITE_EXTERNAL_STORAGE`, `ACCESS_WIFI_STATE`, `WAKE_LOCK` (`FLAG_KEEP_SCREEN_ON` is enough), `REQUEST_INSTALL_PACKAGES` on `gms`.
- **`FOREGROUND_SERVICE_SPECIAL_USE` or any FGS for FR-39** — the phone-remote server is bound only to the foreground Activity.

**Play Console:** the FGS declaration form (description + user impact + **video**) for `dataSync` is prepared in W13–14 and tied to **FR-31** only (AU-C18) [S3b]. The `mediaPlayback` declaration belongs to v1.1.

---

## 5. Security / privacy baseline

HTTPS-first + "Not secure" indicator · JS bridge only for our own origin + `WebMessageListener` allow-list (the conflict with page→app events is open: §9 AU-C25, W3); no `addJavascriptInterface` on untrusted content (Play Device and Network Abuse policy, policy-D3 D-14) · third-party cookies off · `WebViewAssetLoader` for local content · `intent://` / `market://` and other non-web schemes need a user confirmation; parsed intents get `setComponent(null)` / `setSelector(null)` and the `BROWSABLE` category · filename sanitising, no APK auto-open · `allowBackup=false` · `debuggable=false` in `releaseLike` and `release` · signing per FD-10 (Play App Signing; committed non-secret debug keystore for debug/releaseLike).

**Cleartext (P-6).** An explicit `res/xml/network_security_config.xml` with `<base-config cleartextTrafficPermitted="true">`, so `http://` sites still open and show the "Not secure" indicator. Without it, cleartext is disabled by default for apps targeting API 28+ [AD12]. The app's own code makes no network calls (NFR-11), so this setting exists only for page loads. Whether WebView applies the app's cleartext setting on every API level from 26 is **UNVERIFIED** and is checked in W1.2 (§5.1 row + readback test).

**Exported components and intents (P-10).** Exported components never forward extras blindly and never execute test hooks. External intents (`VIEW` links, launcher, later FR-51) are parsed into an allow-listed model (scheme, URL, a fixed set of actions) before anything acts on them. Debug hooks and test fixtures exist only in `debug` / test source sets; the §3.6 CI check proves they are absent from `releaseLike`.

### 5.1 Security defaults table (X-3) — applied in W1.2 by `WebViewFactory`

| Setting | v1.3 value | Platform default (for reference) | Source |
|---|---|---|---|
| `javaScriptEnabled` | `true` (a browser needs it) | `false` | [AD3] |
| `allowFileAccess` | `false` (set explicitly) | `false` when targeting API 30+ | [AD3]; Lead triage row 6 |
| `allowContentAccess` | `false` | `true` | [AD3]; Lead triage row 6 |
| `allowFileAccessFromFileURLs`, `allowUniversalAccessFromFileURLs` | `false` | `false` (deprecated in API 30) | [AD3] |
| `mixedContentMode` | `MIXED_CONTENT_NEVER_ALLOW` | `NEVER_ALLOW` for apps targeting API 21+ | [AD3] |
| `geolocationEnabled` | `true`, so that WebView calls `onGeolocationPermissionsShowPrompt` and the app can show the FR-48 message (with `false`, WebView never calls it and the page gets no app-visible signal). The callback **always** answers `invoke(origin, false, false)` (deny, never retain); no `ACCESS_*_LOCATION` permission is declared; the page receives `PERMISSION_DENIED`. The message shows at most once per load per origin, and callbacks from a WebView that is not the live one are ignored. Lead decision, PR #69 comment 7530070668; real secure-context request verified on the API 36 emulator in W1.3a | `true` | [AD3] |
| `javaScriptCanOpenWindowsAutomatically` | `false` | `false` | [AD3] |
| `supportMultipleWindows` | `false` until FR-45 (W8–9). Where `target=_blank` then lands is UNVERIFIED and checked in W1.3 | `false` | [AD3] |
| `mediaPlaybackRequiresUserGesture` | `true` | `true` | [AD3] |
| Safe Browsing (`setSafeBrowsingEnabled`, guarded by `WebViewFeature.SAFE_BROWSING_ENABLE`) | **`gms`: `true` · `nogms`: `false`** (FD-6), set per WebView. These are the defaults; from W1.3b a `gms` user can turn it off in Settings (PRD §5.3), and `nogms` shows "not available on this device type" | Enabled by default | [AD3][AD4] |
| `android.webkit.WebView.MetricsOptOut` (manifest meta-data) | `true` in both flavors (FD-6) | Not opted out | [AD4] |
| Third-party cookies (`CookieManager.setAcceptThirdPartyCookies(view, false)`) | `false`, set explicitly | Platform default not checked in this edition (UNVERIFIED) | — |
| `onReceivedSslError` | Always `handler.cancel()`; show our error page; **no "proceed" option, no prompt** | Default cancels | [AD2] ("should always call cancel() and never proceed", "do not prompt the user") |
| `onRenderProcessGone` | Always handled by `WebViewProcessOwner`, returns `true` (FR-43) | App crashes/killed if not handled | [AD2] |
| Address bar | Only `http`/`https` (bare words → search). `file://`, `content://`, `javascript:`, `data:`, `intent:` are refused with a message. `chrome://crash` (and other `chrome://` test URLs) **only in `debug`** for the W1.2 crash test | — | X-3 |
| Page-initiated non-web schemes (`intent://`, `market://`, …) via `shouldOverrideUrlLoading` | Confirmation dialog before leaving the app; never auto-launch | — | X-3 |
| `setWebContentsDebuggingEnabled` | `true` only in `debug` | `false` | — |
| Cleartext (`network_security_config.xml`, `base-config cleartextTrafficPermitted`) (P-6) | `true`, so `http://` pages load with the "Not secure" indicator | `false` for apps targeting API 28+ | [AD12]. WebView honouring it on API 26–36: UNVERIFIED, checked in W1.2 |

**Enforcing test (X-3):** the table is code, not prose — `SecurityDefaults` is a pure-Kotlin data object per flavor. **`SecurityDefaultsTest` (JVM unit test, W1.2)** asserts every row above for `gms` and for `nogms` and fails on any change that is not also made in this table. An **instrumented companion test** (API 36 emulator, §7.2) creates a WebView through `WebViewFactory` and reads the values back from the real `WebSettings` getters, so the applier cannot drift from the table. For the cleartext row (P-6) it reads `NetworkSecurityPolicy.isCleartextTrafficPermitted()` and checks that an `http://` test page loads and shows the "Not secure" indicator. Both tests are required for W1.2.

### 5.2 Safe Browsing (FD-6, D-13)

`gms`: ON, per WebView, from `WebViewFactory`. The GMS-based implementation needs up-to-date Play Services; from M126 it makes real-time server checks [S31]. This is disclosed in the privacy notice and in Settings, and NFR-11 lists it as a WebView/OS call, not an app call. `nogms`: OFF; Settings shows "not available on this device type"; HTTPS-first and the SSL error page remain. `MetricsOptOut=true` in both flavors. A-18 (actual Safe Browsing traffic) is NOT TESTED; P5 (§7.4) records it.

### 5.3 Google sign-in (P-C8, FD-8)

Google's OAuth 2.0 Policies, "Use secure browsers" (verbatim, policy-D3 D-02): *"A developer must not direct a Google OAuth 2.0 authorization request to an embedded user-agent under the developer's control."* Embedded WebViews are blocked with `disallowed_useragent` [S16][S17][S18]. **No UA trick** — FR-56 shows the honest message for every `accounts.google.com` sign-in. The default desktop UA (FR-33, W5–7) is for layout only. The OAuth **device flow** (TV and limited-input devices, policy-D3 D-05) is only for **our own client** if we ever call Google APIs; it is not a workaround for websites.

### 5.4 Data and distribution

All data on device. No first-run network call, device ID or analytics by default (NFR-11). Crash reporting: Play vitals (`gms`) + ACRA (`nogms`, opt-in, self-hosted); Crashlytics only as a `gms` opt-in. **Release logging (P-7):** no URLs, page titles, search terms or identifiers in `releaseLike` / `release` logs or crash reports; logcat in those builds is limited to warnings and errors; the debug JSONL export (§7.5) is the only log that may carry URLs. All logging goes through one logger implementation (§3.3 rule 1). **Closed source, private repo, no F-Droid in v1** (FD-11); this is revisited before the repo is made public.

---

## 6. Traceability (complaint → FR)

| Complaints | FR |
|---|---|
| #1 | FR-14, FR-14b, A-01 |
| #2/#16/#26 | FR-41 (P0), FR-39 (P1 parity), FR-40 (P2), FR-08 |
| #3/#10/#22 | FR-33 (P0 layout-only, W5–7), **FR-56 (OAuth policy)**, A-07 |
| #4/#7/#18/#20/#23 | FR-11…15, FR-43, NFR-01/05/06 |
| #5 | FR-30 |
| #6 | FR-06/07/15 |
| #8/#13/#21/#24 | FR-14b, FR-22…28, A-03 (complaint #21 is only partly addressed in v1; the full fix is FR-25 in v1.1) |
| #9/#17/#28 | FR-17/19/21/44/**45**/55, A-05 |
| #11 | FR-31/31b/32, A-09, A-21 |
| #12 | FR-27 |
| #14 | FR-04 |
| #15 | FR-02/10/46, FR-14b |
| #19 | FR-38 |
| #25 | `PRD` §5.2, A-20/A-25, FD-2 |
| #27 | FR-34/39/41 |
| Review §2/§3 | FR-41b, FR-43, FR-13, FR-17 licence, FR-45, FR-47…54, FR-56, §4 |
| W0 lessons L1–L10 | FR-12 (L1), FR-14b (L2), FR-03 (L3), FR-07/08 (L4), §3.5 (L5 corrected), W-9 rule (L6), §7 (L7, L8, L10), §3 (L9) |

---

## 7. Test strategy (X-6, X-7, X-8)

### 7.1 Layers

| Layer | Tool | What it covers | Evidence class |
|---|---|---|---|
| JVM unit | JUnit + coroutines test, `FakeEngine` (testFixtures) | Reducers / `UiState`, `TabManager`, `NavMirror`, Back decision logic, URL validation, FR-56 URL matcher, `SecurityDefaultsTest` | static |
| Instrumented UI | **Kotlin** Compose UI test / UiAutomator, with **debug-only hooks** (e.g. read `UiState`, trigger `chrome://crash`, read diagnostics counters) | User-visible acceptance of each milestone: Home, URL entry, Back table, FR-56 dialog, renderer recovery, security defaults readback | emulator |
| Physical device | Founder on the Haier MatrixTV CE (API 34, 32-bit, 1.4 GB, WebView 158) | Milestone acceptance on a real TV; diagnostics panel photo | physical device |

**Coverage (P-2):** JaCoCo gate on `:core:*` (line ≥ 80 %, branch ≥ 70 %, no drop > 1 point per PR) in the fast job. **Tooling lint (P-8):** remaining Python/shell scripts pass `ruff` / `shellcheck` in the fast job. **No new key-counting shell scripts** (X-6). Harness scripts such as `ci-adb-guard.sh` are reference for the BLOCKED classification only. Test fixtures live only in test source sets.

### 7.2 Matrix

| Target | When | Notes |
|---|---|---|
| **Fast CI job** (no emulator) | **Every push** (FD-13) | Build both flavors, unit tests, static analysis, coverage, source/manifest checks; uploads the APKs (§3.6) |
| **API 36 emulator** (TV image where available) | **Milestone acceptance and on Lead request** (PR label `run-emulator` or a manual run) — not on every PR (FD-13) | Includes Back via `OnBackPressedDispatcher` (FD-7), the security readback tests (§5.1), the P-4 configuration-change tests and the P-3 StrictMode check |
| **API 26 emulator** | **Every milestone acceptance** (W1.1, W1.2, W1.3, W2, then each phase gate), in the same emulator job | minSdk floor (FD-5); `onRenderProcessGone` and Safe Browsing APIs start at 26 |
| Haier (physical) | Every milestone gate | Founder run; panel photo; on-device JSONL export, not live logcat (L8). Generous timeouts: page commit took 9–17 s on the TV network in W0 (L8) |
| Low-RAM box | By W5 (W-3, F-05) | NFR-12, AU-C06 device scope |

### 7.3 Result rules

- Status words: PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED (S-4). Every result names its evidence class (static / emulator / physical device).
- **Infra loss = BLOCKED, not FAIL** (X-6, L7): emulator boot failure, `adb` loss or runner timeout is classified BLOCKED with the reason. Every emulator suite and every job timeout goes through this classification (P-5). No blind re-runs; one deliberate re-run after the cause is stated.
- A test that checks plumbing only can never PASS a user-visible acceptance (W-9).
- Evidence files follow the repo convention (evidence root `reports/W0/logs/` for W0; the W1.1 README states the W1 location).

### 7.4 P5 — zero app network calls (X-8, NFR-11)

- **CI emulator (gms and nogms):** start the emulator with `-http-proxy` (routes all TCP connections through the proxy) **and** `-tcpdump` (captures all packets, including non-TCP traffic such as DNS) [AD11]. Fresh install → first launch → Home → 60 s idle. The capturing proxy tool is chosen in the PR (CI tooling only, not an app dependency). Because some WebView traffic may not be plain TCP via the proxy (e.g. QUIC — UNVERIFIED), the packet capture is the completeness check.
- **Classify every connection:** (a) app code → must be **0**; (b) WebView/OS (Safe Browsing in `gms`, WebView/Play Services updates, OS connectivity checks) → listed and disclosed. The first list of (b) destinations is reviewed by the Lead and kept as the expected set; any new destination fails the check until it is classified.
- **Haier:** airplane-mode first launch only: the Welcome screen renders with no error, then Home with the search box.
- First required at the **W2 gate** (W1_START_PLAN).

### 7.5 Debug diagnostics panel (X-7)

Debug builds only (absent from `releaseLike` and `release`). An on-screen panel the founder can open with the remote, showing for example: `Build abc1234 · Renderer crashes recovered: 1 · App restarts: 0 · WebView 158`. Fields: build git SHA, WebView package version, renderer crashes recovered (from `WebViewProcessOwner`), app restarts (process starts), current flavor. **A photo of the panel is founder gate evidence.** A **JSONL export** of the same counters and key events (the only log that may carry URLs, P-7) is written on device and pulled for the report (L8, L10: the app's own debug logging replaces the harness P1 recorder).

### 7.6 W1 milestone acceptance (from `reports/W1/W1_START_PLAN.md` v2)

| Milestone | User-visible acceptance | Evidence |
|---|---|---|
| W1.1 skeleton | The APK **installs over the previous build without uninstall** and opens an empty Home. CI green: the fast job on every push, and the emulator job once for milestone acceptance (API 36 + API 26; FD-13, §3.6). 5× cold start recorded on the **release-like** build (NFR-03) | CI run + emulator + Haier |
| FD-12 | Human expert review of §3 + the W1.1 PR, before W1.2 merges | Review note |
| W1.2 engine | `chrome://crash` typed in the URL bar (debug build) → **the page reloads and the app stays alive** (FR-43 W1–2), on emulator + Haier, with panel photo. Back-exit → relaunch → **YouTube still plays** (FR-12, L1 regression). `SecurityDefaultsTest` + readback PASS | Emulator + Haier + panel photo |
| W1.3a navigation shell | A site opens in **≤3 interactions**, with no stale page or URL (FR-07/08). The **4 Back cases** behave as §3.5. The **Google sign-in page shows the FR-56 message**. Error screens and the non-web-scheme dialog work with the D-pad | API 36 emulator + Haier |
| W1.3b first run and settings | First launch shows the Welcome screen with no engine preselected and suggestions ON (FD-15/16); bare words search with the chosen engine; Settings changes the choices. **P5 on the CI emulator: first launch makes 0 app calls** (S-3) | API 36 emulator + Haier |
| W2 gate | Lead review + founder checklist + panel photo. P4 on the Haier. **P5** on the CI emulator behind a proxy + airplane-mode first launch on the Haier (§7.4) | All three classes |

---

## 8. Release-path notes (Tech view; schedule is PRD-owned)

- Personal Play account (FD-1): 12 testers × 14-day closed test, then production-access review. The schedule buffer (P-C11) is in PRD §8.
- Before the closed test: logged physical P1 on the real app (W-2); P1 split per §9 AU-C29.
- ≤W15: final name and `applicationId` (FD-9); upload key created with 2 backups (FD-10).
- Every store listing change: policy-D3 §2 word-list gate (FR-55, P-C6).

---

## 9. Open items with deadline

These are recorded, not solved (change list §F). Only AU-C27 is decided in this edition.

### 9.1 From the change list

| ID | Open question | Decide by | Owner | Where it bites in this spec |
|---|---|---|---|---|
| AU-C06 | Single-process WebView on 32-bit low-RAM Android 8.1–10 (AOSP `SystemImpl`, Lead VERIFIED-DOC in `PROJECT_AUDIT.md` C-06): a renderer crash there takes the app down, so FR-43 / NFR-06 "0 app exits" cannot hold. State the device scope | W5 (with F-05) | Tech + founder | FR-43, NFR-06 |
| AU-C07 | Popups (`onCreateWindow`) need a new WebView [AD10]; the ceiling is 2. Transient 3rd instance, or block | W8 | Tech | FR-11, FR-45 |
| AU-C15 | Standby meaning (blank prewarm vs MRU live page), F-26, A-16 (standby latency vs LMK; A-16 gate = W5 per AU-C24) | W5 | Tech | FR-11, §3.4 |
| AU-C16 / C-17 / C-38 | One memory metric (host + renderer by PID, PMF) and device qualifier; align NFR-01 with Play TV-ME (≤280 MB on 1 GB). "0 kills" = "0 app-process exits" (definition already applied in NFR-06) | W5 | Tech + QA | NFR-01, NFR-06, FR-11 |
| AU-C25 | JS-bridge rule (own origin only) vs features that need page→app events (focus ring FR-03, gesture timing FR-45) | W3 | Tech | §5, FR-03, FR-45 |
| **AU-C27** | FR-33 desktop-UA phase (v1.2: W2 + W6 vs roadmap W5–7) | **DECIDED in v1.3: W5–7; superseded by FD-19 (2026-12-09):** defaults in W3–4, per-site profiles in W5–7, with the FR-56 re-test on every default-UA change (X-10) | Tech | FR-33, FR-56 |
| AU-C22 / A-30 | TV Bro facts outdated (minAPI, companion, DoH/PIN version, `onRenderProcessGone`) | **Resolved by A-30** (see `docs/research/A30-teardown.md` §2) | Research | D-11, FR-39 |
| Differentiation focus (A-30 §3) | Desk count from A-30 §3: fewer than 3 differentiators are verified as different on public evidence. Clearly different: #4 zero telemetry + minimal permissions in writing (vs TV Bro) and the FR-39 LAN-only live remote (P1). Conditional / UNVERIFIED: #1 measured cursor, #2 measured RAM budget with tabs, #6 `nogms` on both stores. Already done by TV Bro / mrowser: #3 native HLS player, #5 per-site profiles + honest ad-block copy. Which differentiators v1 focuses on. Does not reopen D-1 | W3 | Founder | §6 traceability, FR-02/03, NFR-01, FR-39 |
| AU-C23 | "Play allows ad-block browsers" rests on a 2016 source. Replace with current policy text or mark UNVERIFIED (PRD claim; no TECH_SPEC text depends on it) | W8 | Research | PRD only |
| AU-C24 | A-16 → W5 (FR-11), A-33 → W3–4 (FR-41 baseline). Phases assigned in FR-11 / FR-41 | Assigned now | Product | FR-11, FR-41 |
| AU-C29 | P1 conflates the BrowseHere reproduction with our FR-14 pass; split P1 and define "video drop" | Before the closed test | QA | FR-14 |
| AU-C30 | Combined FR-19 / FR-45 popunder-redirect test page | W8 | QA | FR-19, FR-45 |
| AU-C34 / C-35 / C-36 / C-37 / C-42 | Doc hygiene. TECH_SPEC parts applied now: FR-55 phase aligned to roadmap (C-35), Safe Browsing reference = D-13 (C-36), FR-42 "reserved" (C-37). PRD Tabs row count (C-34) and P10 row (C-42) belong to Product / QA | NOW | Product / Tech / QA | FR-55, D-13, FR-42 |
| AU-C31 / C-32 | Reference docs "non-authoritative" banner (now); glossary for `E Q…` / `C#…` source tags (W3) | NOW / W3 | Product | §1 Source column |
| AU-C02 / C-03 / C-04 / C-28 | D-1 wedge, thresholds, W0-4, waitlist. **Parked with D-1 (DEFERRED)**; reopened by the D-1 triggers (S-1) | D-1 re-entry | Founder | — |
| AU-C11 | D-2 protocols for A-03/A-12/A-13/A-23. Closed by the W0 closure; their checks moved into W1 milestone acceptance (X-2 → FR-43, X-4 → §3.5, W-3 → NFR-12) | Closed | — | §7.6 |
| AU-C01 | "Approved vs open": solved by F-02 — this file is binding after D-4, and open items are listed only here | Closed by this edition (after D-4) | — | Header |
| FR-21 target | ≥70 % Turtlecute target and the empty-200 validity question (W-1) | W8 | Tech + founder | FR-21 |
| P-12 dependency verification | Adopt Gradle dependency verification (`gradle/verification-metadata.xml`) or not (the wrapper checksum is already decided) | Proposed: W1.1 PR review (Lead to confirm) | Tech + Lead | §3.6 |
| FR-13 design note | Restore mechanism for back/forward after crash / process death (snapshot vs URL replay) | W5 | Tech | FR-13, §3.5 case 4 |

### 9.2 Raised by this edition (Lead to confirm)

These follow from applying X-2 / W-5 literally and are flagged rather than decided silently.

| ID | Issue | Proposal in this file |
|---|---|---|
| T-1 | v1.2 FR-08 (W1–2) used Room FTS suggestions, but X-2 moves Room to W5–7 (AU-C14) | FR-08 entry + requested-URL display in W1–2; suggestions with FR-29 in W5–7. **Applied 2026-12-07:** FD-15 (engine chosen on first launch, no preselection) and FD-16 (suggestions preference ON and disclosed; no request before first run completes) are in W1.3b; the preference is stored with DataStore in `:core:data` |
| T-2 | FR-37 "Add site" tiles and FR-48 "persisted" per-site decisions need storage before `:core:data` exists | W1–2: Home with search box only; permission decisions last for the session. Persistence in W5–7. **Note 2026-12-07:** `:core:data` now starts in W1.3b for preferences only; tiles and permission persistence still arrive in W5–7 |
| T-3 | FR-14b (W3–4) needs fullscreen enter/exit, which v1.2 placed in FR-22 (W10–12) | Basic paired `onShowCustomView`/`onHideCustomView` moves to W3–4; the rest of FR-22 stays W10–12 |
| T-4 | P-C1 makes "video pauses when the user leaves the app" a must, but FR-16 is v1.1; TV quality review applies to v1 | The pause-on-leave rule is a v1 acceptance in FR-12; mechanism UNVERIFIED until the device test |
| T-5 | `chrome://crash` in the W1.2 acceptance vs strict URL validation (X-3) | `chrome://` test URLs accepted only in `debug` builds |

---

## 10. Sources

### 10.1 Android / Chromium (official; cited as [ADn])

| ID | Page | Used for |
|---|---|---|
| [AD1] | https://developer.android.com/reference/android/webkit/WebView | `pauseTimers()`/`resumeTimers()` are global for all WebViews; `onPause()` does not pause JavaScript; calls on the UI thread; `copyBackForwardList()` |
| [AD2] | https://developer.android.com/reference/android/webkit/WebViewClient | `onRenderProcessGone` (renderer may be shared; called per affected WebView; return `true` or the app crashes/is killed; `chrome://crash`); `shouldOverrideUrlLoading` (not called for app `loadUrl()`, called for page/user/redirect navigations); `onReceivedSslError` (always cancel, never prompt); `doUpdateVisitedHistory`; `onPageCommitVisible` |
| [AD3] | https://developer.android.com/reference/android/webkit/WebSettings | Defaults: JS off, file access off for API 30+ targets, content access on, mixed content never-allow for API 21+ targets, geolocation on, JS window-open off, media gesture required; `setSafeBrowsingEnabled` |
| [AD4] | https://developer.android.com/develop/ui/views/layout/webapps/managing-webview | Safe Browsing on by default, per-WebView or manifest control; `MetricsOptOut` meta-data; renderer crash handling; `setRendererPriorityPolicy` |
| [AD5] | https://developer.android.com/develop/ui/views/layout/webapps/manage-state | 1 MB saved-state budget shared by all WebViews; `WebViewCompat.saveState(maxSizeBytes)` |
| [AD6] | https://developer.android.com/develop/ui/views/layout/webapps/manage-webview-memory | Memory mostly native in the renderer process; measure by renderer PID; teardown order |
| [AD7] | https://developer.android.com/about/versions/16/behavior-changes-16 | targetSdk 36 on Android 16: predictive back default, `onBackPressed` not called, `KEYCODE_BACK` not dispatched; opt-out attribute (not used, FD-7) |
| [AD8] | https://developer.android.com/guide/navigation/custom-back/predictive-back-gesture | Backward-compatible `OnBackPressedCallback` (AndroidX Activity 1.6.0+); callback enabled state derived from UI state |
| [AD9] | https://developer.android.com/develop/background-work/background-tasks/uidt | UIDT API 34+, `RUN_USER_INITIATED_JOBS`, `setUserInitiated(true)`, notification; user stop kills the process; WorkManager/FGS below 34 |
| [AD10] | https://developer.android.com/reference/android/webkit/WebChromeClient | `onCreateWindow` (new WebView, no trustworthy opener); `onShowCustomView` paired with `onHideCustomView` |
| [AD11] | https://developer.android.com/studio/run/emulator-commandline | `-http-proxy` (all TCP through a proxy), `-tcpdump` (all packets) |
| [AD12] | https://developer.android.com/privacy-and-security/security-config | Cleartext disabled by default for apps targeting API 28+; opt-in with `cleartextTrafficPermitted="true"` in `base-config` (P-6) |
| Chromium `FullScreenView` | Cited in `prototype/w0-harness/README.md` (`android_webview/.../FullScreenView.java`) | FR-14b focus/key forwarding |

### 10.2 Policy and store (P-C12)

Full list: `docs/research/procurement-and-sources.md` and `docs/research/policy-D3.md` §0.
[S1] Play target API · [S2] closed testing · **[S3] Play Developer Program Policy, consolidated, effective 2026-10-29: https://support.google.com/googleplay/android-developer/answer/18265346** (the old `answer/17517561` link redirects here); IP policy section: https://support.google.com/googleplay/android-developer/answer/9888072 · [S3a] Android vitals · [S3b] FGS declaration · [S4–S6] TV form factor + quality + assets · [S16–S18] Google Identity embedded-WebView policy · [S21] StevenBlack README · [S22] AdGuard (YouTube ads) · [S23] `WebViewClient.onRenderProcessGone` · [S24][S25] ServiceWorkerController/Compat · [S26][S27] FGS changes/timeouts, user-initiated data transfer · [S28] Play Feature Delivery (why it is avoided) · [S29] TV Bro GitHub (current facts: `docs/research/A30-teardown.md`, v3.1.1) · [S30] Play photo/video permissions · [S31] Chromium Safe Browsing README · **Amazon device filtering (moved): https://developer.amazon.com/docs/app-submission/device-filtering-and-compatibility** · policy-D3 D-01…D-15 (OAuth, TV quality TV-WB/TV-NP/TV-IE/TV-ME/TV-G6, multitasking, memory, Play metadata/IP/device abuse).

### 10.3 Repo inputs

`reports/W1/V1_3_CHANGE_LIST.md` · `reports/W1/W1_START_PLAN.md` v2 · `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` · `reports/W0/D3_LEAD_MEMO.md` · `reports/W0/D1_DEFERRAL_RECORD.md` · `reports/expert-review/W1_PLAN_REVIEW.md` · `reports/expert-review/LEAD_TRIAGE_e1467ad.md` · `reports/project-audit/PROJECT_AUDIT.md` §4 · `reports/project-audit/FOUNDER_DECISIONS.md` · `prototype/w0-harness/README.md` (reference only) · `docs/research/A30-teardown.md` (A-30, PR #48) · `docs/technical/ENGINEERING_STANDARDS.md` §11 (P-1…P-12; PR #55) · `docs/history/CHANGELOG_v1.2.md` (v1.2 history).

---

## 11. CHANGELOG (v1.2 → v1.3, v1.3 → v1.3.1, v1.3.1 → v1.3.2, v1.3.2 → v1.3.3, and v1.3.3 → v1.3.4)

One line per change-list row. "Applied" names where; "Not applied" gives the reason.

**A. Status lines**
- S-1 — Applied: Status lines table (D-1 DEFERRED + re-entry triggers).
- S-2 — Applied: Status lines table (W0 closure, A-item statuses).
- S-3 — Applied: Status lines table (D-3 GO with changes).
- S-4 — Applied: Status lines; §7.3; no emoji status codes in this file (the v1.2 warning-sign emoji in the §4 heading is removed).
- S-5 — Applied: all `W0/...` paths replaced (`docs/validation/protocols.md`, `docs/research/procurement-and-sources.md`, `docs/validation/W0_Validation_Plan_v1.2.md`), evidence root `reports/W0/logs/`.

**B. Founder decisions**
- FD-1 — Applied as reference only (Founder decisions table, §8); the channel/roadmap text is PRD-owned.
- FD-2 — Applied: D-08 revised.
- FD-3 — Applied: FR-31.
- FD-4 — Applied: FR-16 (v1.1, not in v1), §4.1 / §4.2 split.
- FD-5 — Applied: NFR-07, D-11, §3.6.
- FD-6 — Applied: D-13, NFR-11, §5.1, §5.2, `WebViewProcessOwner` / `WebViewFactory` (§3.4).
- FD-7 — Applied: FR-05, FR-06, NFR-07, D-14, §3.5, §7.2.
- FD-8 — Applied: FR-56, D-12, §5.3.
- FD-9 — Applied: §3.6.
- FD-10 — Applied: §3.6, §5.
- FD-11 — Applied: §5.4 (F-Droid references removed).
- FD-12 — Applied: §3 note, §7.6.

**C. D-3 policy**
- P-C1 — Applied: FR-16, FR-12 (pause on leave), D-05 revised.
- P-C2 — Applied: FR-56 message and acceptance.
- P-C3 — Applied: FR-25 guardrails (a)–(e).
- P-C4 — Applied: FR-31 (files only, refuse streams, fallback API 26–33, UIDT + `RUN_USER_INITIATED_JOBS`), §4.1.
- P-C5 — Applied: FR-37.
- P-C6 — Applied: FR-55 release gate.
- P-C7 — Applied: §4.1 / §4.2 FGS rows.
- P-C8 — Applied: §5.3 (verbatim sentence, device flow note).
- P-C9 — Not applied: target is QA-owned `docs/validation/protocols.md` (not my file); §4.2 only references the no-PiP script.
- P-C10 — Not applied: PRD persona / channel wording (PRD-owned). The TECH_SPEC side is covered by FD-2 in D-08.
- P-C11 — Not applied: PRD §8 schedule (PRD-owned); referenced in §8.
- P-C12 — Applied: §10.2 (S3 → `answer/18265346`, IP `answer/9888072`, Amazon device-filtering URL).

**D. W0 results**
- W-1 — Applied: FR-21 (Turtlecute vs control, baseline 11 % (9–16), no "95%", target by W8), §9.1.
- W-2 — Applied: FR-14, D-09, §8.
- W-3 — Applied: NFR-12, §7.2 (low-RAM box by W5).
- W-4 — Applied: FR-12 rewritten, `WebViewProcessOwner` (§3.4), D-15.
- W-5 — Applied: new FR-14b (W3–4) with user-visible acceptance; §9.2 T-3.
- W-6 — Applied: FR-03.
- W-7 — Applied: FR-07, FR-08, §3.5.
- W-8 — Applied: FR-13, §3.5, D-16.
- W-9 — Applied: acceptance rule note in §1 and acceptance columns rewritten to user-visible outcomes; plumbing marked "Guard".
- W-10 — Applied: NFR-03, §7.6.

**E. Architecture and W1 scope**
- X-1 — Applied: §3.1, §3.2.
- X-2 — Applied: §1.2 note, FR-11, FR-13, FR-43 (W1–2 acceptance), D-17, §9.2 T-1/T-2.
- X-3 — Applied: §5.1 table + `SecurityDefaultsTest` + instrumented readback.
- X-4 — Applied: §3.5 table (4 cases).
- X-5 — Applied: §3.6 (release-like build, flavors, allow-list check, pseudolocale, README), NFR-10, FR-53.
- X-6 — Applied: §7.1–7.3.
- X-7 — Applied: §7.5.
- X-8 — Applied: NFR-11, §7.4.
- X-9 — Applied as reference only: FR-08 and §3.2 refer to `docs/product/TV_UI_BASELINE.md` (Product-owned; not created here).
- X-10 — Applied: FR-56 (main frame + redirects), FR-33 (re-test on UA change).

**F. Open items**
- AU-C06 — Recorded in §9.1 (W5).
- AU-C07 — Recorded in §9.1 (W8).
- AU-C15 — Recorded in §9.1 (W5); FR-11 points to it.
- AU-C16 / C-17 / C-38 — Recorded in §9.1 (W5); NFR-01 marked "decide by W5"; "0 app-process exits" definition applied in NFR-06.
- AU-C25 — Recorded in §9.1 (W3).
- AU-C27 — **Decided: FR-33 = W5–7** with the X-10 FR-56 re-test.
- AU-C22 / A-30 — Resolved by A-30 (`docs/research/A30-teardown.md` §2): D-11 updated (TV Bro v3.1.1 minSdk 24, GeckoView build 26, targetSdk 37; T1/T2); FR-39 and [S29] pointers updated; §9.1 row marked resolved.
- Differentiation focus (A-30 §3) — Added to §9.1 as a founder item, W3 (Lead review on PR #49; same row as PRD #47).
- AU-C23 — Recorded in §9.1 (W8); no TECH_SPEC text depends on it.
- AU-C24 — Applied: A-16 → W5 (FR-11), A-33 → W3–4 (FR-41).
- AU-C29 — Recorded in §9.1 (before the closed test); FR-14 points to it.
- AU-C30 — Recorded in §9.1 (W8); FR-19 points to it.
- AU-C34 / C-35 / C-36 / C-37 / C-42 — TECH_SPEC parts applied: C-35 (FR-55 phase), C-36 (D-13 reference), C-37 (FR-42 reserved). Not applied: C-34 (PRD) and C-42 (QA protocols), not my files.
- AU-C31 / C-32 — Banner not applied (reference docs are Product-owned, not my file); glossary recorded for W3 with a note in §1.
- AU-C02 / C-03 / C-04 / C-28 — Recorded as parked with D-1 (§9.1).
- AU-C11 — Recorded as closed; checks mapped into §7.6.
- AU-C01 — Applied: header binding rule (DRAFT for D-4, then binding).

**G. Explicitly unchanged**
- D-01, D-02, D-04, D-06, D-07, D-10 — Kept unchanged in §3.7 (text translated to English, meaning unchanged).
- Roadmap W3–W16 — Phases kept as in PRD v1.2 §8, except X-2 (data W5–7), W-5 (FR-14b W3–4) and P-C11 (PRD). Phase alignments made here: FR-33 W5–7 (AU-C27), FR-55 W8–9 (AU-C35); W1–2 / W5–7 splits in FR-08, FR-37, FR-48 (§9.2, Lead to confirm).

**Other edits**
- Language: v1.2 was written in Roman Urdu + English; v1.3 is English throughout. FR text was translated, not reworded in meaning, except where a change-list row says otherwise.
- v1.2 §0 "Fix summary" replaced by the v1.3 summary; v1.2 history stays in `docs/history/CHANGELOG_v1.2.md` and in `TECH_SPEC_v1.2.md`.

**v1.3 → v1.3.1 (2026-12-05; Engineering Standards approval + FD-13, `reports/project-audit/FOUNDER_DECISIONS.md`)**
- Header — Version 1.3.1; D-4 approval recorded (binding); Engineering Standards named, with TECH_SPEC precedence.
- Founder decisions table — FD-13 and the Engineering Standards approval (P-1…P-12) added.
- P-1 — Applied: §3.6 fast job (detekt, ktlint through detekt `formatting`, Lint `warningsAsErrors`, Kotlin `allWarningsAsErrors`); §3.3 rule 7 (tools approved, build-only).
- P-2 — Applied: §3.6 fast job and §7.1 (JaCoCo coverage gate for `:core:*`: 80 % line / 70 % branch, no drop > 1 point per PR).
- P-3 — Applied: §3.3 rule 5 (StrictMode thread `detectAll()` + VM leak checks, `penaltyLog`; instrumented runs fail on app-package violations); §3.6 emulator job, §7.2.
- P-4 — Applied: §3.4 "Configuration changes" (handled `configChanges` list + one instrumented test per change); §3.6 emulator job, §7.2.
- P-5 — Applied: §3.6 "Workflow hardening"; §7.3 (every emulator suite and job timeout classified BLOCKED vs FAIL).
- P-6 — Applied: §5 "Cleartext" (explicit `network_security_config.xml`), §5.1 new row + readback check, [AD12]; WebView honouring it on API 26–36 marked UNVERIFIED (W1.2).
- P-7 — Applied: §5.4 release-logging rule; §7.5 (JSONL export is the only log that may carry URLs).
- P-8 — Applied: §3.6 fast job and §7.1 (ruff + shellcheck for remaining Python/shell tooling only); §3.3 rule 7 (CI-only, not shipped).
- P-9 — Applied: §3.3 rule 1 (extended source check list); runs in the §3.6 fast job.
- P-10 — Applied: §5 "Exported components and intents"; §3.6 no-debug-code check on `releaseLike`.
- P-11 — Applied: FR-43 and §3.4 (2): crash-loop window measured with `elapsedRealtime`.
- P-12 — Applied: §3.6 "Build reproducibility" (`distributionSha256Sum` from W1.1); dependency-verification choice recorded as open in §9.1 (the proposal says "decide whether"; no decision found in the inputs).
- FD-13 — Applied: §3.6 (fast job on every push with APK upload; emulator job only at milestone acceptance or on Lead request, label `run-emulator` / manual run), §7.2 matrix, §7.6 W1.1 row; FD-7 row wording aligned (Back on API 36 runs in the emulator job, not on every PR).
- Sources — [AD12] (Network security configuration) added to §10.1; `ENGINEERING_STANDARDS.md` §11 added to §10.3.

**v1.3.1 → v1.3.2 (2026-12-07; founder decisions FD-14…FD-16 and the Lead decisions for W1.3, `reports/W1/briefs/W1-3_SHELL_BRIEF.md`)**
- Header — Version 1.3.2.
- Founder decisions table — FD-14, FD-15 and FD-16 added.
- FD-14 — Applied: FR-03 and FR-15 no longer say "focus ring"; §3.2 `:core:ui` says "focus style". AU-C25 keeps its wording because it is about the page→app bridge, not the visual style.
- FD-15 / FD-16 — Applied: FR-08 (engine choice with no preselection; suggestions preference and disclosure); §9.2 T-1 note; FR-37 acceptance (first launch shows the Welcome screen).
- Lead decision, HUD access in focus mode — Applied: FR-07 (passive reveal on navigation start and Back; focus on unhandled DPAD_UP, long-press OK or the Menu key) and FR-06 (long-press OK opens the HUD menu outside links; context menu on links from W3–4). Requested by Product in `TV_UI_BASELINE.md` v1.1 §7 ("Home must not depend on a remote Menu key").
- Lead decision, staging — Applied: §3.2 (`:core:data` and `:feature:settings` start in W1.3b); §3.3 rule 7 (DataStore Preferences and the Figtree font approved); §5.1 Safe Browsing row (user toggle in `gms` from W1.3b); §7.4 Haier line; §7.6 W1.3 split into W1.3a and W1.3b; §9.2 T-2 note.

**v1.3.2 → v1.3.3 (2026-12-09; FD-19 and the W1.3a Lead decisions, PR #69)**
- Header — Version 1.3.3.
- Founder decisions table — FD-19 added.
- FD-19 — Applied: FR-33 phase split (defaults W3–4, per-site W5–7) with split acceptance; §9.1 AU-C27 marked superseded.
- FR-48 Lead decision — Applied: §5.1 `geolocationEnabled` row (`true`, always deny, never retain, no location permission).
- I-1 / Back case 3 — Applied: §3.5 case 3 mechanism (proven timing) and the new "Back landing guard" note.

**v1.3.3 → v1.3.4 (2026-12-10; FD-20, FD-21 and the W3–4 brief)**
- Header — Version 1.3.4.
- Founder decisions table — FD-20 and FD-21 added.
- FD-20 — Applied: FR-02 (cursor is the default mode on web pages; the mode choice is remembered).
- FD-21 — Applied: FR-05 acceptance (Fire TV remote check NOT TESTED; key codes covered by the JVM table test).
- `PageScript` — Applied: §3.4 single owner for `evaluateJavascript` (W3–4 Lead decision L-18, `reports/W3-4/briefs/W3-4_INPUT_BRIEF.md`).
- W1.3b pushState observation — Applied: §3.5 Back landing guard note ("2 or 3 entries"; tests assert the invariants, not the count).
