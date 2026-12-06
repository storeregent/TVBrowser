# TVBrowse

TVBrowse is a web browser for Android TV and Google TV, built for the remote control (D-pad and Back). It uses
the system WebView. This repository holds the production app (W1 onwards), its specs and the frozen W0
prototype.

**Status: W1.1 production skeleton.** The app opens an empty Home (the "TVBrowse" wordmark and a placeholder line)
and Back exits. There is no WebView, no network access, no URL bar and no HUD yet; they arrive in W1.2 and W1.3.
"TVBrowse" and the package name `dev.tvbrowse.browser` are placeholders until FD-9.

## Module map

TECH_SPEC §3.2 and §3.3 define the modules and their dependency rules.

| Module | What it holds | May depend on |
|---|---|---|
| `:app` | `@HiltAndroidApp` application, the single `MainActivity` (Compose), DI wiring, manifest, signing | all modules |
| `:feature:browser` | `BrowserViewModel` (MVI), `BrowserScreen` with Home, `InputController` (the Back callback stack) | `:core:engine`, `:core:ui` (**never** `:engine:webview`) |
| `:core:ui` | TV theme (type scale, colour tokens), overscan safe area, `EngineSurface`, strings | Compose |
| `:core:engine` | Pure Kotlin/JVM: `BrowserEngine`, `EngineCommand`, `EngineEvent`, `TabManager`; `FakeEngine` in `testFixtures` | coroutines only |
| `:engine:webview` | `SystemWebViewEngine` (no-op in W1.1). The **only** module allowed to use `android.webkit` / `androidx.webkit` | `:core:engine` |

The shared build settings live in the `build-logic/` convention plugins (`tvbrowse.android.application`,
`tvbrowse.android.library`, `tvbrowse.android.compose`, `tvbrowse.jvm.library`, `tvbrowse.hilt`, `tvbrowse.root`).
Every version is in `gradle/libs.versions.toml`. Module build files hold only their own namespace and dependencies.

Other folders: `config/` (detekt, Lint, permission allow-list, CI scripts, fail-first fixtures), `docs/` (specs),
`reports/` (plans, briefs, evidence), `prototype/w0-harness/` (frozen W0 harness, reference only).

## Build

Requirements: JDK 17 or newer and the Android SDK (`ANDROID_HOME` or `local.properties`). The Gradle wrapper
downloads Gradle 9.9.3 and checks its SHA-256.

| Variant | Command | Notes |
|---|---|---|
| `gmsDebug` / `nogmsDebug` | `./gradlew :app:assembleGmsDebug` / `:app:assembleNogmsDebug` | StrictMode on, pseudolocales `en-XA` and `ar-XB` |
| `gmsReleaseLike` / `nogmsReleaseLike` | `./gradlew :app:assembleGmsReleaseLike` / `:app:assembleNogmsReleaseLike` | R8 and resource shrinking, not debuggable, signed with the debug keystore |
| `gmsRelease` / `nogmsRelease` | `./gradlew :app:assembleGmsRelease` | Unsigned: Play App Signing signs it (FD-10) |

APKs land in `app/build/outputs/apk/<flavor>/<buildType>/`.

Checks:

- `./gradlew ciFast` runs everything the fast CI job runs: the four APKs, all unit tests, detekt with ktlint, Lint,
  the source policy, the permission allow-list, the releaseLike debug-class check and the coverage gate, each
  with its fail-first proof.
- `config/ci/fail_first_probes.sh` runs the two probes that must fail: Lint `HardcodedText` and Kotlin
  `allWarningsAsErrors`.
- Single checks: `./gradlew detekt`, `./gradlew :app:lintGmsDebug`, `./gradlew sourcePolicyCheck`,
  `./gradlew :core:engine:coverageGate`.

### Debug keystore (FD-10)

`app/signing/debug.keystore` is a committed, **non-secret** debug key. It signs `debug` and `releaseLike`, so every
build from any machine or CI run installs over the previous one. It uses the standard Android debug values:
store password `android`, key alias `androiddebugkey`, key password `android`. It is never used for Play.
No other key and no secret may be committed.

## CI (`.github/workflows/android.yml`)

| Job | When | What |
|---|---|---|
| **Fast job** (`build`) | every push | `./gradlew ciFast`, the fail-first probes and the tests of the emulator-job scripts (`config/ci/tests/`). Uploads the four APKs and `SHA256SUMS.txt` as the artifact `tvbrowse-<shortSHA>` |
| **Emulator job** (`emulator`) | only on a manual run (**Actions → android → Run workflow**) or when the label **`run-emulator`** is added to a PR | Downloads the fast job's APKs (no rebuild) and tests them on an Android TV emulator, API 36. A manual run with `milestone` checked also runs API 26. It runs the instrumented Home smoke test, the StrictMode gate (no violation from `dev.tvbrowse` in the debug run), an install over the previous build with a version-name check, 5 cold starts of `gmsReleaseLike` (median) and a Back-exits check. Each result is a run annotation titled `emulator API <level>`, plus one outcome: PASS, FAIL, or BLOCKED (infra) when the emulator did not boot or `adb` was lost |

Emulator results are emulator evidence only. They never replace a test on a real TV.

## Installing a build from GitHub over the previous one

1. Open the repository on GitHub → **Actions** → **android** → the run for the commit you want (green check).
2. At the bottom of the run page, under **Artifacts**, download `tvbrowse-<shortSHA>` and unzip it.
3. Pick the APK, for example `tvbrowse-<shortSHA>-gms-releaseLike.apk`. `SHA256SUMS.txt` lists the checksums.
4. Install it on the TV the same way as before, for example with a file manager or a "Send files to TV" app.
   **Do not uninstall the old build first.** Every W1 build has the same package name, the same signing key
   and a version code that never goes down, so Android installs it as an update.
5. With adb, the same thing is `adb install -r tvbrowse-<shortSHA>-gms-releaseLike.apk`.
6. To see which build is installed: TV **Settings → Apps → TVBrowse**. The version is `0.1.0-w1.1+<shortSHA>`,
   the same short SHA as in the artifact name.

`gms` and `nogms` share one package name in W1, so only one of them can be on a device at a time.

## Evidence

Test evidence for a work package goes to `reports/<phase>/evidence/<package>/`, for example
`reports/W1/evidence/W1.1/`. The CI runs keep their reports as artifacts: `tvbrowse-reports-<shortSHA>` from the
fast job and `tvbrowse-emulator-api<level>-<shortSHA>` from the emulator job.
Results use the statuses PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED, and each one names its evidence
class: static, CI, emulator or physical device (`AGENTS.md`).
