# FD-12 review of W1.1 (founder plus Lead)

| Field | Value |
|---|---|
| Date | 2026-12-06 |
| Subject | W1.1 production skeleton as merged on `main` (#59, merge `cc7ba2f`; reviewed at `main` `f134a9b`) and TECH_SPEC v1.3.1 §3 |
| Why this file | FD-12 asked for a human expert review after W1.1. The founder decided how it is met (FD-17): he reviewed the visible behaviour and the module structure himself, and asked the Lead to review the build and the tests |
| Limitation (accepted risk, FD-17) | Not an independent review: the Lead also wrote the briefs that shaped this code. The founder may still book an outside Android reviewer later, for example before the closed test |

## 1. Founder review (physical device and structure)

| Item | Result | Evidence class |
|---|---|---|
| `tvbrowse-6207233-gms-releaseLike.apk` installs over the previous build on the Haier without uninstalling (W1.1 brief §6 item 5) | **PASS** | physical device |
| Home shows the TVBrowse wordmark and the placeholder | **PASS** | physical device |
| Back on Home exits the app | **PASS** | physical device |
| 5 modules and their dependencies match TECH_SPEC §3.2–§3.3 | **PASS** (founder check) | static |

The Haier cold start stays **NOT TESTED** for W1.1 (no adb on the founder side). The emulator medians are 524 ms (API 36) and 445 ms (API 26) on run 47654976353.

## 2. Lead review: build

| # | Area | Finding | Status |
|---|---|---|---|
| B-1 | Structure | Convention plugins in `build-logic/` hold all shared Android and Kotlin settings. Module build files contain no copied `android {}` blocks. Five modules as §3.2 | Good |
| B-2 | Versions | Every version is in `gradle/libs.versions.toml`, enforced by a source-policy rule. The Gradle wrapper is pinned with `distributionSha256Sum` (P-12) | Good |
| B-3 | Reproducibility | The git SHA comes from the CI environment or a `ValueSource`. There are no timestamps in `BuildConfig`. The configuration cache is on, with `problems=fail`. Warm fast job ≈ 3–5 min | Good |
| B-4 | Release-like build | R8 minify and resource shrink, `debuggable=false`, signed with the committed FD-10 debug key. `release` has no signing config (Play App Signing) | Good |
| B-5 | Strictness | Kotlin `allWarningsAsErrors` in every module. Lint `warningsAsErrors` + `abortOnError` + `checkReleaseBuilds`, with severities in `config/lint/lint.xml`. detekt + ktlint | Good. The local override `tvbrowse.warningsAsErrors` is not used by CI (checked in `android.yml`) |
| B-6 | Checks | Permission allow-list on every merged manifest; debug-class absence on every `releaseLike` dex; source policy (webkit imports, P-9 bans); coverage gate. Each has a fail-first proof in the fast job | Good |
| B-7 | **versionCode** | `tvbrowse.versionCode=1` for every build. Install-over works because Android allows the same versionCode (only a lower one is refused). Two consequences: (a) an older APK also installs over a newer one without a warning, so the founder must read the versionName (`0.1.0-w1.x+<sha>`) in TV Settings; (b) Google Play needs a higher versionCode for every upload | **Follow-up:** derive the versionCode from the CI run number before the first Play upload (W15–16 at the latest). Not a W1 blocker |
| B-8 | R8 keep rule for the P-10 check | `proguard-rules.pro` keeps only `dev.tvbrowse.browser.debug.**` under its real name. Other debug-only prefixes need the same rule, otherwise R8 could rename a leaked class and the dex check would miss it | **Raised on the W1.2 PR (#62, R-3)**, where a second prefix is added |

## 3. Lead review: tests

| # | Area | Finding | Status |
|---|---|---|---|
| T-1 | JVM tests | 12 test classes on `main`: engine contract, `TabManager`, reducer, view model, `InputController`, layout tokens, and the build-logic checks (source policy 9 cases, permission allow-list, dex scan, coverage, git head, version name). The tests check outcomes, not plumbing. They use `runTest` and no sleeps | Good. The feature tests are thin, because W1.1 has almost no logic. W1.2 (#62) adds 7 JVM test classes and 6 instrumented test classes |
| T-2 | Instrumented | `HomeSmokeTest`: launches `MainActivity` and asserts that the wordmark is displayed. It ran green on API 36 and API 26 (run 47654976353) | Good for W1.1 |
| T-3 | CI script tests | `config/ci/tests` (StrictMode scanner, emulator smoke script with a fake adb, annotations) and `tools/repo/test_check_files.py`. **Re-run by the Lead on 2026-12-06: all pass** | Good |
| T-4 | Coverage | `:core:engine` gate line ≥ 80 %, branch ≥ 70 %, in the fast job. `:core:ui` gate starts in W1.3 (Lead-approved exception) | Good |
| T-5 | Gap seen in W1.2 | The instrumented tests type text with `performTextReplacement`, not with key events, so the remote and keyboard path is not covered. The W1.2 milestone run shows a related failure (T-8) | **Raised on #62 (R-1)** |
| T-6 | Gap seen in W1.2 | GitHub shows only 10 notice annotations per step, so some emulator failures were not visible in the annotations | **Raised on #62 (R-2)** |

## 4. Result

**FD-12: done (founder decision FD-17).** No blocker in the W1.1 build or tests. Follow-ups: B-7 (versionCode before the first Play upload) and B-8, T-5 and T-6 (handled in the W1.2 PR).
