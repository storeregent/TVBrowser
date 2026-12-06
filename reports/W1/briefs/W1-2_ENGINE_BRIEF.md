# W1.2 Brief: Engine (one live WebView)

| Field | Value |
|---|---|
| Issued by | Lead orchestrator, 2026-12-06 |
| Assignee | Android Builder agent: **one new session from the latest `main`** (W1.1 is merged as `cc7ba2f`) |
| Authority | D-4 approved 2026-12-05. W1.1 accepted and merged (#59). `reports/W1/W1_START_PLAN.md` row "W1.2 Engine". FD-6, FD-7, FD-12, FD-13, FD-15 (`reports/project-audit/FOUNDER_DECISIONS.md`) |
| Binding inputs | `AGENTS.md` · `docs/technical/TECH_SPEC_v1.3.md`: FR-12, FR-13, FR-43, NFR-03, NFR-10, NFR-11, NFR-12, §3.2–§3.5, §5 (all of it), §7 · `docs/technical/ENGINEERING_STANDARDS.md` · this brief |
| Read before you start | `reports/expert-review/external-2026-12/LEAD_TRIAGE.md` §1 (findings A-01…A-13 about the W0 harness) · `reports/expert-review/CODE_REVIEW_2026-12.md` findings CR-01, CR-10, CR-20, CR-22 · W0 lessons L1, L5, L8 in `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` |
| Reference only | `prototype/w0-harness/` (frozen). It shows what goes wrong (`WebViewPool.kt`, `UrlNormalizer.kt`, `TabPersistence.kt`). Learn from it; never copy it (L9, ES-2.4) |
| Budget | About 1 day and 6–8 CI runs. If you need more, stop and report why. Do not cut a test to stay inside the budget |
| Output | **One PR from your branch. Do not merge.** The PR description cites this brief (`reports/W1/briefs/W1-2_ENGINE_BRIEF.md`) and uses the `ENGINEERING_STANDARDS.md` §9.1 template. Finish with the `AGENTS.md` §9 completion report |
| Merge condition | **FD-12:** the founder's human expert review of TECH_SPEC §3 and the W1.1 PR happens **before W1.2 merges**. You can build and open the PR now; the founder merges only after FD-12 is done or explicitly waived **Update 2026-12-06:** met through FD-17 (`reports/W1/evidence/W1.1/FD12_REVIEW.md`) |

---

## 1. Goal (what the founder sees on the TV)

1. The founder installs the new APK **over W1.1 without uninstalling**. Home opens as before, plus **one address field**.
2. With the remote only, the founder moves to the field, types `https://www.youtube.com` (or any `http`/`https` address) with the TV keyboard, and presses OK. **The page opens full screen** and the D-pad moves around the page.
3. Back on that page goes back in the page history. On the first page, Back shows Home. Back on Home exits (TECH_SPEC §3.5 cases 1 and 2).
4. **Debug build:** the founder types `chrome://crash`. The last real page **reloads by itself, and the app stays open**. A small diagnostics strip shows `Renderer crashes recovered: 1` (founder takes a photo).
5. **L1 regression:** while a YouTube video plays, the founder presses Back until the app exits, relaunches it, opens YouTube again and starts a video. **It plays.**
6. While a video plays, the founder presses the TV Home button. The video stops. On return, the page responds to the remote (FR-12 acceptance 2).

No search engine, no HUD, no first-run screen and no error-screen design in W1.2 (see §5).

## 2. Files you own (and files you must not touch)

**You may create or modify:**
- `app/`, `core/engine/`, `core/ui/`, `engine/webview/`, `feature/browser/` (main, test, testFixtures, androidTest and debug source sets).
- `build-logic/`, `gradle/libs.versions.toml`, root Gradle files.
- `config/` (detekt, lint, permissions, `config/ci/`, test fixtures).
- `.github/workflows/android.yml`.
- `README.md`: only the parts that W1.2 changes (what the app does now, the diagnostics strip, how to run the crash test).
- Evidence: `reports/W1/evidence/W1.2/`.

**Do not touch:** `prototype/`, `.github/workflows/w0-harness.yml`, `.github/workflows/repo-hygiene.yml`, `tools/repo/`, `docs/`, `AGENTS.md`, and `reports/` outside your evidence folder. **No new module** (the §3.2 table stays as it is). If you need a change outside your files, stop and ask the Lead (`AGENTS.md` §8).

**No new dependency** unless it is already in `libs.versions.toml` or is an AndroidX artifact from a family that is already there (for example `androidx.lifecycle:lifecycle-process`). Anything else (MockWebServer, Macrobenchmark, screenshot tools): stop and ask.

## 3. Lessons that must not come back (dossier and code review)

The W0 harness had these problems. Each row needs **proof in the PR**: a test, or a source-policy rule with a fail-first fixture (ES-6.1).

| # | Do not repeat | What W1.2 does instead | Proof |
|---|---|---|---|
| M-1 (A-01, CR-01) | The exported launcher forwards intent extras to debug hooks | `MainActivity` still reads **no** intent extras. Test hooks are reached only from instrumentation code (androidTest calling debug-source-set classes), **never** through an intent | New source-policy rule: no `getStringExtra`, `getIntExtra`, `getBooleanExtra`, `getExtras`, `intent.extras` in `main` sources (fail-first fixture). It will be relaxed only when FR-51 adds an allow-listed intent parser |
| M-2 (A-02) | WebView security settings never configured | Every WebView comes from `WebViewFactory`, which applies the **whole** TECH_SPEC §5.1 table from `SecurityDefaults` | `SecurityDefaultsTest` (JVM, both flavors) **and** the instrumented readback test (§4.4) |
| M-3 (A-03) | The address bar accepts `file://` and `data:` | `UrlPolicy` in `:core:engine` (pure Kotlin) allows `http` and `https` only. `file:`, `content:`, `javascript:`, `data:`, `intent:`, `about:` and anything else are refused with a message. `chrome://` test URLs are allowed **only** when the debug flag is on | Table-driven JVM test with at least 30 inputs, including upper-case schemes, leading spaces, `JaVaScRiPt:`, `file:///sdcard`, an IPv6 host and an IDN host. A test proves that `chrome://crash` is refused in `releaseLike` |
| M-4 (A-04, CR-10) | A WebView worker thread reads a map that the UI thread writes | **Do not override `shouldInterceptRequest` in W1.2** (ad-block comes in W8–9). All WebView callbacks you use run on the main thread. State shared across threads is immutable or goes through a `StateFlow` | Code review. Name every callback that you override in the PR |
| M-5 (A-05, A-06) | God classes; a global mutable `object AppState` | Single owners as in TECH_SPEC §3.4. No class over about 300 lines. No mutable top-level `object` | detekt (`LargeClass`, `LongMethod`) stays on with default limits or stricter |
| M-6 (A-07, A-09) | `Thread.sleep` in app code; sleep-based tests | No sleeps anywhere: not in `main`, not in tests, not in CI scripts. Wait for a condition with a timeout (Compose `waitUntil`, polling with a deadline) | The existing source-policy rule, extended to `androidTest` and `test` (fail-first fixture) |
| M-7 (A-08, P-7) | URLs in logcat in every build | One logger (interface in `:core:engine`, Android implementation in a `logging` package). In `releaseLike`/`release` it writes warnings and errors only, and **drops URLs, titles and search text**. Only the debug JSONL file may contain URLs | JVM test: the release logger drops a URL passed as a sensitive field |
| M-8 (A-08) | Tab state and logs on external storage | App-private storage only (`filesDir` / `noBackupFilesDir`), always off the main thread | New source-policy rule: no `getExternalFilesDir`, `getExternalCacheDir`, `getExternalStorageDirectory`, `getExternalStoragePublicDirectory` in `main` (fail-first fixture) |
| M-9 (L1) | `pauseTimers()` on exit, never resumed after relaunch, so YouTube stops playing | Only `WebViewProcessOwner` calls `pauseTimers()`/`resumeTimers()`, driven by foreground/background. A relaunch always resumes | Instrumented test (§4.6, test T-5) plus the founder's YouTube check |

## 4. What to build

### 4.1 Engine and owners (TECH_SPEC §3.4)

| Piece | Module | Rule |
|---|---|---|
| `SecurityDefaults` | `:core:engine` | Pure-Kotlin data per flavor and build type: every row of §5.1, including Safe Browsing (`gms` true, `nogms` false), web-contents debugging (debug only) and third-party cookies off. `:app` provides the right instance through Hilt |
| `UrlPolicy` | `:core:engine` | Pure Kotlin. Input text → `Allowed(url)` or `Refused(reason)`. Bare words (no scheme and no dot) → `Refused(NeedsAddress)`, **not** a search. FD-15: the user picks the search engine on first launch (W1.3), so W1.2 must not preselect one. Bare host names like `example.com` → `https://example.com` |
| `NavMirror` | `:core:engine` | In-memory copy of the back/forward list, updated from `doUpdateVisitedHistory` (FR-13 W1–2). **It never drives navigation** (§3.5). It never stores a `chrome://` URL as the last real URL, so a crash reload cannot loop |
| `CrashLoopGuard` | `:core:engine` | At most 2 recoveries in a sliding 60 s window. Time comes from an injected monotonic clock (`elapsedRealtime` in the app, a fake clock in tests), never the wall clock (P-11) |
| `WebViewFactory` | `:engine:webview` | The only place that constructs a WebView. Applies `SecurityDefaults` and the third-party cookie setting, and uses `WebViewFeature.isFeatureSupported` for every optional API (NFR-12) |
| `WebViewProcessOwner` (`@Singleton`) | `:engine:webview` | (1) The only caller of `pauseTimers()`/`resumeTimers()`. Pick Activity `onStart`/`onStop` or `ProcessLifecycleOwner`, and state the choice and the reason in the PR. (2) Handles `onRenderProcessGone` for every WebView: remove it from its parent, destroy it, clear references, ask the factory for a new one, reload the last real URL from `NavMirror`, and **return `true`**. Applies `CrashLoopGuard`; the 3rd crash in the window shows an error message that the D-pad can dismiss. Counts recoveries for the diagnostics strip. (3) The WebView version guard (§4.3) |
| `SystemWebViewEngine` | `:engine:webview` | Implements `BrowserEngine` with real bodies. Maps WebView callbacks to `EngineEvent`s on the main thread. Exactly **1 live WebView** (X-2) |
| `EngineSurface` implementation | `:engine:webview` | Shows the WebView through `AndroidView`. A recomposition or a configuration change never recreates or reparents the WebView (P-4) |

**WebView lifetime:**
- Create the WebView **lazily on the first navigation**, not on Home. This keeps cold start fast and the first launch free of WebView traffic (NFR-03, NFR-11).
- The WebView never outlives its Activity. When the Activity finishes (Back on Home), tear down in the documented order: remove the view, stop loading, then `destroy()`. The StrictMode VM policy (`detectActivityLeaks`) must stay clean.
- Call `reportFullyDrawn()` when Home is first drawn (NFR-03).

**`EngineEvent` / `EngineCommand`:** extend them as needed (for example `PageError`, a secure/not-secure flag, `RendererRecovered(count)`, `RecoveryLimitReached`). Keep them sealed and immutable, and update `FakeEngine` and its contract test.

### 4.2 Feature: the temporary address field and Back

- **Home** keeps the wordmark and gains **one** focusable address field (string resources; FR-53 pseudolocale-safe). OK on the remote submits. This field is **temporary**: W1.3 replaces it with the real HUD and URL/search bar, so keep it small. Do not build a focus ring (FD-14 replaced it). Use the existing `:core:ui` tokens: a brighter surface when focused.
- A refused input shows a short message on Home, for example "Type a full web address, like example.com". Use the `UrlPolicy` reason.
- **Page view:** the engine surface fills the screen. A small text label "Not secure" appears on `http://` pages. The real security chip comes with the HUD in W1.3.
- **Back** (`InputController`, `OnBackPressedDispatcher` callbacks only, FD-7). W1.2 implements TECH_SPEC §3.5 **cases 1, 2 and 4**:

  | Case | W1.2 behaviour |
  |---|---|
  | 1. Back on a page with history | `goBack()`; `isEnabled` comes from `HistoryChanged.canGoBack` |
  | 2. Back on the first page | Show Home. Back on Home exits; a relaunch shows Home |
  | 4. Renderer crash | The page reloads by itself. It is now the first page, so Back shows Home (the stated W1–2 limit) |

  Case 3 (Home → new site becomes a new root) belongs to W1.3. State in the PR what happens today; status NOT TESTED.
- **Page-initiated non-web schemes** (`intent://`, `market://`, …) in `shouldOverrideUrlLoading`: in W1.2 they are **blocked, never launched**, and a short message is shown. The confirmation dialog of §5.1 arrives in W1.3. This staging is Lead-approved; mention it in the PR.
- **`onReceivedSslError`:** always `handler.cancel()`, never proceed, no prompt. Show a plain error message. The designed error screens come in W1.3.

### 4.3 WebView missing or too old (NFR-12)

- If no WebView package is installed or enabled (`WebViewCompat.getCurrentWebViewPackage` returns null, or creation throws the documented missing-package exception), the app shows a clear message ("Android System WebView is missing or turned off") instead of crashing. Catch **only** that exception type, with a comment that cites the source.
- The minimum supported WebView major version is **one named constant**, with a comment that explains the reason (which API or feature needs it). Propose the value in the PR. Below it, the app shows "Please update Android System WebView" and creates no WebView.
- The decision ("ok / missing / too old") is pure Kotlin with a JVM test for each branch.
- **Record the WebView version of both CI emulators in the PR.** If the API 26 image is below your minimum, the API 26 run proves the "too old" screen, and the page tests run on API 36 only. Say that honestly; do not lower the minimum just to make API 26 green.

### 4.4 Security defaults (TECH_SPEC §5.1) and manifest

- `SecurityDefaultsTest` (JVM): asserts **every** §5.1 row for `gms` and `nogms`, and for debug vs release where the value differs.
- **Instrumented readback test** (API 36): creates a WebView through `WebViewFactory` and reads every value back from the real `WebSettings` and `CookieManager` getters, and the Safe Browsing state where the API allows it. Cleartext row (P-6): reads `NetworkSecurityPolicy.isCleartextTrafficPermitted()` and loads an `http://` test page that shows the "Not secure" label.
- Add `res/xml/network_security_config.xml` with `base-config cleartextTrafficPermitted="true"` (P-6). Add the manifest meta-data `android.webkit.WebView.MetricsOptOut = true` in both flavors (FD-6); prove it with the merged-manifest check or a test.
- The permission allow-list stays unchanged: `INTERNET` and `ACCESS_NETWORK_STATE` only.

### 4.5 Debug diagnostics (TECH_SPEC §7.5)

- **Debug builds only.** A small strip inside the safe area that the founder can photograph: `Build abc1234 · gms · WebView 158.0… · Renderer crashes recovered: N · App restarts: N`. Show it always in debug, or behind one remote key, but it must be reachable with the Haier remote, and it must not take focus from the page.
- A **JSONL file** of the same counters and key events (the only log that may contain URLs, P-7) in app-private storage, written off the main thread. The emulator job pulls it with `adb exec-out run-as dev.tvbrowse.browser …` and uploads it with the CI reports.
- The diagnostics code lives in the `debug` source set or behind a debug-only Hilt binding. **The existing check that proves debug classes are absent from `releaseLike` must cover it** (P-10).

### 4.6 Tests

**JVM** (`runTest`, virtual time, no sleeps; JaCoCo gate on `:core:engine` stays at line ≥ 80 % and branch ≥ 70 %):
- `UrlPolicy`, `NavMirror`, `CrashLoopGuard` (including the 61st second, and a fake clock that does not move), the version-guard decision, the logger redaction, `SecurityDefaults`;
- the reducer for Home → Page → Back, refused input, and recovery events.

**Instrumented** (Compose UI test, API 36; the test pages come from a small HTTP server on the CI host, reached from the emulator at `10.0.2.2`. This is CI tooling, not an app dependency, and it passes ruff):

| Test | What the user would see |
|---|---|
| T-1 | Type a test-page address, press OK: the page is displayed (assert page content via a debug hook, not only a callback count) |
| T-2 | Page A → link to B → Back: A is shown. Back again: Home. Back on Home: the Activity finishes |
| T-3 | `chrome://crash` (debug): the last real page is displayed again, the process is alive (same PID), and the counter is 1 |
| T-4 | Three crashes inside 60 s: the third shows the recovery-limit message, and D-pad OK dismisses it |
| T-5 | L1: a test page with a JavaScript timer. Exit with Back, relaunch, open the page: the timer advances |
| T-6 | Security readback (§4.4), including the cleartext page |
| T-7 | P-4 configuration changes: for each change the emulator can trigger (at least font scale, density, night mode, screen size), the same WebView instance shows the same page and no new page load starts. List the changes you cannot trigger as NOT TESTED, with the reason |
| T-8 | `releaseLike`: typing `chrome://crash` shows the refusal message |

**StrictMode:** WebView start-up touches the disk. The emulator job still fails on violations from the app package. If you must exempt a WebView-internal stack, make the exemption narrow, name the stack in the PR, and never exempt the app package.

**Cold start:** keep the 5× `releaseLike` measurement and report the median on API 36 and API 26. Home must not get slower than W1.1 (524 ms / 445 ms) by more than 20 %, because the WebView is created lazily.

### 4.7 CI

- The fast job is unchanged in shape: every push, the APKs as an artifact.
- The emulator job (label `run-emulator` or manual) runs T-1…T-8, the cold start and the JSONL pull, on **API 36 and API 26** for the milestone run. Infrastructure loss = BLOCKED with the reason (§7.3).
- The CI time target stays: fast job ≤ 10–12 min warm.

## 5. Out of scope (do not build)

- HUD, real URL/search bar, search engine choice, suggestions and the first-run screen (FD-15/FD-16): **W1.3**.
- Designed error screens, the FR-56 Google sign-in message, the non-web-scheme confirmation dialog, Back case 3: **W1.3**.
- Cursor mode, fullscreen video keys: W3–4.
- Room, a second WebView, process-death restore, `onTrimMemory` eviction: W5–7.
- Ad-block and `shouldInterceptRequest`: W8–9.
- New screens in the new UI style: they follow TV_UI_BASELINE v1.1, which is being written now.

## 6. Acceptance (the Lead checks; the founder checks on the TV)

| # | Check | Evidence class | Who |
|---|---|---|---|
| 1 | Fast CI job green on the final PR head; cold and warm duration reported | CI | Lead |
| 2 | Every §3 row (M-1…M-9) has its proof; every new source-policy rule has a fail-first fixture | static/CI | Lead |
| 3 | `SecurityDefaultsTest` PASS; readback T-6 PASS on API 36 | static + emulator | Lead |
| 4 | Emulator milestone run: T-1…T-8 on API 36; API 26 as described in §4.3; StrictMode clean; JSONL attached | emulator | Lead |
| 5 | Cold-start median (API 36 and API 26) within §4.6 | emulator | Lead |
| 6 | Founder on the Haier, remote only: §1 steps 1–6, plus **a photo of the diagnostics strip after `chrome://crash`** (debug APK). The `releaseLike` APK is installed over W1.1 for step 1 | physical device | Founder |
| 7 | Code meets `ENGINEERING_STANDARDS.md` §10 Definition of Done | static | Lead |

The Haier may load pages slowly (9–17 s in W0, L8). The founder waits up to 30 s before calling a step FAIL.

## 7. How to work

1. Commit order, small Conventional Commits in English:
   1. `:core:engine` pieces with their JVM tests;
   2. `WebViewFactory`, `SecurityDefaults` and the manifest changes;
   3. `WebViewProcessOwner` (timers, recovery, guard);
   4. feature: address field and Back;
   5. diagnostics (debug);
   6. instrumented tests and CI;
   7. README.
2. When the fast job is green, ask the Lead to add the `run-emulator` label for the milestone run. Use one deliberate re-run after the cause is stated, never blind re-runs.
3. Statuses: PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED, each with its evidence class. Never claim a run that did not happen.
4. List every pinned version change and every rule exception in the PR (expected: none, apart from the Lead-approved staging in §4.2).
5. Stop after the completion report. Do not start W1.3.
