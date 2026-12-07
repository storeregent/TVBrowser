# W1.3 Brief: Shell UI (two PRs: W1.3a navigation shell, W1.3b first run and settings)

| Field | Value |
|---|---|
| Issued by | Lead orchestrator, 2026-12-07 |
| Assignee | Android Builder agent: **one new session from the latest `main`**. The same session does **Part A and then Part B, one PR each**. After the founder merges Part A, he presses Continue and the session gets a new branch from `main` for Part B |
| Start condition | **Do not start until all three are merged into `main`:** W1.2 (#62, Lead ACCEPT 2026-12-07), the Product TV UI baseline v1.1 (#64, merged 2026-12-07), and the PR that adds this brief and TECH_SPEC v1.3.2 (#65). The founder's Haier check of W1.2 should also be PASS; if it found a defect, the fix comes first. If something is missing, stop and tell the founder |
| Authority | `reports/W1/W1_START_PLAN.md` row "W1.3". FD-6, FD-7, FD-8, FD-14, FD-15, FD-16 (`reports/project-audit/FOUNDER_DECISIONS.md`). Lead decisions L-1…L-8 in §2 of this brief |
| Binding inputs | `AGENTS.md` · `docs/technical/TECH_SPEC_v1.3.md` **v1.3.2**: FR-05, FR-06, FR-07, FR-08, FR-37, FR-48, FR-53, FR-56, NFR-03, NFR-11, §3.2–§3.5, §5.1, §7.4, §7.6 · `docs/product/TV_UI_BASELINE.md` **v1.1** (all of it) · `docs/product/PRD_v1.3.md` §5.2 (FR-56 copy) and §5.3 (first run) · `docs/technical/ENGINEERING_STANDARDS.md` · this brief |
| Read before you start | The W1.2 brief `reports/W1/briefs/W1-2_ENGINE_BRIEF.md` (rules M-1…M-9 stay in force) · the W1.2 PR (#62) and both Lead reviews on it · `reports/W1/evidence/W1.1/FD12_REVIEW.md` (build items B-1…B-8, test items T-1…T-6) · `reports/design/ui-mockups-2026-12/LEAD_REVIEW.md` |
| Design references (not code) | `reports/design/ui-mockups-2026-12/TVBrowse-Prototype.html` (open it in a browser and use the keyboard), `reports/expert-review/external-2026-12/TVBrowse-Design-system.html`, `reports/design/ui-mockups-2026-12/glyphs/*.svg`. Where the prototype and the baseline disagree, **the baseline wins** (for example, the prototype still draws focus rings; FD-14 removed them) |
| Budget | Part A: about 1.5 days and 8–10 CI runs. Part B: about 1 day and 6–8 CI runs. If you need more, stop and report why. Never cut a test to stay inside the budget |
| Output | Two PRs, one per part. **Do not merge.** Each PR description cites this brief and the part, uses the `ENGINEERING_STANDARDS.md` §9.1 template, and ends with the `AGENTS.md` §9 completion report |

---

## 1. Why two PRs

W1.3 is the first milestone with a real interface: a HUD, a search box, dialogs, error screens, a first-run screen, Settings and stored preferences. One PR with all of it would be too large to review line by line, and the founder could not tell which half broke on the TV. Part A gives a complete browser shell that works with typed addresses. Part B adds first run, search and Settings on top of it. Each part has its own Lead review, emulator run and Haier check.

## 2. Lead decisions for W1.3 (binding)

| # | Decision | Why |
|---|---|---|
| L-1 | **HUD access before the cursor exists** (TECH_SPEC FR-07 v1.3.2). The HUD shows itself *without taking focus* on every main-frame navigation start and on Back, with the URL and the loading state, and hides 3.5 s after the page is visible. It **takes focus** on: (a) DPAD_UP that the page did not handle (`WebViewClient.onUnhandledKeyEvent`), with focus on Back; (b) **long-press OK**, which opens the HUD menu with focus on Home; (c) the Menu key where the remote has one, which does the same as (b) | The prototype does the same (UP at the top edge shows the HUD; hold OK opens the menu). (b) works on every site, including sites such as YouTube that consume every key, so (a) may never fire there. Product's two-press "Home from a deep page" budget is met by (b): long-press OK, then OK |
| L-2 | **Long-press OK detection:** `InputController` holds back the OK key-down from the page until key-up or the system long-press timeout (`ViewConfiguration.getLongPressTimeout()`). A short press is replayed to the WebView as exactly one native DOWN/UP pair. A long press opens the HUD menu and the page never sees the key. The press classifier is pure Kotlin with a virtual-time JVM test | One owner for remote keys (TECH_SPEC §3.4). Replaying a native key pair is not JavaScript injection. W3–4 adds the context menu on links on top of this classifier |
| L-3 | **No HUD-closing Back trap.** Back closes the HUD only when the HUD (or its menu) **has focus**. A passive HUD (no focus) never eats a Back press, so Back on a page still goes back at once (§3.5 case 1) | Otherwise every Back on a page would need two presses |
| L-4 | **Error screens in W1.3:** browser panels for network-level failures (no network, DNS, timeout) and SSL only. For main-frame HTTP errors, **always show the site's own page** in W1.3. The two "empty body" HTTP panels (baseline §6, HTTP error and 404) are staged to a later phase, because WebView gives no reliable empty-body signal; say so in the PR | Avoids replacing a real site page with our panel by mistake |
| L-5 | **Search engines (Part B):** five engines, shown in **alphabetical order** so that the order itself does not prefer one: Bing, DuckDuckGo, Ecosia, Google, Startpage (the prototype's set). One pure-Kotlin table holds id, display name and an `https` search URL template. Mark each template UNVERIFIED until the founder's Haier check opens a results page for each engine | FD-15: no preselection, and a neutral order |
| L-6 | **Storage (Part B):** `androidx.datastore:datastore-preferences` (Apache-2.0) in a new `:core:data` module, behind a `BrowserPreferences` interface in `:core:engine`. No Room, no SharedPreferences | TECH_SPEC §3.2 and §3.3 rule 7 (v1.3.2) |
| L-7 | **Figtree font is approved** (SIL OFL 1.1), bundled in `:core:ui` as a font resource. Use weights 400 and 600 only. Take it from the official Google Fonts repository (`github.com/google/fonts`, `ofl/figtree`). In the PR, record the source commit, the file's SHA-256 and the size added to the APK (the limit is 300 KB). Include `OFL.txt`; Part B shows it in Settings → About. **No downloadable fonts** (a network call) | Matches the approved design. The licence allows closed-source apps when the licence text ships |
| L-8 | **Icons:** convert only the glyphs you use from `reports/design/ui-mockups-2026-12/glyphs/` into vector drawables in `:core:ui` by hand. Do not add an icon library. `back10.svg` and `fwd10.svg` contain `<text>`; they are not needed before W3–4, so do not convert them now. List the converted glyphs in the PR | No new dependency; icons stay crisp at 10 feet |

If a decision turns out to be wrong on the emulator or the Haier (for example, `onUnhandledKeyEvent` never fires for DPAD_UP), **do not invent a replacement**. Write down what you saw and ask the Lead (`AGENTS.md` §8).

## 3. Rules that stay in force

- W1.2 rules M-1…M-9 (`W1-2_ENGINE_BRIEF.md` §3) and every check that W1.2 added stay green.
- Exactly **1 live WebView** (X-2). No `shouldInterceptRequest`. No `addJavascriptInterface`. No `KEYCODE_BACK` handling and no `onBackPressed` override (FD-7).
- **Every user-facing string is a resource** (FR-53). Use the copy that the baseline and the PRD give **word for word**. Where they give no copy (HUD button labels, Settings captions), write short plain English. List every new string in the PR under "Copy for Product review".
- **Focus style FD-14 only:** no ring, outline or glow. Focused icons turn `accent` `#FFC83D`; focused text controls, rows, cards and the search field get the brighter surface plus a 1.02× lift over 180 ms. Reduced motion (animator duration scale 0) turns off the lift. Focus is visible over a white web page (the HUD sits on `surface-elevated`).
- Tokens come from `TV_UI_BASELINE.md` §2 and live in `:core:ui` only. No colour, size or duration literals in feature code; use a detekt or source-policy rule with a fail-first fixture to enforce this.
- The safe area is at least 5 % and at least 48 dp (baseline §1). Focusable controls are at least 56 × 56 dp. No chrome text below 14 sp; secondary text is 16 sp (U-4).
- Every icon-only control has a content description (TalkBack on TV).
- **Text input on a real TV (W1.2 Haier lesson, `reports/W1/evidence/W1.2/HAIER_CHECK.md`):** OK on a focused text field must open the on-screen keyboard; the keyboard's Go key, hardware Enter and NumPad Enter submit. Do not rely on `showKeyboardOnFocus = false` with the state-based `BasicTextField` (no input session starts, so OK does nothing). Every new text field (Home search, HUD URL bar, later Settings fields) gets an instrumented test that presses DPAD_CENTER and asserts that the keyboard is shown (where the emulator has no hardware keyboard), plus a line in the founder's Haier check.
- **The Lead cannot download CI artifacts** (the blob host returns EOF). Every result the Lead must see, including every proof value, has to appear in the GitHub check annotations: one line per test or check, within the 10-notices-per-step limit.

---

## Investigation I-1 (first task of Part A): Back did not leave YouTube

**Founder observation O-3** (`reports/W1/evidence/W1.2/HAIER_CHECK.md`): once, on the Haier, pressing Back again and again did not leave YouTube. It happened once and the exact steps are unknown. Part A owns Back (§A.4), so the cause is found and fixed here. **Find the cause first, then fix. No guess fixes.**

1. **Make it visible on the device first.** Debug build only: the diagnostics strip also shows the Back state, `Back: canGoBack=<bool> · history <index+1>/<size> · <host of the current entry>`, updated on every `HistoryChanged`. Then a photo taken while the founder is "stuck" shows what the WebView thinks. The P-10 check covers it.
2. **Reproduce on the emulator** with CI test pages, one per candidate. Each test uses remote key events only:
   - (a) a page that adds history entries without the user (`history.pushState` on load and on a timer);
   - (b) a page that redirects again when the user goes back to it (a script redirect with `location.href`, and also with `location.replace`);
   - (c) a server redirect chain (302 → 302 → page);
   - (d) Back pressed while a navigation is still committing.

   For each one, record in the annotations how many Back presses it takes to reach Home, or that Home is never reached.
3. **Write down the cause** in the PR, with the evidence (emulator lines and, if the founder can reproduce it, the strip photo). If no candidate reproduces it, say so: the Haier photo then decides, and nothing is "fixed" blindly.
4. **Fix with a fail-first test** for every reproduced trap. The rule a user expects: **every Back press visibly moves away from the current page, and a bounded number of presses always reaches Home.** Possible directions (choose and justify, do not copy): skip entries that redirect straight back to the current page; treat a Back press that did not change the committed page within a short, condition-based wait as "go Home". Any rule must keep Back cases 1–4 of §A.4 intact (T-2, T-12, T-13 stay green).
5. Add a line to the founder's Haier check for Part A: open YouTube, play two videos one after another, then press Back repeatedly. Home must come within a bounded number of presses; state the expected number in the PR.

---

## Part A: navigation shell (PR 1)

### A.1 Goal (what the founder sees on the TV)

1. Install over W1.2 without uninstalling. **Home** shows the wordmark at top left, a clock at top right and a large focused search box in the centre (`type-hero`). There are no tiles and no dock yet; the Settings dock arrives in Part B.
2. OK on the search box opens the TV keyboard. The founder types `youtube.com` and presses Go. **The HUD appears at once with `https://youtube.com` in the URL bar**, a spinner, the 3 dp progress line and a "Loading youtube.com…" panel. The old page or Home never shows as if it were the new page (W-7).
3. When the page is visible, the HUD hides after 3.5 s. The D-pad moves inside the page.
4. **Long-press OK** opens the HUD menu with **Home** focused; OK goes Home. UP at the top of a simple page focuses the HUD on Back. In the HUD: Back, Forward, the URL bar (OK edits the current address), Reload and Menu. Back closes a focused HUD.
5. Back behaves exactly as the four cases of TECH_SPEC §3.5, **including case 3** (§A.4).
6. Opening a Google sign-in page (YouTube "Sign in", or typing `accounts.google.com`) shows the **FR-56 message** with OK focused. OK or Back closes it, and the previous page stays.
7. With Wi-Fi off, opening a site shows the "No connection" panel with **Retry** focused. A site with a bad certificate shows "Connection not private" with **Back** focused and no way to proceed.
8. A page link to `intent://` or `market://` shows a confirmation dialog with **Cancel** focused. Open launches the other app only after confirmation.
9. A site that asks for location shows a short "Location isn't supported" message.

Bare words (no dot, no scheme) still show the W1.2 message, for example "Type a full web address, like example.com". Search arrives in Part B with the engine choice. This staging is Lead-approved; state it in the PR.

### A.2 Files

**You may create or modify:** `app/`, `core/engine/`, `core/ui/`, `engine/webview/`, `feature/browser/` (all source sets), `build-logic/`, `gradle/libs.versions.toml`, root Gradle files, `config/`, `.github/workflows/android.yml`, the parts of `README.md` that this part changes, and `reports/W1/evidence/W1.3a/`.

**Do not touch:** `prototype/`, `.github/workflows/w0-harness.yml`, `.github/workflows/repo-hygiene.yml`, `tools/repo/`, `docs/`, `AGENTS.md`, and `reports/` outside your evidence folder. **No new module in Part A.** **No new dependency in Part A** apart from AndroidX artifacts of families that are already in `libs.versions.toml`; anything else needs a question to the Lead first.

### A.3 What to build

| Piece | Module | Rule |
|---|---|---|
| Tokens, type scale, Figtree, focus modifier, vector icons | `:core:ui` | Baseline §2–§4 and L-7, L-8. One `Modifier.tvFocus()` (or similar) implements FD-14 for every focusable component. Components: search field, HUD button, dialog, error panel, menu row |
| `Home` | `:feature:browser` | Replaces the temporary W1.2 address field. Search box focused on arrival; wordmark; clock (follows the device 12/24-hour setting; tabular figures) |
| `Hud` | `:feature:browser` | Baseline §9 and L-1, L-3. Default focus Back when opened by UP. Forward is enabled from `canGoForward`. "Not secure" chip (`warning` colour plus the word) on `http://` pages. Hint strip (16 sp) for the first 3 HUD reveals in each app session: "OK select · Back = previous page · Hold OK = menu". The hint never covers the page title or an error panel. The "Hold OK = menu" part is a Lead change to the baseline text because hold OK already works in W1.3; list it under "Copy for Product review" |
| HUD menu | `:feature:browser` | Opens on long-press OK or the Menu key. W1.3 entries: **Home** only (Settings joins in Part B). Focus on Home. Back closes it |
| Loading state | `:feature:browser` + engine events | Baseline §5. The requested URL shows the moment the user submits. The page stays hidden behind the loading panel until the engine reports the first visual of the new page (for example `onPageCommitVisible`); same-document navigations keep the page. Name the event you use and why |
| `InputController` | `:feature:browser` | L-2 (press classifier and replay). Key normalisation per FR-05. The Back callback stack per §3.5 with the HUD and dialog layers (L-3). It stays the only class that registers Back callbacks |
| FR-56 | `:core:engine` matcher + `:feature:browser` dialog | A pure-Kotlin matcher for `accounts.google.com` (host match, not substring: `accounts.google.com.evil.example` must not match). Checked on (1) `shouldOverrideUrlLoading` for main-frame navigations and redirects and (2) the app's own `loadUrl` path. The navigation is cancelled. The copy comes word for word from PRD §5.2. Button OK only |
| Non-web schemes | `:engine:webview` + `:feature:browser` dialog | TECH_SPEC §5.1: confirmation dialog, Cancel focused, never auto-launch. Parse `intent:` URIs safely: strip the selector and the explicit component and package, add `CATEGORY_BROWSABLE`, and launch only what resolves. If nothing resolves, show "No app can open this link". The parse-and-sanitise decision is a pure function with a JVM table test. Replaces the W1.2 "blocked" message |
| Error panels | `:feature:browser` | L-4. No network, DNS failure, timeout: Retry (focused) and Open homepage. SSL: always `cancel()`; Back (focused) and Details (shows the host and the error type, no proceed). Copy from baseline §6 |
| FR-48 (W1.3 part) | `:engine:webview` | Geolocation: deny through the callback (`invoke(origin, false, false)`) and show "Location isn't supported in TVBrowse". `onPermissionRequest` (camera or microphone): `deny()` and show a short message. The prompts with allow and deny are staged to W5–7, because the v1 manifest has no camera or microphone permission yet; say so in the PR |
| `target=_blank` | `:engine:webview` | TECH_SPEC §5.1 says that where `_blank` lands with `supportMultipleWindows=false` is UNVERIFIED and checked in W1.3. Add a test page with a `_blank` link and record what happens on API 36. If it opens in the same WebView, that is acceptable until FR-45 |
| Build follow-up B-7 | `build-logic` | `versionCode` from the CI run number (`GITHUB_RUN_NUMBER` plus a fixed offset, so it is always above 1). Local builds without the variable use 1. A JVM or Gradle test covers both branches. The emulator job still proves install-over |

### A.4 Back: all four cases (TECH_SPEC §3.5)

| Case | What the user sees | Notes |
|---|---|---|
| 1. Back on page B, opened from A | A is shown. The HUD shows A's URL at once with the loading state | `goBack()`; `isEnabled` from `canGoBack` |
| 2. Back on the first page | Home. Back on Home exits; a relaunch shows Home | As in W1.2 |
| 3. **Home → open a new site C** after A → B | C is shown with no stale page. **Back on C shows Home, never A or B** | New in W1.3. C becomes a new root. A proposed mechanism is `clearHistory()` once C has committed; the timing is UNVERIFIED. Prove it with T-12 and explain the chosen timing in the PR. `NavMirror` resets to [C] |
| 4. Renderer crash | The page reloads by itself; Back shows Home (the W1–2 limit) | As in W1.2 |

Going Home from a page (menu → Home) stops the page's video and audio. Choose the mechanism (for example, stop loading plus the per-instance `onPause()`, or loading a blank page), say why, and mark it UNVERIFIED until the Haier check. Back on Home then exits (case 5 of the callback stack). Typing a new address in the HUD URL bar is a normal navigation, not case 3: Back returns to the previous page.

### A.5 Tests

**JVM** (virtual time, no sleeps; the `:core:engine` JaCoCo gate stays at line ≥ 80 % and branch ≥ 70 %):
- the press classifier (short, long, exactly at the timeout, key-up lost, repeats);
- the FR-56 matcher (at least 15 inputs, including `ACCOUNTS.GOOGLE.COM`, a port, a trailing dot, look-alike hosts and `accounts.google.com.evil.example`);
- the intent sanitiser (selector, component, package, `javascript:` inside `S.browser_fallback_url`, malformed URIs);
- the reducer for HUD reveal and hide, the menu, dialogs, error states, and Back cases 1–4;
- B-7 `versionCode`.

**Instrumented** (API 36; test pages from the CI host server at `10.0.2.2`, as in W1.2). Every page step uses **remote key events**, never a script `click()` (lesson from #62 R-5):

| Test | What the user would see |
|---|---|
| T-9 | Home → OK on search → `input text` → ENTER: the URL bar shows the requested URL **before** the page is visible, the loading panel shows, then the page shows |
| T-10 | Press budget, open a site from Home (S-2): at most 3 remote key events, not counting `input text` characters. The test counts the events |
| T-11 | Press budget, Home from a deep page: long-press OK, then OK = 2 events; Home is shown |
| T-12 | Back case 3: A → B by a D-pad link, menu → Home, open C, Back: Home is shown (not A or B) |
| T-13 | Back case 1 with the HUD: after a navigation the passive HUD is visible; one Back goes back (L-3) |
| T-14 | FR-56: (a) typed `accounts.google.com`; (b) a test-page link that 302-redirects to `https://accounts.google.com/…` (the redirect is served by the CI host, so no Google traffic). The message shows with OK focused; OK closes it; the previous page stays |
| T-15 | Error panels: an unreachable host (DNS) and a refused port show their panels with the primary action focused; Retry reloads |
| T-16 | Non-web scheme: an `intent://` link shows the dialog with Cancel focused; Cancel keeps the page |
| T-17 | UP at the top of a simple test page focuses the HUD on Back (L-1 a). If it does not fire on the emulator, report what you saw (L-1 note), do not fake it |
| T-18 | `target=_blank`: record where it lands (§A.3) |

The W1.2 tests T-1…T-8 and `AddressKeyInputTest` stay green (update them to the new Home). **W1.2 follow-up (Lead final review of #62):** `HistoryInterventionTest` asserts a Chromium behaviour (`canGoBack == false` after a script click). Change it to record the value as an INFO line in the annotations, or remove it (the proof is on record in #62). It must not be able to fail CI without an app defect. The SSL panel needs a certificate the emulator rejects; if the CI host cannot serve one, mark the SSL panel **NOT TESTED** on the emulator and keep it in the Haier check.

**StrictMode** and **cold start** as in W1.2. Home must not be more than 20 % slower than W1.2's final numbers (run 47841764465 at `8cf62b7`: API 36 median 529 ms, API 26 median 191 ms).

### A.6 Acceptance

| # | Check | Evidence class | Who |
|---|---|---|---|
| 1 | Fast job green on the final head | CI | Lead |
| 2 | §3 rules hold; every new source-policy rule has a fail-first fixture | static/CI | Lead |
| 3 | Emulator milestone run: T-1…T-18 on API 36; API 26 shows the WebView update message and the new Home tokens; StrictMode clean; every result visible in the annotations | emulator | Lead |
| 4 | Cold start inside §A.5 | emulator | Lead |
| 5 | **Founder on the Haier, remote only:** §A.1 steps 1–9; the I-1 YouTube Back check; Back cases 1–4; **FD-14 sofa check** (about 3 m: the focused HUD button, the search box and the dialog buttons can each be identified within 1 s, including over a white page); a YouTube video stops when going Home through the menu; photo of the HUD over a white page | physical device | Founder |
| 6 | `ENGINEERING_STANDARDS.md` §10 Definition of Done | static | Lead |

---

## Part B: first run, search and Settings (PR 2)

Start Part B only after the founder has merged Part A and pressed Continue.

### B.1 Goal (what the founder sees on the TV)

1. After a fresh install (or after clearing app data), the first launch shows the **Welcome** screen (baseline §10, PRD §5.3): a short welcome line, the privacy text, the five engines **with none selected**, a **Search suggestions** switch that is ON, and Continue.
2. With the D-pad, the founder picks an engine, can turn suggestions off, and presses Continue. Home appears. **The Welcome screen never appears again**, also after a relaunch.
3. On Home, typing `weather lahore` and pressing Go opens the chosen engine's results page. Typing `example.com` still opens the site.
4. The Home dock now shows **Settings**, and the HUD menu now has **Settings**. Settings has: Search engine, Search suggestions, Safe Browsing (`gms`: a switch, ON by default; `nogms`: "not available on this device type"), Privacy notice, and About (app version, WebView version, licences including Figtree OFL). Back closes Settings.
5. With **airplane mode** on, a fresh install still shows the Welcome screen with no error.

### B.2 Rules

- **The first-run rules follow PRD §5.3 as merged in #64:** Continue works without an engine (first run completes, Home opens with no engine); Back on Welcome exits the app without completing first run, so Welcome shows again next launch; with no engine, a bare-word search opens the picker. If PRD §5.3 still leaves a case open, stop and ask the Lead.
- **No network call from the app before first run completes** (FD-16). The WebView is not created on the Welcome screen. Nothing calls an engine or a suggestion endpoint in W1.3; the suggestions switch only stores the preference, and its caption must say honestly that suggestions arrive in a later update (copy for Product review).
- If the WebView is missing or too old, that message comes first, before Welcome.
- Preferences are read **off the main thread**. The first frame must not wait on disk without a plan: show the `bg-base` background until the first value arrives, measure it, and report it in the cold-start numbers.
- The Safe Browsing switch (`gms`) applies to the live WebView at once and to every new WebView, through `WebViewFactory` reading `BrowserPreferences`. `SecurityDefaultsTest` keeps asserting the defaults; add a test for the override.
- **Search vs address (pure Kotlin, in `UrlPolicy` or next to it):** text with whitespace → search; a scheme → the W1.2 scheme policy; a host with a dot, an IP address or `localhost` (optional port and path) → address; anything else → search. Without a chosen engine, a search opens the engine picker (PRD §5.3). Build the query with the engine's template and UTF-8 percent-encoding. Table test with at least 30 inputs, including `what is 2.5`, `192.168.1.1:8080`, `localhost`, `foo.bar baz`, an IDN host, emoji and a 2,000-character query.

### B.3 What to build

| Piece | Module | Rule |
|---|---|---|
| `BrowserPreferences` (interface), `SearchEngine` table | `:core:engine` | Pure Kotlin. `Flow` of an immutable preferences value plus `suspend` setters. Fields: first run done, engine id (nullable), suggestions on (default true), Safe Browsing on (default from the flavor) |
| `DataStoreBrowserPreferences` | **new `:core:data`** | L-6. App-private, on `Dispatchers.IO`. An unknown stored engine id becomes "no engine" (no crash). JVM tests with a temporary file |
| Welcome screen | `:feature:browser` | Baseline §10 and PRD §5.3, tokens per baseline §2, `type-display` title. Engine rows are single-choice; a chosen row shows a check icon **and** the word "Selected" for TalkBack (not colour alone) |
| Engine picker | `:feature:browser` (shared with Settings through `:core:ui` components) | Opens from a bare-word search with no engine, and from Settings |
| Settings | **new `:feature:settings`** | B.1 step 4. Rows per the prototype's settings list style, FD-14 focus. Reached from the Home dock and the HUD menu |
| Module wiring | `settings.gradle.kts`, `:app` | Dependency rules per TECH_SPEC §3.2–§3.3: `:feature:settings` depends on `:core:engine` and `:core:ui` (and `:core:data` only through Hilt bindings in `:app`). Extend the existing module-dependency check so that it covers the new modules (fail-first fixture) |
| P5 zero-call check (S-3, TECH_SPEC §7.4) | `config/ci/`, workflow | Emulator started with `-http-proxy` **and** `-tcpdump`. Fresh install → first launch → Welcome → 60 s idle → complete first run → Home → 60 s idle. Classify every connection: (a) app → must be **0**; (b) WebView/OS → listed. Prefer a small Python standard-library proxy logger and pcap reader under `config/ci/` (ruff-clean, with unit tests); ask the Lead before adding any tool. The first list of (b) destinations goes into the PR for Lead review and becomes the expected set. Result lines in the annotations |

### B.4 Tests

**JVM:** search-vs-address table; template encoding for each engine; preferences repository (defaults, round trip, unknown id); the first-run reducer (every PRD §5.3 rule, including the Back and Continue rules); the Safe Browsing override; the `nogms` "not available" state.

**Instrumented (API 36):**

| Test | What the user would see |
|---|---|
| T-19 | Fresh state: Welcome shows; no engine is selected; suggestions is ON; the D-pad selects an engine, turns suggestions off, and Continue shows Home |
| T-20 | Relaunch after first run: Home, not Welcome |
| T-21 | Bare words with an engine → the results URL of that engine is requested (assert the requested URL, served by the CI host through a test-only engine template; no real engine traffic in CI) |
| T-22 | Continue without an engine → Home; bare words → the picker opens. Back on Welcome exits, and the next launch shows Welcome again |
| T-23 | Settings: change the engine; turn Safe Browsing off and read it back from the live WebView |
| T-24 | P5: 0 app calls from first launch through Home idle (B.3) |
| T-25 | Press budget T-10 again, now through the Welcome → Home path |

Part A's tests stay green.

### B.5 Acceptance

| # | Check | Evidence class | Who |
|---|---|---|---|
| 1 | Fast job green; new modules covered by the dependency check | CI | Lead |
| 2 | Emulator milestone run: T-1…T-25 on API 36; API 26 as in Part A; StrictMode clean; P5 result lines visible | emulator | Lead |
| 3 | Cold start (first launch to Welcome, and later launch to Home) within +20 % of Part A | emulator | Lead |
| 4 | **Founder on the Haier, remote only:** §B.1 steps 1–5 (clear app data in TV Settings → Apps for a fresh first run); each of the five engines opens a results page for `weather lahore` (this turns L-5 from UNVERIFIED into physical-device evidence); FD-14 sofa check on Welcome and Settings; photo of the Welcome screen | physical device | Founder |
| 5 | `ENGINEERING_STANDARDS.md` §10 Definition of Done | static | Lead |

---

## 4. Out of scope (do not build in W1.3)

- Search suggestion requests and UI, history, bookmarks, tiles, "Add site", recents, Resume tabs: **W5–7**.
- Cursor mode, link-to-link focus help (FR-03), context menu on links, fullscreen media keys (FR-14b): **W3–4**.
- The HTTP "empty body" error panels and the 404 "Search" action (L-4): later phase.
- Camera, microphone and notification prompts with allow and deny (FR-48 prompts): W5–7.
- Crash-reporting options (NFR-05) and any analytics: not in W1.3.
- Tabs, ad-block, downloads: their phases.

## 5. How to work

1. Small Conventional Commits in English. Suggested order for Part A: `:core:ui` tokens, font and icons → `InputController` press classifier → HUD and loading state → Back case 3 → FR-56 → error panels and the scheme dialog → FR-48 messages → instrumented tests and CI → README. For Part B: `:core:engine` interfaces and search policy → `:core:data` → Welcome → Settings → P5 → tests → README.
2. Fail-first: every new rule and every bug fix starts with a test that fails.
3. When the fast job is green, ask the founder to tell the Lead that the `run-emulator` label is needed. After a failure, state the cause before asking for a re-run; never re-run blindly.
4. Statuses: PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED, each with its evidence class. Never claim a run that did not happen.
5. List every pinned version change, every new dependency (only L-6 and L-7 are pre-approved) and every rule exception in the PR.
6. After Part A's completion report, stop and wait for the merge. After Part B's completion report, stop. Do not start W2.
