# W3–4 Brief: Input (three PRs: cursor and desktop layout, focus mode, media keys and typing help)

| Field | Value |
|---|---|
| Issued by | Lead orchestrator, 2026-12-10 |
| Assignee | Android Builder agent: **one new session from the latest `main`**. The same session does **Part 1, Part 2 and Part 3, one PR each, in that order**. After the founder merges a part, he presses Continue and the session gets a new branch from `main` for the next part |
| Start condition | **Do not start until both are merged into `main`:** W1.3 Part B (#70, Lead ACCEPT after emulator run 5) and the PR that adds this brief, FD-20/FD-21 and TECH_SPEC v1.3.4. If either is missing, stop and tell the founder |
| Authority | PRD v1.3 §8 row "Input". FD-14, FD-19, **FD-20** (cursor first), **FD-21** (no Fire TV remote check) in `reports/project-audit/FOUNDER_DECISIONS.md`. Lead decisions L-9…L-20 in §2 of this brief |
| Binding inputs | `AGENTS.md` · `docs/technical/TECH_SPEC_v1.3.md` **v1.3.4**: FR-02, FR-03, FR-04, FR-05, FR-06, FR-07, FR-14b, FR-22 (basic enter/exit only), FR-33 (W3–4 defaults), FR-41, FR-46, FR-56, NFR-02, §3.4, §3.5, §5.1, §7 · `docs/product/TV_UI_BASELINE.md` §1, §2, §4, §7, §9 · `docs/product/PRD_v1.3.md` §8 · `docs/validation/protocols.md` P6 (FR-41) · `docs/technical/ENGINEERING_STANDARDS.md` · this brief |
| Read before you start | The W1.3 brief `reports/W1/briefs/W1-3_SHELL_BRIEF.md` (§3 rules stay in force) and the W1.2 rules M-1…M-9 · PRs #69 and #70 with every Lead review on them · founder observations O-1, O-2 (`reports/W1/evidence/W1.2/HAIER_CHECK.md`), O-4 (W1.3a Haier check) and O-5 (`reports/W1/evidence/W1.3b/HAIER_CHECK.md`) · W0 lessons L2, L3, L6, L7 (`reports/W0/W0_TECHNICAL_FINAL_REPORT.md` §3) and harness known issue K-1 (`prototype/w0-harness/README.md`) |
| Design references (not code) | `reports/design/ui-mockups-2026-12/TVBrowse-Prototype.html` (cursor, HUD reveal at the top edge) and `glyphs/*.svg` (the cursor glyph and `back10.svg` / `fwd10.svg` are now in scope). **The baseline wins** where they disagree (FD-14: no ring) |
| Budget | Only emulator runs count. Part 1: about 2 days, **6–8 emulator runs**. Part 2: about 1 day, **4–6**. Part 3: about 2 days, **6–8**. If you need more, stop and report why. Never cut a test to stay inside the budget |
| Output | Three PRs. **Do not merge.** Each PR description cites this brief and the part, uses the `ENGINEERING_STANDARDS.md` §9.1 template, and ends with the `AGENTS.md` §9 completion report |

---

## 1. Why this milestone matters

On the Haier the founder could not see where he was on a web page (O-1, O-2) and sites served their phone layout (O-4). Today TVBrowse opens pages well but cannot be *used* on most of them. W3–4 makes every page usable with the remote: a cursor that is fast and precise, a focus mode that always shows where focus is, desktop layout, video keys that work in fullscreen, and less typing. This is the milestone the founder will judge the product on, so each part ends with a Haier check.

## 2. Lead decisions for W3–4 (binding)

| # | Decision | Why |
|---|---|---|
| L-9 | **Cursor mode is the default on web pages (FD-20).** The HUD menu gets one item that switches between **Cursor** and **Focus** (Part 2 adds Focus; Part 1 ships the item hidden). The user's last choice is stored in `BrowserPreferences` (DataStore, L-6) and applies to every page until changed. App screens (Home, Welcome, Settings, HUD, dialogs) always use D-pad focus; the cursor exists only over the web page | The founder chose "cursor first when a page opens". Remembering an explicit switch avoids fighting users who prefer focus mode |
| L-10 | **One owner.** `InputController` (TECH_SPEC §3.4) owns the mode, the cursor state and every synthesized event. The cursor physics live in a pure-Kotlin `CursorPhysics` (no Android types) driven by frame timestamps, with virtual-time JVM tests. Frames come from `Choreographer` only while a key is held or the cursor is gliding; at rest no frame callback is registered | Testable physics; no idle CPU or battery cost |
| L-11 | **Cursor physics (FR-02).** Holding a direction: the first 150 ms move at a slow precision speed; then speed rises on a cubic curve to a maximum; on release the cursor glides to a stop with friction. A single short press moves a fixed small step. All numbers are named constants in one place and listed in the PR. Targets: a 24 × 24 dp target can be hit with short presses; crossing the full 1920 px width takes **≤1.5 s** of holding; diagonal movement works when two directions are held | FR-02 acceptance ("a small `[X]` close button can be hit") plus speed for a 10-foot screen |
| L-12 | **Cursor drawing.** The cursor is drawn in its own overlay layer above the WebView, from the `glyphs/` cursor drawn as a vector drawable, sized by a `:core:ui` token, with a dark edge so it is visible on white and on black pages. Moving it must never invalidate or re-lay out the WebView. It stays inside the overscan safe area (baseline §1) | NFR-02 (60 fps) and FD-14 visibility |
| L-13 | **How the cursor reaches the page: decided by Investigation I-2, not guessed.** Candidate A (preferred): synthesized `SOURCE_MOUSE` events, `ACTION_HOVER_MOVE` on movement and a `BUTTON_PRIMARY` press/release on OK, dispatched straight to the WebView. Candidate B: synthesized `SOURCE_TOUCHSCREEN` down/up at the cursor point. Pick A unless the I-2 evidence shows a defect that B does not have; record the evidence in the PR | Mouse events give hover menus and desktop behaviour, which fits the desktop layout of FR-33 |
| L-14 | **Real mouse (FR-04).** Synthesized events go straight to the WebView and never pass through the Activity dispatch, so `InputController` only ever sees real input. Any real `SOURCE_MOUSE` event hides the virtual cursor at once; the next D-pad key shows it again at its last position. There are **never two cursors** | FR-04 acceptance |
| L-15 | **Auto-hide (FR-04).** The cursor hides after 3.5 s without input, and after 1.5 s while a fullscreen custom view is shown. Any D-pad key shows it again **without moving it and without being sent to the page**. Detecting an *inline* playing video needs page script and is out of scope here (stated in the PR) | Matches FR-04 and baseline §9 without a page-script dependency |
| L-16 | **Edges (FR-46, FR-07).** When the cursor is held against the top or bottom edge, the page scrolls smoothly under it, by synthesized `ACTION_SCROLL` events at the cursor point, so inner scroll areas scroll too. **UP at the top edge when the page cannot scroll further up reveals the HUD with focus** (prototype and baseline §9). Left and right edges scroll horizontally only if the page can scroll horizontally. **Scroll mode** is the third value of the L-9 menu item (Cursor, Focus, Scroll): Up/Down scroll by about 80 % of the viewport, Left/Right scroll horizontally, OK does nothing to the page | FR-46 acceptance (end of a long page without 20+ presses) |
| L-17 | **Desktop layout (FR-33 defaults, FD-19).** (1) One pure-Kotlin function builds the desktop user agent from the WebView's own default user agent: a desktop Chrome on Linux format with the **real** Chromium version taken from the default string; no hard-coded version. Table test with at least 6 real default strings (API 26 WebView, API 36 WebView 143, the Haier's WebView 158). (2) The wide viewport (~1280 CSS px on a 1920 × 1080 screen) and the default page zoom are set by the mechanism that Investigation I-2 proves; record `innerWidth`, `devicePixelRatio` and body text size on the emulator and on the Haier. (3) `WebViewFactory` stays the only place that applies settings. (4) FR-56 still shows its message on `accounts.google.com` with the new user agent (X-10 re-test). The user agent is for layout only and is never changed to get past Google sign-in | FD-19; O-4 |
| L-18 | **Page script (Part 2 and Part 3).** One new owner, `PageScript` in `:engine:webview`, is the **only** caller of `evaluateJavascript`. Scripts are fixed constants reviewed in the PR; **no page data, URL or user text is ever concatenated into a script**; results are parsed as bounded JSON (size limit, schema check) and ignored if invalid. Still no `addJavascriptInterface` and no JavaScript text injection (FR-41). A source-policy rule with a fail-first fixture enforces "only `PageScript` calls `evaluateJavascript`" | Focus rectangles and media control need to read the page; one reviewed owner keeps that safe |
| L-19 | **Web focus indication (FR-03, FD-14).** No ring, outline or glow. The browser draws a rounded **translucent `accent` fill** over the focused element's bounds (alpha and corner radius are `:core:ui` tokens), fading in over 180 ms (off with reduced motion). It is drawn in the overlay layer, never inside the page. If it fails the sofa check, the founder decides again with photos (baseline §4); do not add a ring on your own | FD-14 is the founder's choice; this is the closest web-content equivalent of "brighter surface" |
| L-20 | **Fire TV (FD-21).** Fire TV key codes are included in the FR-05 table and its JVM test, but there is no Fire TV device check in W3–4. The PR states "Fire TV remote: NOT TESTED (FD-21)" | The founder has no Fire TV device |

If a decision turns out to be wrong on the emulator or the Haier, **do not invent a replacement**. Write down what you saw and ask the Lead (`AGENTS.md` §8).

## 3. Rules that stay in force

- Every rule in `W1-3_SHELL_BRIEF.md` §3 (M-1…M-9, exactly one live WebView, no `shouldInterceptRequest`, no `addJavascriptInterface`, no `KEYCODE_BACK` handling, strings as resources, FD-14 focus, tokens only in `:core:ui`, safe area, content descriptions, text input on a real TV).
- Back follows TECH_SPEC §3.5 and FR-06. The new layers (context menu, fullscreen) are new `OnBackPressedCallback`s in `InputController`, in the FR-06 priority order. The I-1 Back landing guard keeps working: synthesized cursor clicks count as user input and disarm it, exactly like key input.
- Long-press OK keeps the L-2 classifier and H-1 (long OK and Menu toggle the HUD menu). Part 3 adds the context menu on top: long OK **on a link** opens the context menu; anywhere else it still toggles the HUD menu.
- **Every result the Lead must see appears in the GitHub check annotations** (the Lead cannot download artifacts), and every failing instrumented test publishes its first assertion line and top stack frames there.
- All Part A and Part B tests stay green, including T-19 and P5. P5 must still show **0 app-UID bytes** before first run completes; the desktop user agent must not add a request.

---

## Investigation I-2 (first task of Part 1): how to inject the cursor and set the desktop viewport

**Find out first, then build. No guess.** Use CI test pages served by the CI host (no real sites in CI).

1. **Pointer page.** A page that logs to the console (and to a visible on-page list for screenshots): `pointerType`, `pointerover`/`pointermove`/`pointerdown`/`pointerup`/`click` with coordinates, CSS `:hover` on a menu that opens on hover, a `<select>`, a text `<input>`, a link, a button inside an iframe from another origin, and a 24 × 24 px close button near the corner. For candidates A and B (L-13), report for each element: did it react, at the right coordinates, with one click (no double click, no long press)? Does a click on the text field open the on-screen keyboard (W1.2 Haier lesson)?
2. **Scroll page.** A long page with an inner scroll box: does synthesized `ACTION_SCROLL` at the cursor point scroll the box under the cursor, and the page elsewhere?
3. **Viewport page.** A page that shows `innerWidth`, `outerWidth`, `devicePixelRatio`, `screen.width` and the computed body font size, once with and once without `<meta name="viewport" content="width=device-width">`. Try the candidates: (a) `useWideViewPort` + `loadWithOverviewMode` + `setInitialScale`; (b) a density override applied to the WebView's context only; (c) any other documented WebView setting you find. Record the numbers for each candidate on the API 36 `tv_1080p` emulator. Pick the mechanism that gives about 1280 CSS px **for pages with and without the viewport meta tag**, without breaking IME, focus or the HUD. Put the table in the PR.
4. **Mouse vs real mouse.** Show that a synthesized event never reaches `Activity.dispatchGenericMotionEvent`, and that `adb shell input mouse` events do (for L-14).

Deliverable: a short `reports/W3-4/evidence/I-2_INPUT_INVESTIGATION.md` with the tables above, the decision for L-13 and L-17(2), and the test pages kept as instrumented-test fixtures. Ask the Lead to confirm the decision **before** building the cursor on it (one comment on the PR is enough).

---

## Part 1: cursor, desktop layout and edge scroll (PR 1)

### 1.1 Goal (what the founder sees on the TV)

1. Any web page opens with a **cursor** in the middle of the screen. The D-pad moves it smoothly: slow and precise at first, fast when held. OK clicks what is under the cursor. A small close button on a pop-up can be hit.
2. The cursor hides after 3.5 s without input and comes back at the same place on the next key. With a USB or Bluetooth mouse, only the mouse pointer is visible.
3. Holding the cursor at the bottom edge scrolls the page smoothly to the end. Holding it at the top of a page that is already at the top shows the HUD with focus.
4. Google results, facebook.com and one more site from the test list show their **computer layout** that fits the screen, with readable text. Google sign-in still shows the FR-56 message.
5. **Ecosia re-test (O-5):** `weather lahore` with Ecosia selected. Record whether results appear now.

### 1.2 What to build

| Piece | Module | Rule |
|---|---|---|
| `CursorPhysics`, `CursorState` | `:core:engine` (pure Kotlin) | L-10, L-11. Immutable state, a step function of (state, held keys, frame time) |
| Cursor frame driver and overlay | `:feature:browser` | L-10, L-12. `Choreographer` only while moving; overlay layer above the WebView |
| Pointer injection | `:engine:webview` (dispatch) called by `InputController` | L-13 as decided by I-2; clicks are one press/release pair; synthesized events never re-enter `InputController` |
| Mode preference and HUD menu item | `:core:engine`, `:core:data`, `:feature:browser` | L-9; Part 1 ships Cursor and Scroll; the Focus value is added in Part 2 |
| Real-mouse handling, auto-hide | `:feature:browser` | L-14, L-15 |
| Edge scroll, top-edge HUD, Scroll mode | `:feature:browser` | L-16 |
| Desktop user agent, viewport, default zoom | `:core:engine` (UA function), `:engine:webview` (`WebViewFactory`) | L-17. `SecurityDefaultsTest` and the readback test extend to the new settings |

### 1.3 Tests

**JVM:** `CursorPhysics` (precision phase, cubic phase, maximum speed, friction stop, diagonal, short-press step, edge clamping, 1.5 s full-width crossing, 24 dp hit with short presses); auto-hide timing on virtual time; user-agent builder table; mode preference round trip.

**Instrumented (API 36):**

| Test | What the user would see |
|---|---|
| T-26 | A page opens with the cursor visible in the centre; holding RIGHT moves it right and it stops inside the safe area |
| T-27 | OK clicks the 24 × 24 px close button reached with short presses (pointer page) and the page records exactly one click at the right place |
| T-28 | OK on a text field opens the on-screen keyboard; typed text and Enter submit (W1.2 lesson) |
| T-29 | After 3.5 s idle the cursor is hidden; the next DPAD key shows it at the same position and the page receives no key |
| T-30 | A real mouse event (`adb shell input mouse`) hides the virtual cursor at once; never two cursors |
| T-31 | Holding DOWN at the bottom edge reaches the end of a long page within a time budget; the inner scroll box scrolls when the cursor is over it |
| T-32 | UP at the top edge on a page at the top shows the HUD with focus on Back |
| T-33 | The viewport page shows about 1280 CSS px with and without the viewport meta tag; the request carries the desktop user agent |
| T-34 | FR-56 still shows its message for `accounts.google.com` with the desktop user agent (local redirect test, as in W1.3) |
| T-35 | Frame pacing while holding the cursor for 3 s: report janky-frame percentage from `dumpsys gfxinfo`; Lead sets the limit after the first run (NFR-02) |

### 1.4 Acceptance

| # | Check | Evidence class | Who |
|---|---|---|---|
| 1 | Fast job green; I-2 report and Lead confirmation on the PR | CI, emulator | Lead |
| 2 | Emulator milestone run: T-1…T-35 on API 36; API 26 as before; StrictMode clean; P5 still 0 app-UID bytes; cold start A/B within +20 % of #70 | emulator | Lead |
| 3 | **Founder on the Haier, remote only:** §1.1 steps 1–5; hit a small close button; a hover menu opens; a text field opens the keyboard; FD-14 sofa check of the cursor over a white page and over a dark video page; photos of Google results and facebook.com | physical device | Founder |

---

## Part 2: focus mode with a visible focus indication (PR 2)

Start Part 2 only after the founder has merged Part 1 and pressed Continue.

### 2.1 Goal

1. In the HUD menu the founder switches to **Focus**. The D-pad now jumps from link to link and button to button, and he **always sees which element is focused**, also on YouTube and on sites that hide their own focus (O-2, W0 L3).
2. OK opens the focused link. The choice stays after a relaunch. Switching back to Cursor works the same way.
3. If a page has no visible focusable element where the user presses, the browser switches that page to the cursor at the screen centre and shows a short label (copy for Product review).

### 2.2 What to build

- Focus mode uses the WebView's own D-pad navigation between `a`, `button`, `input` and `[tabindex]` elements (FR-03). The harness found that the emulator sometimes drops the first `DPAD_RIGHT` after the WebView gains focus (K-1); handle this **in test setup only**, as the harness did, never with a re-press in app code.
- After each D-pad key in focus mode, `PageScript` (L-18) reads the bounds of the focused element: `document.activeElement`, followed through open shadow roots; for a cross-origin iframe, the iframe's bounds. The overlay draws the L-19 indication there and follows scrolling.
- The fallback of §2.1 step 3 triggers only when no visible element is focused after a D-pad press (body, null, zero size or off screen), never on a timer.

### 2.3 Tests

| Test | What the user would see |
|---|---|
| T-36 | On a 5-link test page each link can be reached with the D-pad, and the indication covers the focused link (rect compared with the element's bounds) |
| T-37 | A page that removes the site's own focus style (`outline: none`) still shows the browser indication |
| T-38 | A focused element inside an open shadow root and one inside a cross-origin iframe get an indication |
| T-39 | A page with no focusable element: a D-pad press switches to the cursor with the label |
| T-40 | The mode choice survives a relaunch; Cursor ↔ Focus ↔ Scroll from the HUD menu; Back behaviour unchanged (T-2, T-13) |
| T-41 | Source policy: only `PageScript` calls `evaluateJavascript` (fail-first fixture); invalid or oversized script results are ignored (JVM) |

### 2.4 Acceptance

| # | Check | Evidence class | Who |
|---|---|---|---|
| 1 | Fast job green | CI | Lead |
| 2 | Emulator milestone run: all earlier tests plus T-36…T-41 | emulator | Lead |
| 3 | **Founder on the Haier:** focus mode on YouTube, Google results and one news site; the FR-03 link-to-link sofa check (baseline §4: identify the focused element within 1 s at about 3 m, also over a white page); photos | physical device | Founder |

---

## Part 3: fullscreen media keys, link menu, key normalisation and typing help (PR 3)

Start Part 3 only after the founder has merged Part 2 and pressed Continue.

### 3.1 Goal

1. **Fullscreen video (FR-14b):** on YouTube and on a plain `<video>` page in fullscreen, OK pauses and resumes with "Paused" / "Playing"; Left/Right jump −10 s / +10 s with "−10s" / "+10s"; holding Right moves one step only; Back leaves fullscreen and the video continues in the page.
2. **Link menu (FR-06):** long OK on a link (under the cursor or focused) opens a small menu with **Copy link address**. Tab and download items stay hidden until their phases. Long OK anywhere else still toggles the HUD menu (H-1).
3. **Remote keys (FR-05):** `DPAD_CENTER`, `ENTER`, `NUMPAD_ENTER` and `BUTTON_A` all select; media keys work in fullscreen; nothing depends on a Menu key.
4. **Less typing (FR-41):**
   - **Address helpers:** when the Home search field or the HUD address field has the keyboard, a row of large keys inserts `www.`, `.com`, `.pk`, `https://` and `/` (copy and list for Product review).
   - **Shortcuts:** a keyword in the search field opens a site or a site search, for example `yt cats` → YouTube search for "cats". A short built-in list (for Product review) plus the user's own shortcuts in Settings.
   - **Snippets:** in Settings → Snippets the user saves short texts (for example an e-mail address) once. On a focused web text field, the HUD menu offers **Insert snippet**. The settings screen says plainly "Do not save passwords here"; snippets stay in app-private storage.
   - Search suggestions stay in W5–7, as planned.

### 3.2 Rules

- **FR-14b** as written in TECH_SPEC v1.3.4: focus goes to the custom view's focusable content, not the wrapper; one action per press and key repeats consumed; if the page has no controllable media element, exactly one native DOWN/UP pair is replayed to the page and the label "No video control" is shown. Media actions go through `PageScript` (L-18). The basic paired `onShowCustomView` / `onHideCustomView` comes forward from FR-22 (§9.2 T-3): system UI hidden and `FLAG_KEEP_SCREEN_ON` while fullscreen; the rest of FR-22 stays in W10–12. `back10.svg` and `fwd10.svg` contain `<text>`: draw their labels as string resources, not as text in a vector.
- **Snippet insertion without JavaScript text injection (FR-41):** insert by native key events (`KeyCharacterMap` events dispatched to the WebView, as the cursor click is native input). Characters that have no key mapping are inserted through the clipboard and a native paste key, and the clipboard is restored afterwards. Prove both paths on a test page; if neither works for a character class, list it in the PR as a limit. **Never** use `evaluateJavascript` to set a field value.
- **Link detection** for the context menu uses the WebView's own hit test at the cursor or focus position (`getHitTestResult` / `requestFocusNodeHref`) as proven on the pointer page; if it is unreliable, report the evidence and ask the Lead before using page script.
- **FR-41 measurement (P6, A-33):** before Part 3's typing help is switched on, the founder times the baseline (P6 protocol: search box, login-like field, long comment field) on the Haier with the Part 2 build. The 5-user comparison (target ≥30 % lower median time) is planned with the founder; until it is run its status is **NOT TESTED**, and it does not block the Part 3 merge.

### 3.3 Tests

| Test | What the user would see |
|---|---|
| T-42 | Fullscreen `<video>` page: OK toggles play/pause with the label; Left/Right seek ±10 s clamped to the length; a held key moves one step; Back leaves fullscreen and playback continues |
| T-43 | A fullscreen page without a usable video receives exactly one DOWN/UP and shows "No video control" |
| T-44 | Long OK on a link opens the link menu with focus on Copy link address; the clipboard gets the absolute URL; Back closes the menu and keeps the page |
| T-45 | Long OK away from links still toggles the HUD menu (H-1 unchanged) |
| T-46 | Each select key (`DPAD_CENTER`, `ENTER`, `NUMPAD_ENTER`, `BUTTON_A`) activates the element under the cursor and the focused element in focus mode; Fire TV key codes in the JVM table (L-20) |
| T-47 | Address helper keys insert their text at the caret; a shortcut keyword opens the expected local test URL |
| T-48 | Insert snippet fills a focused web text field with ASCII and non-ASCII text, with no `evaluateJavascript` call (source policy) |

### 3.4 Acceptance

| # | Check | Evidence class | Who |
|---|---|---|---|
| 1 | Fast job green | CI | Lead |
| 2 | Emulator milestone run: all earlier tests plus T-42…T-48; P5 still 0 app-UID bytes | emulator | Lead |
| 3 | **Founder on the Haier:** §3.1 steps 1–4 on YouTube fullscreen, a link menu on a news site, address helpers and a shortcut on Home, a snippet in a web form; P6 baseline timing recorded (§3.2) | physical device | Founder |

---

## 4. Out of scope (do not build in W3–4)

- Per-site profiles, remembered zoom and the site settings screen (FR-33 W5–7), tabs, history, bookmarks and search suggestions: **W5–7**.
- Context-menu items for tabs and downloads: hidden until W5–7 and W13–14.
- The rest of FR-22 (media session, picture-in-picture is not available on TV anyway), inline-video detection for the 1.5 s cursor hide: W10–12.
- A custom keyboard (IME) and a phone remote: P1 (v1.1).
- Fire TV device checks (FD-21).

## 5. How to work

1. Small Conventional Commits in English. Fail-first: every new rule and every bug fix starts with a test that fails.
2. Part 1 order: I-2 test pages and report → Lead confirmation → `CursorPhysics` → overlay and frame driver → injection → auto-hide and real mouse → edges and Scroll mode → desktop user agent and viewport → tests and CI → README.
3. When the fast job is green, ask the founder to tell the Lead that an emulator run is needed. After a failure, state the cause before asking for another run; never re-run blindly.
4. Statuses: PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED, each with its evidence class. Never claim a run that did not happen.
5. List every pinned version change, every new dependency (none is pre-approved in W3–4) and every rule exception in the PR. List every new string under "Copy for Product review".
6. After each part's completion report, stop and wait for the merge. After Part 3, stop. Do not start W5–7.
