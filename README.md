# TVBrowse

TVBrowse is a web browser for Android TV and Google TV, built for the remote control (D-pad and Back). It uses
the system WebView. This repository holds the production app (W1 onwards), its specs and the frozen W0
prototype.

**Status: W1.3a shell in progress (draft; milestone acceptance pending).** Home has a focused address field
and local clock. OK opens the TV keyboard; enter an `http` or `https` address and press Go or Enter. The HUD
shows the requested URL while a page loads. Hold OK to toggle its menu; its Home action returns to Home. Back
walks page history, then Home, then leaves the app. Google sign-in is not supported and shows an explanation.
Plain words are refused until search-engine choice arrives in Part B (FD-15). The current draft's remaining
validation and limitations are tracked in PR #69; emulator results do not establish physical-TV behavior.
"TVBrowse" and the package name `dev.tvbrowse.browser` remain placeholders until FD-9.

## Module map

TECH_SPEC §3.2 and §3.3 define the modules and their dependency rules.

| Module | What it holds | May depend on |
|---|---|---|
| `:app` | `@HiltAndroidApp` application, the single `MainActivity` (Compose), DI wiring, manifest, signing | all modules |
| `:feature:browser` | `BrowserViewModel` and `BrowserReducer` (MVI), `BrowserScreen` with Home (address field) and the page, `InputController` (the Back callback stack) | `:core:engine`, `:core:ui` (**never** `:engine:webview`) |
| `:core:ui` | TV theme (type scale, colour tokens), overscan safe area, `EngineSurface`, strings | Compose |
| `:core:engine` | Pure Kotlin/JVM: `BrowserEngine`, `EngineCommand`, `EngineEvent`, `TabManager`, `NavMirror`, `UrlPolicy`, `CrashLoopGuard`, `WebViewVersionPolicy`, `SecurityDefaults`, the `Logger` interface; `FakeEngine` in `testFixtures` | coroutines only |
| `:engine:webview` | `SystemWebViewEngine`, `WebViewFactory` (the only WebView constructor), `WebViewProcessOwner` (timers, renderer recovery, version guard), `WebViewEngineSurface`; debug-only `WebViewTestHooks`. The **only** module allowed to use `android.webkit` / `androidx.webkit` | `:core:engine`, `:core:ui` |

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
| `gmsDebug` / `nogmsDebug` | `./gradlew :app:assembleGmsDebug` / `:app:assembleNogmsDebug` | StrictMode on, pseudolocales `en-XA` and `ar-XB`, diagnostics strip (with the last key: code, source, keyboard type, device), `chrome://crash` allowed |
| `gmsReleaseLike` / `nogmsReleaseLike` | `./gradlew :app:assembleGmsReleaseLike` / `:app:assembleNogmsReleaseLike` | R8 and resource shrinking, not debuggable, signed with the debug keystore |
| `gmsRelease` / `nogmsRelease` | `./gradlew :app:assembleGmsRelease` | Unsigned: Play App Signing signs it (FD-10) |

APKs land in `app/build/outputs/apk/<flavor>/<buildType>/`.

Checks:

- `./gradlew ciFast` runs everything the fast CI job runs: the four APKs, all unit tests, detekt with ktlint, Lint,
  the source policy, the permission allow-list, the WebView metrics opt-out on the merged manifests, the
  releaseLike debug-class check and the coverage gate, each with its fail-first proof.
- `config/ci/fail_first_probes.sh` runs the two probes that must fail: Lint `HardcodedText` and Kotlin
  `allWarningsAsErrors`.
- Single checks: `./gradlew detekt`, `./gradlew :app:lintGmsDebug`, `./gradlew sourcePolicyCheck`,
  `./gradlew :core:engine:coverageGate`.

### Debug keystore (FD-10)

`app/signing/debug.keystore` is a committed, **non-secret** debug key. It signs `debug` and `releaseLike`, so every
CI builds use an increasing version code, so a newer CI build installs over an older CI build. Local builds use
version code 1 and cannot ordinarily be installed over a newer CI build without a downgrade. It uses the standard Android debug values:
store password `android`, key alias `androiddebugkey`, key password `android`. It is never used for Play.
No other key and no secret may be committed.

## CI (`.github/workflows/android.yml`)

| Job | When | What |
|---|---|---|
| **Fast job** (`build`) | every push | `./gradlew ciFast`, the fail-first probes and the tests of the emulator-job scripts (`config/ci/tests/`). Uploads the four APKs and `SHA256SUMS.txt` as the artifact `tvbrowse-<shortSHA>` |
| **Emulator job** (`emulator`) | only on a manual run (**Actions → android → Run workflow**) or when the label **`run-emulator`** is added to a PR | Downloads the fast job's APKs (no rebuild) and tests them on an Android TV emulator, API 36. A manual run with `milestone` checked also runs API 26. It records the emulator's WebView version, serves `config/ci/test-pages/` from the CI host (`config/ci/test_page_server.py`, reached at `10.0.2.2`), runs every instrumented test (Home smoke test, T-1…T-7, the WebView version guard, the key-only address entry, OK on the address field opens the on-screen keyboard (API 30+), I-1 Back diagnostics and candidate tests; T-2 opens links with the D-pad and OK as a user does), the StrictMode gate (no violation from `dev.tvbrowse` in the debug run), pulls the debug JSONL journal (the summary quotes `can_go_back` of each page-B history event), installs `gmsReleaseLike` over the debug build with a version-name check, alternates 5 cold starts each of main `75235e3` and head `gmsReleaseLike` on the same emulator (head median ≤ 1.20 × main median; the main build has an isolated application ID so both can coexist), runs T-8 (typed keys + Enter into the focused address field; `chrome://crash` is refused in `releaseLike`) and a Back-exits check. The whole summary and every instrumented test result are run annotations titled `emulator API <level> (summary part N)`, plus one outcome: PASS, FAIL (listing every failing check, the failing tests with their first assertion line, each FATAL EXCEPTION with its process and stack, and the T-8 window), or BLOCKED (infra) when the emulator did not boot or `adb` was lost |

Emulator results are emulator evidence only. They never replace a test on a real TV.

## Installing a build from GitHub over the previous one

1. Open the repository on GitHub → **Actions** → **android** → the run for the commit you want (green check).
2. At the bottom of the run page, under **Artifacts**, download `tvbrowse-<shortSHA>` and unzip it.
3. Pick the APK, for example `tvbrowse-<shortSHA>-gms-releaseLike.apk`. `SHA256SUMS.txt` lists the checksums.
4. Install it on the TV the same way as before, for example with a file manager or a "Send files to TV" app.
   **Do not uninstall the old build first.** CI builds have the same package name and signing key; a newer CI
   run has a higher version code, so Android installs it as an update. Local builds use version code 1.
5. With adb, the same thing is `adb install -r tvbrowse-<shortSHA>-gms-releaseLike.apk`.
6. To see which build is installed: TV **Settings → Apps → TVBrowse**. The version is `0.1.0-w1.2+<shortSHA>`,
   the same short SHA as in the artifact name. Newer CI builds install over older CI builds.

`gms` and `nogms` share one package name in W1, so only one of them can be on a device at a time.

## Debug diagnostics (debug builds only)

A strip at the bottom left of every debug screen shows
`Build <sha> · <flavor> · WebView <version> · Renderer crashes recovered: N · App restarts: N`. It never takes focus.
To test renderer recovery, type `chrome://crash` in the address field of a **debug** build: the last real page
reloads, the app stays open and the counter goes up. The third crash inside 60 seconds shows a message; OK closes it.
`releaseLike` refuses `chrome://` addresses.

The same counters and the key events (with URLs: this is the only log that may contain them) go to a JSONL file in
app-private storage. Pull it from a debug build with:

```
adb exec-out run-as dev.tvbrowse.browser cat files/diagnostics/events.jsonl > events.jsonl
```

## Evidence

Test evidence for a work package goes to `reports/<phase>/evidence/<package>/`, for example
`reports/W1/evidence/W1.1/`. The CI runs keep their reports as artifacts: `tvbrowse-reports-<shortSHA>` from the
fast job and `tvbrowse-emulator-api<level>-<shortSHA>` from the emulator job.
Results use the statuses PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED, and each one names its evidence
class: static, CI, emulator or physical device (`AGENTS.md`).
