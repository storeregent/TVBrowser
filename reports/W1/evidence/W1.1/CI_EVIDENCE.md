# W1.1 CI evidence

Branch `arena/b031f95e-tvbrowser`. Workflow `.github/workflows/android.yml`, job "Fast job (APKs + checks)".
Evidence class: **CI (static)** unless stated otherwise. Emulator and physical-device results are not in this file.

The job logs and artifacts cannot be downloaded from the agent sandbox, so this evidence is read from
GitHub check-run annotations. The workflow publishes them on purpose: the result lines of every check
come from `config/ci/annotate_check_results.sh`, the probe results come from `config/ci/fail_first_probes.sh`,
and the Gradle failure reasons come from `config/ci/annotate_gradle_log.sh`.

## 1. CI runs (budget: 6–8 runs)

| # | Run | Commit | Result | Job time | ciFast step | What it found |
|---|---|---|---|---|---|---|
| 1 | [47528586741](https://github.com/storeregent/TVBrowser/actions/runs/47528586741) | `85c66cb` | FAIL | 1 min 40 s | 1 min 25 s | Reason not visible: only "exit code 1". This led to the annotator. |
| 2 | [47528867266](https://github.com/storeregent/TVBrowser/actions/runs/47528867266) | `0ce4d84` | FAIL | 1 min 16 s | 19 s | `coverageGate` wiring (`outputLocation` without a producer task); the kotlin-warning probe compiled (an unused variable is not a warning). |
| 3 | [47529066675](https://github.com/storeregent/TVBrowser/actions/runs/47529066675) | `eaf41a8` | FAIL | 3 min 28 s | 3 min 2 s | Hilt 2.61 cannot read Kotlin 2.5.0 metadata; `UnconfinedTestDispatcher` needs an opt-in (`-Werror`); Lint `DataExtractionRules`; detekt `ThrowsCount`. |
| 4 | [47529555812](https://github.com/storeregent/TVBrowser/actions/runs/47529555812) | `50a1690` | FAIL | 4 min 58 s | 4 min 36 s | The v1 `createAndroidComposeRule` is deprecated (`-Werror` in the androidTest compile). |
| 5 | [47530115569](https://github.com/storeregent/TVBrowser/actions/runs/47530115569) | `c139fec` | **PASS** | 3 min 13 s | 2 min 47 s | First green run. |
| 6 | [47530630671](https://github.com/storeregent/TVBrowser/actions/runs/47530630671) | `46613d6` | **PASS** | 2 min 30 s | 1 min 52 s | Green; check results published as notices. |

Runs 2–4 failed on real defects. The checks did their job: the `-Werror` compiles, Lint as errors and detekt
stopped the build. No run was repeated blindly.

## 2. Fast-job duration (brief: at most 10–12 min warm; report cold and warm)

| | Run | Job time | Notes |
|---|---|---|---|
| Warm | 6 | **2 min 30 s** | Second green run with the branch Gradle cache. |
| Near-cold | 4 | **4 min 58 s** | The Kotlin version change made every compile, KSP, Hilt, R8 and Lint task run again. The dependency cache was warm. The run went through all tasks (`--continue`) and failed only in the androidTest compile. |
| Cold | – | UNVERIFIED | No green run without any cache exists: run 1 wrote the branch dependency cache and failed early. |

Both measured times are far below the 10–12 min limit. The fail-first probes add about 4 s.

## 3. Fail-first proofs (brief §4.5, ES-6.1), from run 6

Each check runs twice in `ciFast`: on the real code (it must pass) and on a fixture with known violations
(it must fail with the expected findings; otherwise the proof task fails the build).
The fixtures live only under `config/test-fixtures/` or in test source sets, never in `main`.

### 3.1 Source policy (webkit isolation, P-9, literal versions)

Real code: `Source policy: 39 files, 13 rules, 0 violations`

Fixture (`config/test-fixtures/source-policy/`; the paths are relative to that folder), compared with
`expected-violations.txt`:

```
Fail-first proof (source policy): the check reports these violations on the fixtures:
  app/src/main/kotlin/fixture/P9Violations.kt:3 [android-log-outside-logger] import android.util.Log
  app/src/main/kotlin/fixture/P9Violations.kt:7 [add-javascript-interface] view.javaClass.getDeclaredMethod("addJavascriptInterface")
  app/src/main/kotlin/fixture/P9Violations.kt:7 [hidden-api-reflection] view.javaClass.getDeclaredMethod("addJavascriptInterface")
  app/src/main/kotlin/fixture/P9Violations.kt:8 [add-javascript-interface] view.addJavascriptInterface(Any(), "bridge")
  app/src/main/kotlin/fixture/P9Violations.kt:9 [webview-timers-outside-owner] view.pauseTimers()
  app/src/main/kotlin/fixture/P9Violations.kt:12 [keycode-back] fun key(code: Int) = code == android.view.KeyEvent.KEYCODE_BACK
  app/src/main/kotlin/fixture/P9Violations.kt:14 [on-back-pressed-override] override fun onBackPressed() {
  app/src/main/kotlin/fixture/P9Violations.kt:15 [global-scope] GlobalScope.launch { }
  app/src/main/kotlin/fixture/P9Violations.kt:16 [run-blocking] runBlocking { }
  app/src/main/kotlin/fixture/P9Violations.kt:17 [thread-sleep] Thread.sleep(1)
  feature/browser/build.gradle.kts:2 [literal-dependency-version] id("com.example.fixture") version "1.2.3"
  feature/browser/build.gradle.kts:6 [feature-depends-on-engine-webview] implementation(project(":engine:webview"))
  feature/browser/build.gradle.kts:7 [webkit-dependency-outside-engine-webview] implementation(libs.androidx.webkit)
  feature/browser/build.gradle.kts:8 [literal-dependency-version] implementation("com.example:fixture-lib:4.5.6")
  feature/browser/src/test/kotlin/fixture/WebkitLeak.kt:3 [webkit-outside-engine-webview] import android.webkit.WebView
```

All 13 rules fire. The allowed cases in the fixture (webkit in `:engine:webview`, timers in
`WebViewProcessOwner`, `Log` in a `logging` package, test-only code, comments) report nothing.

### 3.2 detekt + ktlint (`formatting`)

Real code: `detekt: 64 files, 0 findings` (`build/reports/detekt/detekt.txt`: 0 findings)

Fixture `config/test-fixtures/detekt/DetektViolations.kt`: `build/reports/detekt/fail-first.txt` has
**5 findings**, the expected set `MagicNumber`, `WildcardImport`, `EmptyFunctionBlock` (detekt) and
`NoWildcardImports`, `NoSemicolons` (ktlint through `formatting`). The proof task fails unless detekt exits with code 2 (issues found) and reports every one of these rule ids.
Run 6 shows this excerpt (the annotation was cut at about 4 KB; the later runs send smaller chunks):

```
EmptyFunctionBlock - [emptyFunction] at config/test-fixtures/detekt/DetektViolations.kt:10:21
NoWildcardImports - [DetektViolations.kt] at config/test-fixtures/detekt/DetektViolations.kt:3:1
```

### 3.3 Permission allow-list (merged manifest, every flavor × build type)

Real code, all 6 variants:

```
Permission allow-list (gmsDebug): [android.permission.ACCESS_NETWORK_STATE, android.permission.INTERNET, feature:android.hardware.touchscreen, feature:android.software.leanback] - OK
Permission allow-list (gmsReleaseLike): [...same...] - OK
Permission allow-list (nogmsDebug): [...same...] - OK
Permission allow-list (nogmsReleaseLike): [...same...] - OK
Permission allow-list (gmsRelease): [...same...] - OK
Permission allow-list (nogmsRelease): [...same...] - OK
```

Fixture `config/test-fixtures/permissions/AndroidManifest.xml`:

```
Fail-first proof (permission allow-list): the check reports [android.permission.CAMERA, declares:dev.tvbrowse.fixture.EXTRA] for the fixture
```

### 3.4 `releaseLike` contains no debug-only classes

```
Fail-first proof (debug classes): the detector finds [Ldev/tvbrowse/browser/debug/] in app-gms-debug.apk
Debug-class absence (app-gms-releaseLike.apk): none of [Ldev/tvbrowse/browser/debug/, Ldev/tvbrowse/browser/core/engine/testing/] - OK
Debug-class absence (app-nogms-releaseLike.apk): none of [Ldev/tvbrowse/browser/debug/, Ldev/tvbrowse/browser/core/engine/testing/] - OK
```

The marker `DebugOnlyMarker` lives in `app/src/debug/`. The same detector finds it in the debug APK and does not find it in either `releaseLike` APK.

### 3.5 JaCoCo gate for `:core:engine` (line ≥ 80 %, branch ≥ 70 %)

```
Coverage gate (jacocoTestReport.xml): line 100.0 %, branch 100.0 % - OK
Fail-first proof (coverage gate): the gate rejects jacoco-below-threshold.xml: [line coverage 50.0 % < 80.0 %, branch coverage 50.0 % < 70.0 %]
Coverage, report only (report.xml): line 9.3 %, branch 0.0 %
```

The report-only line is an Android library, `:core:ui` (theme tokens and resources; Lead-approved exception
to ES-6.2 for W1.1).

### 3.6 Android Lint as errors, and Kotlin `allWarningsAsErrors`

These checks are compiler and Lint settings, so the proofs are two probe modules under
`config/test-fixtures/probes/`. They are included only with `-Ptvbrowse.failFirstProbes=true`, and the build must fail:

```
fail-first probe lint: PASS - :probe-lint:lintDebug failed as expected (HardcodedText)
fail-first probe kotlin-warning: PASS - :probe-kotlin-warning:compileKotlin failed as expected (warnings found and -Werror specified)
```

Runs 3 and 4 also show the settings stopping real code: `-Werror` failed `:core:engine:compileTestKotlin`
and `:app:compileGmsDebugAndroidTestKotlin`, and Lint failed `:app:lint{Gms,Nogms}ReleaseLike` on `DataExtractionRules`.

## 4. Emulator milestone run

| Run | Commit | API 36 (x86_64 TV) | API 26 (x86 TV) | Evidence class |
|---|---|---|---|---|
| [47648793558](https://github.com/storeregent/TVBrowser/actions/runs/47648793558) (Lead, label `run-emulator`) | `3e1fed3` | PASS (job level, 2 min 35 s in the smoke step) | PASS (job level, 2 min 29 s) | emulator |

The smoke script exits non-zero on any failing check, so a green job means: HomeSmokeTest OK, `releaseLike`
installs over `debug`, 5/5 cold starts reported, Back leaves the app, and no FATAL EXCEPTION.
The cold-start numbers and screenshots of this run are **UNVERIFIED** here: the artifacts cannot be downloaded
from the agent sandbox, and this version of the script did not annotate its results.

From the review follow-up on, every `SUMMARY.md` line is a notice titled `emulator API <n>`, with one outcome
annotation (PASS / FAIL / BLOCKED (infra)). The API 36 and API 26 results, with the 5 cold-start times and the
median, will be copied here from the Lead's re-run.

## 5. Review follow-up (Lead review R1–R6): proofs

| Item | Proof | Evidence class |
|---|---|---|
| R1 BLOCKED vs FAIL, R2 polling instead of sleeps, R3 StrictMode gate, R6 version name on the device | `config/ci/tests/test_emulator_smoke.py`: the real `emulator_smoke.sh` against a fake `adb`: healthy device (all PASS), device lost at step 4 (`BLOCKED (infra) adb lost at step 4`, exit 3, no FAIL), app StrictMode violations (FAIL), Back that does not leave the app (FAIL at the polling ceiling), wrong versionName (FAIL) | static/CI |
| Fail-first for the test above | Against the previous `emulator_smoke.sh` (`3e1fed3`), all 5 tests fail (local run, 102 s because of the fixed sleeps). With the new script, they pass in about 5 s. | static (local) |
| R3 StrictMode parser | `config/ci/tests/test_strictmode_scan.py` over `config/test-fixtures/strictmode/`: 3 app violations found in the API 28+ and API 26 formats (thread and VM), interleaved lines do not split a stack, other-app violations are ignored | static/CI |
| R1 + R4 annotations | `config/ci/tests/test_annotate_emulator_results.py`: no `SUMMARY.md` gives BLOCKED (infra); FAIL lines give FAIL; BLOCKED wins over FAIL; a script cut off without its `Result:` line gives BLOCKED (infra); every line becomes a notice | static/CI |
| R5 value semantics | `BrowserEngineContractTest` compares whole command and event lists; `TabManagerTest` compares a whole `Tab` | CI |
| R6 version name | `BuildVersionTest` (build-logic) and the installed-versionName check in the emulator script | CI, emulator |

The fast job runs `python3 -B -m unittest discover -s config/ci/tests` on every push (step "CI script tests").

## 6. Not in this file

- Founder install-over-previous on the TV (physical device): founder step.
- Haier cold start: NOT TESTED in W1.1 (brief §6).
