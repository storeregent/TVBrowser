# Engineering Standards (W1 onward)

> **Status: v1.0, approved by the founder on 2026-12-05; binding from W1.1. §11 proposals P-1…P-12 approved; TECH_SPEC amendment pending (Tech agent).**
> Decision record: `reports/project-audit/FOUNDER_DECISIONS.md` (Engineering Standards row and FD-13, 2026-12-05; added by PR #56).
> Author: Expert Agent (Task B, `reports/W1/briefs/EXPERT_AGENT_BRIEF.md`), 2026-12-05.
> Evidence base: `reports/expert-review/CODE_REVIEW_2026-12.md` (findings `CR-xx`), `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` §3 (lessons L1–L10), `docs/technical/TECH_SPEC_v1.3.md`.

## 0. Purpose and how to use this document

This is the **checkable bar for every W1+ pull request** that adds or changes production code (`app/` and the modules of TECH_SPEC v1.3 §3.2), build files or CI. The frozen W0 harness (`prototype/w0-harness/`) is out of scope.

- Every rule has an ID (`ES-…`) and a **Check** column:
  - **CI**: enforced automatically; the PR cannot merge while it fails.
  - **Review**: checked by the Lead with the Definition of Done (§10).
  - **CI (proposed)**: the check comes from a §11 proposal. The proposals were approved on 2026-12-05; each check becomes a CI check when it is implemented (the W1.1 brief covers the build/CI ones) and is checked in Review until then.
- **Precedence.** `AGENTS.md` and TECH_SPEC v1.3 win over this document. This document does not restate or change the architecture, the security table or the test strategy; it points to them and adds the checks that make them enforceable. Anything here that changes TECH_SPEC is listed in §11 "Proposals for TECH_SPEC"; the founder approved all of them on 2026-12-05, and they take effect in TECH_SPEC through the Tech agent's amendment.
- **Exceptions.** A rule may be broken only with a written reason in the PR description and the Lead's explicit approval in the PR. Suppressions in code carry the reason next to them (for example `@Suppress("X") // reason`).

---

## 1. Kotlin style and static analysis

| ID | Rule | Check |
|---|---|---|
| ES-1.1 | Code follows the official Kotlin style (`kotlin.code.style=official`). Formatting is enforced by **ktlint** through detekt's `formatting` rule set (one plugin; no separate ktlint Gradle plugin; §13 answer 2). An `.editorconfig` is committed at the repository root. | CI (proposed, P-1) |
| ES-1.2 | **detekt** runs on every module with a committed `config/detekt/detekt.yml`. The config starts from the default rule set with `buildUponDefaultConfig = true`; any rule turned off is turned off in the committed file with a comment. A detekt baseline is allowed only for the initial import and only shrinks. | CI (proposed, P-1) |
| ES-1.3 | **Android Lint:** `warningsAsErrors = true`, `abortOnError = true`, `checkDependencies = true`, committed `lint.xml`. A `lint-baseline.xml` may hold only issues in third-party code or platform issues that cannot be fixed; each entry is approved by the Lead. Lint runs on `debug` and on `releaseLike` (no `checkReleaseBuilds = false`). | CI (proposed, P-1) |
| ES-1.4 | **Kotlin compiler:** `allWarningsAsErrors = true` in every module. Deprecated APIs are replaced, not suppressed, unless no replacement exists at minSdk 26 (then `@Suppress("DEPRECATION") // reason`). | CI (proposed, P-1) |
| ES-1.5 | **No `!!` in production code** without a justification: detekt `UnsafeCallOnNullableType` is active, and every suppression states the invariant (`@Suppress("UnsafeCallOnNullableType") // INVARIANT: …`). Prefer `requireNotNull(x) { "why" }`, `checkNotNull`, or a smart cast. Test code may use `!!`. | CI (proposed, P-1) + Review |
| ES-1.6 | No magic numbers for key codes, timeouts or limits: use `KeyEvent.KEYCODE_*` and named constants in one place per concern (CR-25). | Review (detekt `MagicNumber` if enabled) |
| ES-1.7 | Size limits as a smell detector: detekt `LargeClass`, `LongMethod`, `ComplexMethod`/`CyclomaticComplexMethod` stay at their defaults. A class that crosses them is split along the TECH_SPEC §3.4 owners, not suppressed (CR-20, L9). | CI (proposed, P-1) |
| ES-1.8 | Comments explain *why*. A comment or KDoc that is no longer true is a defect (CR-26). KDoc links must resolve. | Review |

## 2. Architecture

The architecture is **TECH_SPEC v1.3 §3** (modules §3.2, dependency rules §3.3, single owners §3.4, Back model §3.5, build configuration §3.6). This document does not restate or change it.

| ID | Rule | Check |
|---|---|---|
| ES-2.1 | A PR that adds a module updates the §3.2 table in the same PR (TECH_SPEC §3.2). | Review |
| ES-2.2 | §3.3 rule 1 (webkit imports only in `:engine:webview`) is enforced by the CI source check required by §3.3. | CI |
| ES-2.3 | Only the §3.4 owners do what §3.4 assigns to them (timers, renderer recovery, WebView creation, tab model, key mapping, Back callbacks). A PR that needs a second owner proposes a TECH_SPEC change first. | Review |
| ES-2.4 | No harness code is copied into production without a rewrite and tests (L9). If a harness pattern is reused (see `CODE_REVIEW_2026-12.md` §4), the PR names the harness file it learned from. | Review |
| ES-2.5 | No reflection on hidden or private APIs (§3.3 rule 6). `getDeclaredMethod`, `getMethod`, `getDeclaredField` and `setAccessible` do not appear in production sources (CR-23). | CI (proposed, P-9) |

## 3. Coroutines and threading

| ID | Rule | Check |
|---|---|---|
| ES-3.1 | **Structured concurrency.** Every coroutine runs in a scope with an owner and a lifetime: `viewModelScope`, `lifecycleScope`/`repeatOnLifecycle`, or an injected application `CoroutineScope` owned by a named `@Singleton`. **No `GlobalScope`.** No `runBlocking` in production code. | CI (proposed, P-9) |
| ES-3.2 | **Injected dispatchers.** Classes receive dispatchers through DI (for example a `@IoDispatcher` qualifier) and never reference `Dispatchers.IO`/`Default` directly, so tests can use `StandardTestDispatcher`. `Dispatchers.Main` is used only in the UI layer and in `:engine:webview`. | Review (detekt `InjectDispatcher` if available in the chosen detekt version) |
| ES-3.3 | **No main-thread disk or network I/O** (TECH_SPEC §3.3 rule 5). Asset reads, file reads, `SharedPreferences`/DataStore reads and log flushes happen off the main thread, including at startup and in `onStop` (CR-12). | Debug StrictMode (P-3) + Review |
| ES-3.4 | **WebView calls only on the main thread** (TECH_SPEC §3.3 rule 5). Callbacks that WebView delivers on other threads (`shouldInterceptRequest`, Service Worker clients) never read or write state owned by the UI thread; they read an immutable snapshot or post an event to the owner (CR-10). | Review + test (§6) |
| ES-3.5 | Shared mutable state accessed from more than one thread is either confined (one thread), immutable, or protected (`Mutex`, atomics, `@Volatile` for a single flag). The KDoc of such a class states its threading model. | Review |
| ES-3.6 | Delayed work is cancellable and tied to a lifetime: a coroutine in an owned scope, or a single owned `Handler` whose callbacks are removed in teardown. No fire-and-forget `Handler(...).postDelayed` (CR-13). | Review |
| ES-3.7 | `runCatching`/`catch (e: Exception)` never wraps a suspend call without rethrowing `CancellationException` (CR-22). | Review (detekt `SwallowedException`/`TooGenericExceptionCaught`) |
| ES-3.8 | Durations and windows use a monotonic clock (`SystemClock.elapsedRealtime()` / `System.nanoTime()`), never the wall clock; the clock is injectable for tests (CR-17). | Review |

## 4. WebView rules

The WebView rules are **TECH_SPEC v1.3 §3.4** (`WebViewProcessOwner`, `WebViewFactory`), **§3.5** (Back) and **§5 / §5.1** (security baseline and defaults table, `SecurityDefaultsTest` plus the instrumented readback). This section adds only the checks.

| ID | Rule | Check |
|---|---|---|
| ES-4.1 | Every WebView is created by `WebViewFactory`, which applies `SecurityDefaults` (§5.1). No other code calls a `WebView(...)` constructor or changes a §5.1 setting. | Review + `SecurityDefaultsTest` |
| ES-4.2 | Only `WebViewProcessOwner` calls `pauseTimers()`/`resumeTimers()` (L1, §3.4). | CI (proposed, P-9: grep outside the owner) |
| ES-4.3 | **Teardown order** for a WebView: detach from its parent → `stopLoading()` → optional `saveState` → `clearHistory()` → `destroy()`; nothing touches the instance afterwards, and every map that references it is cleared first. (Pattern verified in the harness, `WebViewPool.kt:420-453`.) | Review + instrumented test |
| ES-4.4 | No `addJavascriptInterface` (§5). Page↔app messages use `WebMessageListener` with an origin allow-list (AU-C25 open) (CR-04). | CI (proposed, P-9) |
| ES-4.5 | No `KEYCODE_BACK` handling and no `onBackPressed()` override; Back is the §3.5 callback stack with `isEnabled` derived from `UiState` (CR-14). | CI (proposed, P-9) |
| ES-4.6 | URL entry follows §5.1 "Address bar": only `http`/`https`; refused schemes have negative unit tests; `chrome://` test URLs only in `debug` (CR-03). | Unit test |
| ES-4.7 | `onReceivedSslError` always cancels; `onRenderProcessGone` is always handled by `WebViewProcessOwner` and returns `true` (§5.1). | `SecurityDefaultsTest` + Review |
| ES-4.8 | No process-global WebView setting (timers, Service Worker settings, cookies, data directory suffix) is changed outside its §3.4 owner. A change is restored or failed closed on teardown (harness pattern: `ServiceWorkerProbe.abandon()`). | Review |

## 5. Error handling and logging

| ID | Rule | Check |
|---|---|---|
| ES-5.1 | **Expected failures are values:** `Result<T>` or a sealed type (`sealed interface LoadError`) at module boundaries. Exceptions are for programming errors and truly unexpected conditions. | Review |
| ES-5.2 | No silent swallowing: a caught exception is handled, mapped to a typed error, or logged with a reason. Catch-all blocks state why (CR-22). | Review (detekt `SwallowedException`, `TooGenericExceptionCaught`) |
| ES-5.3 | **Release logs carry no URLs and no PII** (no page URLs or titles, no search terms, no account or device identifiers). Logcat output in `releaseLike` and `release` is limited to warnings and errors without page data (CR-06). | Review + CI (proposed, P-7) |
| ES-5.4 | `android.util.Log` is called only inside the injected logger implementation; the rest of the code uses the logger interface, so the release logger can drop debug data. | CI (proposed, P-9) |
| ES-5.5 | The debug JSONL export (TECH_SPEC §7.5) may contain URLs and key events; it is written to app-private storage and pulled deliberately. Browsing data is never written to shared/external storage. | Review |
| ES-5.6 | Crash reports (Play vitals, ACRA `nogms`, TECH_SPEC §5.4) never attach page URLs or log tails with URLs. | Review |

## 6. Testing

The test layers, matrix and result rules are **TECH_SPEC v1.3 §7.1–§7.3** and the milestone acceptance is **§7.6**. This section adds the checks.

| ID | Rule | Check |
|---|---|---|
| ES-6.1 | **Fail-first for every fix.** A bug-fix PR adds a test that fails on the base commit and passes with the fix. The PR description shows the failing run (CI link or pasted output), or the test commit comes before the fix commit. A triaged bug is not closed without this test (CR-10). | Review |
| ES-6.2 | **Coverage for `:core:*` modules:** line coverage ≥ 80 % and branch coverage ≥ 70 % per module, measured with Gradle's built-in JaCoCo plugin (no new dependency). A PR may not lower a module's coverage by more than 1 percentage point without a stated reason. *(Numbers confirmed by the Lead, §13 answer 1.)* | CI (proposed, P-2) |
| ES-6.3 | **Instrumented acceptance per milestone.** Each §7.6 milestone has at least one `androidTest` (Compose UI test or UiAutomator) that asserts the user-visible outcome named in §7.6, run in the emulator job at each milestone acceptance and on Lead request (FD-13: PR label `run-emulator` or a manual run); API 26 at each milestone. Every push runs the fast CI job (build of both flavors, unit tests, static analysis, source/manifest checks); FD-13 replaces "API 36 emulator on every PR" in TECH_SPEC §7.2 (amendment pending). | CI (emulator job, FD-13) |
| ES-6.4 | **No sleeps as synchronisation.** Tests do not use `Thread.sleep`, `delay` with real time, shell `sleep N` or fixed waits to wait for a condition. Use `runTest` with virtual time, `advanceUntilIdle`, Compose `waitUntil { … }` with a timeout, idling resources, or a polling wait with a ceiling. Device ceilings are generous (L8: page commit took 9–17 s on the Haier; default ceiling 30 s) (CR-41, CR-43). | Review + CI (proposed, P-9: grep for `Thread.sleep` in tests) |
| ES-6.5 | **Outcome, not plumbing** (L6, §7.3). Acceptance tests assert what the user sees. Tests never assert on source-code text; source scanning exists only as the declared architecture/security CI checks (§2, P-9) (CR-40). | Review |
| ES-6.6 | **No new key-counting shell scripts** (§7.1). Shell is allowed only for orchestration and for the BLOCKED (infra) classification. | Review |
| ES-6.7 | Tests are deterministic: injected clocks, dispatchers and IDs; no dependence on the working directory (resources from the classpath); no network unless the test is about the network (CR-45). | Review |
| ES-6.8 | Tests are silent on success and fast: a JVM unit test that takes more than 1 s needs a reason. | Review |
| ES-6.9 | Fixtures and test hooks live only in test source sets (`test`, `testFixtures`, `androidTest`) or in the `debug` source set; never in `main` (§3.2, §7.1) (CR-01, CR-11). | CI (proposed, P-10: absence check on `releaseLike`) |
| ES-6.10 | Every result uses the `AGENTS.md` §6 statuses and names its evidence class (static / emulator / physical device) (§7.3). Infra loss is BLOCKED, not FAIL. | Review |

## 7. Dependencies

| ID | Rule | Check |
|---|---|---|
| ES-7.1 | **Version catalog only.** Every dependency and plugin version lives in `gradle/libs.versions.toml`. Build files contain no literal versions (CR-32). The catalog contains no unused entries. | CI (proposed, P-9: grep for `:[0-9]` coordinates in `*.gradle.kts`) |
| ES-7.2 | **Permissive licences only:** Apache-2.0, MIT, BSD-2-Clause, BSD-3-Clause, ISC (and the Android SDK / AndroidX terms). Anything else (MPL, EPL, LGPL, GPL, AGPL, SSPL, proprietary) needs founder approval before the PR. | Review |
| ES-7.3 | **No new library without a reason in the PR:** name, version, licence, approximate APK size impact (NFR-08: APK ≤ 20 MB), why it is needed, and the alternatives considered. A new major dependency needs Lead/founder approval first (`AGENTS.md` §5; TECH_SPEC §3.3 rule 7). Build-only tools (linters, CI actions) follow the same rule. | Review |
| ES-7.4 | The Gradle wrapper pins `distributionSha256Sum`; the wrapper JAR is validated in CI (CR-32). | CI |
| ES-7.5 | No dependency on a pre-release version (alpha/beta/RC) without a stated reason and a plan to move to stable. | Review |

## 8. Build and CI

| ID | Rule | Check |
|---|---|---|
| ES-8.1 | Build types and flavors exactly as TECH_SPEC §3.6 (`debug`, `releaseLike` with R8 minify and resource shrink, `release`; `gms`/`nogms`) (CR-33). | Review |
| ES-8.2 | No configuration-time side effects and no cache busting: no timestamps compiled into the APK, no external processes at configuration time; the git SHA comes from a Gradle provider/`ValueSource` or a CI environment variable (§3.6; CR-31). | Review |
| ES-8.3 | Build once per commit and variant; downstream jobs download the artifact and record its SHA-256 (§3.6; CR-61). | Review of workflow |
| ES-8.4 | Workflows declare `permissions` (read-only by default), a `concurrency` group, and `timeout-minutes` on every job; third-party actions are pinned to a full commit SHA (CR-60). | CI (proposed, P-5) |
| ES-8.5 | No gate logic in YAML: a `run:` block longer than about 15 lines, or any line longer than about 200 characters, moves into a script that is linted and tested (CR-62). | Review |
| ES-8.6 | Every emulator suite runs through the BLOCKED (infra) classifier (harness reference: `tools/ci-adb-guard.sh`); job timeouts and boot failures are reported as BLOCKED with the reason; no blind re-runs (§7.3, L7; CR-63). | Review of workflow |
| ES-8.7 | Shell scripts use `set -euo pipefail` and pass `shellcheck` at default severity. Python scripts pass `ruff` with a committed config and never use bare `assert` for gate logic (CR-44, CR-50, CR-51). | CI (proposed, P-8) |
| ES-8.8 | Artifacts and evidence are named with the PR head SHA (harness pattern, `.github/workflows/w0-harness.yml:58-62`). | Review |

## 9. Pull request rules

| ID | Rule | Check |
|---|---|---|
| ES-9.1 | **One task per PR, small PRs.** Guideline: at most about 400 changed lines of production code, excluding generated files, lock files and test data. Larger PRs are split, or the description says why they cannot be. | Review |
| ES-9.2 | **English only** in code, comments, commit messages and PR text (`AGENTS.md` §7). Founder quotes are translated and marked `(translated from Roman Urdu)`. | CI (`tools/repo/check_language.py`) + Review |
| ES-9.3 | **Conventional Commits** for commit messages and the PR title: `type(scope): summary` with `type` in `feat`, `fix`, `test`, `refactor`, `perf`, `build`, `ci`, `docs`, `chore`; imperative mood; summary ≤ 72 characters. | Review (§13 answer 4) |
| ES-9.4 | The PR description follows the template below and states an **evidence class** for every claimed result. | Review |
| ES-9.5 | The author never merges their own PR and never pushes to `main` (`AGENTS.md` §7). | GitHub branch protection |
| ES-9.6 | No secrets, keystores other than the committed non-secret debug keystore (FD-10), build outputs or unexplained binaries over 1 MB (`AGENTS.md` §7). | Review (CI planned in Task C) |

### 9.1 PR description template

```markdown
## Task
<brief / assignment link and milestone (e.g. W1.2)>

## What changed
<short list of changes>

## Why
<problem, requirement IDs (FR/NFR), TECH_SPEC sections>

## Evidence
| Check | Evidence class (static / emulator / physical device) | Status (PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED) | Link or path |
|---|---|---|---|

## Tests
- Fail-first: <failing run on base, or "n/a: not a fix">
- New/changed tests: <list>
- Coverage of touched :core:* modules: <before → after>

## Dependencies
<none, or name · version · licence · APK size impact · reason · alternatives>

## Risk and rollback
<what could break, how to revert>

## Rule exceptions
<none, or ES-x.y + reason; needs Lead approval in the PR>

## Definition of Done
<paste §10 checklist, ticked>
```

## 10. Definition of Done (Lead checklist for every PR)

Copy into the PR and tick. An unticked item needs a reason.

**Scope and process**
- [ ] One task; scope matches the assignment; no unrelated changes.
- [ ] Branch per task; PR not merged by its author; no push to `main`.
- [ ] Title and commits follow Conventional Commits; all text in English (ES-9.2, ES-9.3).
- [ ] PR description uses the template (§9.1).

**Code**
- [ ] Respects TECH_SPEC §3 (modules, dependency rules, single owners, Back model); module table updated if a module was added.
- [ ] CI green: build of both flavors, unit tests, Lint (warnings as errors), Kotlin warnings as errors, detekt/ktlint, architecture checks.
- [ ] No `!!` without an invariant comment; no `GlobalScope`, `runBlocking`, `Thread.sleep`, reflection, `addJavascriptInterface`, `KEYCODE_BACK` or `onBackPressed` override in production code.
- [ ] Threading: no main-thread disk I/O; WebView on main; off-main callbacks touch no UI-owned state; dispatchers injected; delayed work cancellable.
- [ ] WebView changes go through `WebViewFactory`/`WebViewProcessOwner`; `SecurityDefaultsTest` and the readback test still pass.
- [ ] Error handling uses `Result`/sealed types for expected failures; nothing swallowed silently.
- [ ] No URLs or PII in release logs or crash reports.
- [ ] Comments and KDoc are still true.

**Tests**
- [ ] Fix PRs: fail-first evidence present.
- [ ] New logic has JVM unit tests; `:core:*` coverage meets the target and did not drop by more than 1 point.
- [ ] Milestone PRs (and PRs where the Lead requests it): the emulator job ran (FD-13: label `run-emulator` or a manual run) and the instrumented acceptance test asserts the user-visible outcome (§7.6); API 26 also ran at the milestone.
- [ ] No sleeps as synchronisation; no source-text assertions; fixtures only in test or debug source sets.
- [ ] Every result has an `AGENTS.md` §6 status and an evidence class; infra loss reported as BLOCKED.

**Dependencies, build and CI**
- [ ] Versions only in the version catalog; any new dependency justified (licence, size, reason) and approved where required.
- [ ] No timestamps or configuration-time side effects in the build; no double build in CI.
- [ ] Workflow changes keep `permissions`, `concurrency`, timeouts and SHA-pinned third-party actions.
- [ ] No secrets, build outputs or unexplained binaries over 1 MB.

**Documentation**
- [ ] README / TECH_SPEC references updated where the PR changes behaviour that they describe (TECH_SPEC changes only through its owner).

---

## 11. Proposals for TECH_SPEC

These items change or extend TECH_SPEC v1.3. **The founder approved P-1…P-12 on 2026-12-05** (`reports/project-audit/FOUNDER_DECISIONS.md`). This document does not edit TECH_SPEC; the Tech agent records them in a TECH_SPEC amendment (pending).

| ID | Proposal | TECH_SPEC section | Reason (finding) | New dependency? |
|---|---|---|---|---|
| P-1 | Add static analysis to the "CI checks from W1.1": detekt with a committed config, ktlint formatting, Android Lint with `warningsAsErrors`, Kotlin `allWarningsAsErrors`. Approve detekt (Apache-2.0) and ktlint (MIT) as build-only tools under §3.3 rule 7. | §3.6 CI checks; §3.3 rule 7 | CR-30, CR-21, CR-27 | Yes, build-only (detekt Gradle plugin; ktlint through detekt `formatting`, §13 answer 2). Licences to be confirmed in the W1.1 PR. |
| P-2 | Add a coverage gate for `:core:*` (line ≥ 80 %, branch ≥ 70 %, no drop > 1 point per PR) using Gradle's built-in JaCoCo plugin. | §3.6 CI checks; §7.1 | CR-42 | No (JaCoCo ships with Gradle) |
| P-3 | Extend §3.3 rule 5: in `debug`, StrictMode thread policy `detectAll()` (or at least disk reads, disk writes, network, custom slow calls) and VM policy `detectLeakedClosableObjects`, `detectActivityLeaks`, `detectLeakedRegistrationObjects`, all with `penaltyLog`; instrumented CI runs fail on StrictMode violations from the app package. | §3.3 rule 5 | CR-12 (the harness detected only writes and missed every read) | No |
| P-4 | State which configuration changes the single Activity handles itself (`android:configChanges`) and require one instrumented test per handled change (at least `keyboard`, `keyboardHidden`, `navigation`, `uiMode`, `screenSize`, `smallestScreenSize`, `screenLayout`, `density`, `fontScale`, `locale`, `layoutDirection`), asserting that fullscreen video and the WebView survive. | §3.4 / §3.6 (or FR-14) | CR-15, A-01 | No |
| P-5 | CI hardening as a §3.6 rule: top-level `permissions: contents: read`; a `concurrency` group with `cancel-in-progress` for PRs; `timeout-minutes` on every job; third-party actions pinned to full commit SHAs; build once and reuse the artifact (already stated); every emulator suite and job timeout classified BLOCKED vs FAIL. | §3.6; §7.3 | CR-60, CR-61, CR-63 | No |
| P-6 | Record the cleartext decision: an explicit `network_security_config.xml` (cleartext allowed for page loads so `http://` sites open with the "Not secure" indicator; the app's own code makes no network calls, NFR-11), plus a §5.1 row and a readback test. Whether WebView applies the app's cleartext setting on every API level from 26 is UNVERIFIED and should be checked in W1.2. | §5, §5.1 | CR-05 | No |
| P-7 | Add a release-logging rule to §5.4: no URLs, page titles, search terms or identifiers in `releaseLike`/`release` logs or crash reports; logcat in release limited to warnings and errors; the debug JSONL export (§7.5) is the only log that may carry URLs. | §5.4; §7.5 | CR-06 | No |
| P-8 | For the remaining Python and shell tooling only (for example `tools/repo/`): `ruff` with a committed config and `shellcheck` at default severity as CI steps. | §3.6 or §7.1 | CR-44, CR-50, CR-51, CR-53 | Yes, CI-only (ruff, MIT; shellcheck, GPL-3.0 as a CI tool, not linked or shipped; approved 2026-12-05) |
| P-9 | Extend the existing §3.3 source check (no new dependency, same Gradle/grep task) with: no `addJavascriptInterface`; no `KEYCODE_BACK` and no `onBackPressed` override; no `GlobalScope`, `runBlocking` or `Thread.sleep` in `main` sources; no `getDeclaredMethod`/`getMethod`/`getDeclaredField`/`setAccessible` in `main`; `pauseTimers`/`resumeTimers` only in `WebViewProcessOwner`; `android.util.Log` only in the logger implementation; no literal versions in `*.gradle.kts`. | §3.3 rule 1 (check); §3.6 | CR-01, CR-04, CR-11, CR-14, CR-23, CR-32; L1 | No |
| P-10 | Add to §5: exported components never forward extras blindly and never execute test hooks; external intents are parsed into an allow-listed model. Add a §3.6 CI check that the `releaseLike` APK contains no debug hook or fixture classes (harness pattern: the `DEBUG_P1_CLOCK` absence check). | §5; §3.6 | CR-01, CR-11 | No |
| P-11 | State in FR-43 / §3.4 that the crash-loop window (≤ 2 per 60 s) is measured with `elapsedRealtime`, not the wall clock. | §3.4 (2) / FR-43 | CR-17 | No |
| P-12 | Pin the Gradle distribution (`distributionSha256Sum`) and decide whether to adopt Gradle dependency verification (`gradle/verification-metadata.xml`). | §3.6 | CR-32 | No |

---

## 12. Traceability: standards ← review findings

| Standard | Findings in `CODE_REVIEW_2026-12.md` | W0 lesson |
|---|---|---|
| ES-1.x static analysis | CR-21, CR-24, CR-25, CR-26, CR-27, CR-28, CR-30 | L9 |
| ES-2.x architecture | CR-16, CR-20, CR-23 | L5, L9 |
| ES-3.x coroutines and threading | CR-10, CR-12, CR-13, CR-17, CR-18, CR-22 | — |
| ES-4.x WebView | CR-02, CR-03, CR-04, CR-09, CR-14 | L1, L2 |
| ES-5.x errors and logging | CR-06, CR-22 | L8 |
| ES-6.x testing | CR-10, CR-11, CR-40, CR-41, CR-42, CR-43, CR-45 | L6, L7, L8 |
| ES-7.x dependencies | CR-32, CR-34 | — |
| ES-8.x build and CI | CR-31, CR-33, CR-44, CR-50, CR-51, CR-60–CR-66 | L7 |
| ES-9.x PR rules | — | — |
| §11 proposals | see the table | — |

## 13. Lead answers (resolved)

Answered by the Lead on PR #55 (2026-12-05) and approved by the founder with this document (2026-12-05).

| # | Question | Answer | Status |
|---|---|---|---|
| 1 | Coverage numbers in ES-6.2 | 80 % line / 70 % branch for `:core:*`: confirmed. | Resolved |
| 2 | ktlint through detekt `formatting` or the separate ktlint Gradle plugin | ktlint through detekt `formatting` (one plugin, not both). ES-1.1 and P-1 apply this. | Resolved |
| 3 | PR size guideline | About 400 lines of production code per PR: confirmed (ES-9.1). | Resolved |
| 4 | Conventional Commits: CI check or review item | Review item, not a CI check (ES-9.3). | Resolved |
