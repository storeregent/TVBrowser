# W1.1 Brief — Production Skeleton

| Field | Value |
|---|---|
| Issued by | Lead orchestrator, 2026-12-05 |
| Assignee | Android Builder agent (one fresh session from the latest `main`) |
| Authority | D-4 approved 2026-12-05 (`reports/project-audit/FOUNDER_DECISIONS.md`). FD-13 (CI model) and the Engineering Standards approval, same date |
| Binding inputs | `AGENTS.md` · `docs/technical/TECH_SPEC_v1.3.md` (§3, §4.1, §5, §7) · `docs/technical/ENGINEERING_STANDARDS.md` (PR #55; if it is not merged yet, read it with `git fetch origin pull/55/head:es && git show es:docs/technical/ENGINEERING_STANDARDS.md`) · `docs/product/TV_UI_BASELINE.md` (§2, §3 tokens only) · `reports/W1/W1_START_PLAN.md` v2 |
| Reference only | `prototype/w0-harness/` (frozen). Learn from it, never copy it (L9, ES-2.4). Read `reports/expert-review/CODE_REVIEW_2026-12.md` §4 "What is good" and its findings CR-01, CR-11, CR-30, CR-31, CR-33, CR-60…CR-63 before you start |
| Budget | About 1 day and 6–8 CI runs. If you need more, stop and report why |
| Output | **One PR. Do not merge.** `AGENTS.md` §9 completion report |

---

## 1. Goal (what the founder sees)

1. The founder downloads the APK from the GitHub run, as before. It **installs on the Haier TV over the previous W1.1 build without uninstalling**, and opens an **empty Home**: the "TVBrowse" wordmark and a short placeholder line, on the `bg-base` background, inside the overscan safe area.
2. Back on Home exits the app.
3. CI is green: the fast job passes on every push, and the emulator job passes once for milestone acceptance.

**No WebView is created in W1.1.** No network call, no URL bar and no HUD. Those come in W1.2 and W1.3.

## 2. Files you own (and files you must not touch)

**You may create or modify:**
- Gradle files at the repo root: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/`, `gradlew`, `gradlew.bat`, plus an optional `build-logic/` convention-plugin build.
- The module folders: `app/`, `core/engine/`, `core/ui/`, `engine/webview/`, `feature/browser/`.
- Config: `config/` (detekt, lint and permission allow-list) and `.editorconfig`.
- `.github/workflows/android.yml` (new).
- The root `README.md` (it is empty today).
- Evidence: `reports/W1/evidence/W1.1/`.
- Delete `app/.gitkeep` once `app/` has real files.
- **`.gitignore`: exactly one line**, a negation that allows the debug keystore (§4.6).

**Do not touch:**
- `prototype/` and `.github/workflows/w0-harness.yml`;
- `docs/` (including TECH_SPEC and ENGINEERING_STANDARDS);
- `AGENTS.md` and `reports/` outside your evidence folder;
- the Expert Agent's Task C files: `.gitattributes`, `tools/repo/`, `.github/workflows/repo-hygiene.yml` and `reports/repo-hygiene/`.

If you need a change outside your files, stop and ask the Lead (`AGENTS.md` §8).

## 3. Versions

- **SDK levels (FD-5):** minSdk 26 · targetSdk 36 · compileSdk 37.
- **Starting point (verified in the harness, 2026-11-28):**
  - AGP 9.5.1 · Gradle 9.6.0 · Kotlin 2.4.21 · androidx.webkit 1.18.0 · tv-material 1.1.0;
  - with compileSdk 37: Compose BOM 2026.08.00 or later and activity 1.13.x.
- **Pinning:** use the newest **stable** versions that work together, put them **only** in `gradle/libs.versions.toml` (ES-7.1), and list them in the PR. Pin the wrapper with `distributionSha256Sum` (P-12).
- **Hilt, KSP and detekt** must match the Kotlin version. If no stable combination works with Kotlin 2.4.x, **do not switch frameworks and do not drop a check silently**. Report BLOCKED with the exact error, and propose the smallest fix (for example, the newest Kotlin version that every tool supports).

## 4. What to build

### 4.1 Project structure
- **Five modules exactly as TECH_SPEC §3.2:** `:app`, `:core:engine`, `:core:ui`, `:engine:webview`, `:feature:browser`, with the §3.3 dependency rules.
- **Shared Android/Kotlin settings** (SDK levels, Kotlin options, Lint, detekt, JaCoCo) live in **one place**: convention plugins in `build-logic/` (preferred) or one shared script. Module build files contain no copied `android {}` blocks.
- **Package root:** `dev.tvbrowse.browser`.

### 4.2 Module content for W1.1 (keep it small; W1.2/W1.3 fill it)

| Module | W1.1 content |
|---|---|
| `:core:engine` (pure Kotlin/JVM) | `BrowserEngine` interface; sealed `EngineCommand` (`LoadUrl`, `GoBack`, `Reload`) and `EngineEvent` (`PageStarted`, `PageFinished`, `HistoryChanged`, `RendererGone`); `TabManager` with exactly one in-memory tab (X-2); **`FakeEngine` in `testFixtures`**; JVM unit tests |
| `:core:ui` | TV theme from `TV_UI_BASELINE.md` §2 (type scale) and §3 (colour tokens); the safe-area padding (§1); the `EngineSurface` interface; string resources |
| `:engine:webview` | The module, its Hilt module, and a `SystemWebViewEngine` class that implements `BrowserEngine` with no-op bodies (no `TODO()` calls, which would crash at runtime). Do **not** create a WebView (W1.2 does). It is the only module allowed to depend on `androidx.webkit` (§3.3 rule 1) |
| `:feature:browser` | `BrowserViewModel` (MVI: immutable `UiState`, `Intent`s, pure reducer, `StateFlow`), `BrowserScreen` showing the empty Home, and an `InputController` that owns the Back callback stack. In W1.1 that stack is only "Home → callback disabled → system finishes" (§3.5). There is no `onBackPressed` and no `KEYCODE_BACK` (FD-7) |
| `:app` | `@HiltAndroidApp` application, single `MainActivity` (Compose, edge-to-edge-safe on targetSdk 36), DI wiring only |

### 4.3 Manifest (TECH_SPEC §4.1, W1.1 subset)
- `INTERNET` and `ACCESS_NETWORK_STATE` only.
- Leanback launcher intent, a 320×180 opaque banner (a neutral wordmark, no third-party brand), and `uses-feature touchscreen required=false`.
- The launcher Activity is the only exported component. It **does not forward extras and runs no hooks** (P-10, CR-01).
- `MainActivity` declares `android:configChanges` with at least the P-4 list (TECH_SPEC v1.3.1 §3.4). The PR states the exact list. The per-change instrumented tests need a live WebView and a fullscreen video, so they come with W1.2 (page) and W3–4 (fullscreen video), not in W1.1.
- No `network_security_config.xml` in W1.1. It arrives with the §5.1 security defaults in W1.2 (P-6).

### 4.4 Flavors and build types (TECH_SPEC §3.6)
- **Flavors:** `gms` and `nogms` (dimension `distribution`). `applicationId` = `dev.tvbrowse.browser` for both in W1.1. Two flavors cannot be installed side by side on one device, which is acceptable for W1.
- **Build types:**
  - `debug`: StrictMode with P-3 thread + VM policies and `penaltyLog`;
  - `releaseLike`: R8 minify **and** resource shrink, `debuggable=false`, signed with the committed debug keystore;
  - `release`: no signing config in the repo (FD-10).
- **Build info:** the git SHA comes from a Gradle provider / `ValueSource` or the CI environment. **No timestamps in `BuildConfig`, and no `git` process at configuration time** (CR-31, ES-8.2).

### 4.5 Static analysis and checks (all in the fast CI job; every check proven fail-first)

| Check | Rule |
|---|---|
| detekt + ktlint (via detekt `formatting`), committed `config/detekt/detekt.yml` | P-1, ES-1.1/1.2/1.5/1.7 |
| Android Lint: `warningsAsErrors`, `abortOnError`, `checkDependencies`, on `debug` **and** `releaseLike`; `HardcodedText` = error; pseudolocales enabled for `debug` | P-1, ES-1.3, FR-53 |
| Kotlin `allWarningsAsErrors` in every module | P-1, ES-1.4 |
| `android.webkit` / `androidx.webkit` imported only in `:engine:webview` | §3.3 rule 1, ES-2.2 |
| P-9 source checks (no `addJavascriptInterface`, `KEYCODE_BACK`, `onBackPressed` override, `GlobalScope`, `runBlocking`, `Thread.sleep` in `main`, reflection on hidden APIs, `pauseTimers`/`resumeTimers` outside `WebViewProcessOwner`, `android.util.Log` outside the logger, literal dependency versions in build files) | P-9 |
| **Permission allow-list** on the **merged** manifest of every flavor × build type, compared with `config/permissions/allowlist.txt` (the W1.1 subset of TECH_SPEC §4.1) | NFR-10 |
| **`releaseLike` contains no debug-only classes.** Put a marker class in the `debug` source set and assert that it is absent from the `releaseLike` dex | P-10, ES-6.9 |
| JaCoCo gate for `:core:engine`: line ≥ 80 %, branch ≥ 70 %. `:core:ui` holds only theme tokens and resources in W1.1: report its coverage, but the gate for `:core:ui` starts in W1.3, when it contains logic (Lead-approved exception to ES-6.2 for W1.1 only) | P-2, ES-6.2 |

**Fail-first proof for each check** (ES-6.1): a fixture or test shows that the check **fails** on a violation (for example, a test source file with a webkit import in `:feature:browser`, or an extra permission in a test manifest) and passes on the real code. Fixtures live only in test source sets or under `config/…/test-fixtures/`, never in `main`.

These checks are Gradle tasks or Kotlin/JVM tests. Do not write them as new shell scripts that count keys (TECH_SPEC §7.1). Small, linted scripts are acceptable only where Gradle cannot do the job.

### 4.6 Debug keystore (FD-10)
- Commit one **non-secret** debug keystore at `app/signing/debug.keystore`, with the standard Android debug password documented in the README.
- The root `.gitignore` ignores `*.keystore`. Add **one negation line** for this exact path, with a comment saying that it is the FD-10 non-secret debug key.
- This is the founder-approved exception to `AGENTS.md` §7. No other key, and no secret, goes into the repo.

### 4.7 CI: `.github/workflows/android.yml` (FD-13)

| Job | When | Does | Target |
|---|---|---|---|
| `build` (fast) | Every push to a PR, and pushes to `main` | Assemble `gmsDebug`, `nogmsDebug`, `gmsReleaseLike`, `nogmsReleaseLike` (each once); unit tests; detekt; Lint; all §4.5 checks; upload the APKs as artifact `tvbrowse-<shortSHA>` with names like `tvbrowse-<shortSHA>-gms-releaseLike.apk` and their SHA-256 | **≤ 10–12 min with a warm cache**. Report the cold and warm times |
| `emulator` | **Only** on `workflow_dispatch` or when the PR has the label `run-emulator`, not on every push | Download the `build` artifact (no rebuild, ES-8.3). Install it on an **API 36** TV emulator and run the instrumented smoke test (§4.8). With a dispatch input `milestone=true`, also run on **API 26**. Infra failures are classified **BLOCKED** with the reason, not FAIL (§7.3, ES-8.6) | Run once for W1.1 acceptance |

Both jobs:
- top-level `permissions: contents: read`;
- a `concurrency` group with `cancel-in-progress` for PRs;
- `timeout-minutes` on every job;
- third-party actions pinned to full commit SHAs;
- Gradle caching through the official setup-gradle action;
- the configuration cache on.

No gate logic in long YAML blocks (ES-8.5).

### 4.8 Tests
- **JVM unit tests** (`:core:engine`, `:feature:browser` reducer): `TabManager` starts with one empty tab; the reducer produces the Home `UiState`; the Back decision on Home is "disabled". Use virtual time (`runTest`) and no sleeps (ES-6.4).
- **Instrumented smoke** (`androidTest`, Compose UI test): launch `MainActivity`, then assert that the wordmark is displayed (outcome, not plumbing, ES-6.5).
- **Cold start (NFR-03):** the `emulator` job measures 5 cold starts of `gmsReleaseLike` (`am start -S -W`, `TotalTime`) and reports the median. This is **emulator evidence only**. The Haier number is recorded by the founder later (see §6).

### 4.9 README.md (root)
Write a short, real README:
- what the project is;
- the module map;
- how to build each variant;
- how CI works (fast job vs emulator job, and the `run-emulator` label);
- **how the founder installs the APK from a GitHub run over the previous build**;
- where evidence goes.

English only.

## 5. Out of scope (do not build)

WebView creation, URL entry, HUD, error screens, network calls, Room/DataStore, Settings, diagnostics panel, crash recovery and any permission beyond §4.3. These belong to W1.2, W1.3 or later.

## 6. Acceptance (the Lead checks; the founder checks on the TV)

| # | Check | Evidence class | Who |
|---|---|---|---|
| 1 | Fast CI job green on the final PR head; cold and warm duration reported | CI | Lead |
| 2 | Every §4.5 check has a fail-first proof in the PR (link or pasted output) | static/CI | Lead |
| 3 | Emulator job green once on API 36 **and** API 26 (`milestone=true`); BLOCKED only with a stated infra reason | emulator | Lead |
| 4 | `releaseLike` 5× cold-start median on the emulator | emulator | Lead |
| 5 | Founder: the APK from run *N* installs over the APK from run *N−1* **without uninstall**; Home shows; Back exits | physical device | Founder |
| 6 | Code meets `ENGINEERING_STANDARDS.md` §10 Definition of Done | static | Lead |

**Haier cold start (NFR-03):** the W1 plan wants a Haier number too. The founder does not use adb by default. The Lead will give the founder one optional copy-paste command after merge. Otherwise the Haier cold start stays **NOT TESTED** in W1.1 and is measured in W1.2.

## 7. How to work

1. Commit order:
   - (1) build skeleton and modules;
   - (2) checks, each with its fail-first proof;
   - (3) CI workflow;
   - (4) README.

   Small, reviewable commits with Conventional Commit messages in English.
2. Use the PR description template from `ENGINEERING_STANDARDS.md` §9.1. List every pinned version and every rule exception (expected: none).
3. When the fast job is green, ask the Lead to add the `run-emulator` label (or the founder triggers the workflow manually) for the milestone run.
4. Statuses: PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED, each with its evidence class. Never claim a run that did not happen.
5. Finish with the `AGENTS.md` §9 completion report. Do not start W1.2.

After the merge, **FD-12** applies: a ½–1 day human expert review of TECH_SPEC §3 plus this PR, before W1.2 merges.
