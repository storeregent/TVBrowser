# Source-policy fail-first fixtures

`sourcePolicyFailFirstProof` runs the real source-policy rules over this directory as if it were the
repository root. It passes only if the reported `ruleId@path` hits are **exactly** the lines of
`expected-violations.txt`:

- a rule that stops firing on its planted violation fails the proof (missing hit);
- a negative-control file that starts firing fails the proof (unexpected hit).

Positive files: `feature/browser/src/test/.../WebkitLeak.kt` (the brief's example: a webkit import in a
`:feature:browser` test source), `feature/browser/build.gradle.kts`, `app/src/main/.../P9Violations.kt`,
`app/src/main/.../W12Violations.kt` (W1.2 M-1 intent extras, M-8 external storage), and the W1.2 M-6 sleeps
in `app/src/test/.../TestOnlyAllowed.kt` and `app/src/androidTest/.../SleepInAndroidTest.kt` (sleeps are
banned in every source set since W1.2).
Negative controls: allowed webkit use in `:engine:webview`, timers in `WebViewProcessOwner`, `Log` in a
`logging` package, `runBlocking`/`GlobalScope` in a test source set (`TestOnlyAllowed.kt`), intent extras and
external storage in a test source set (`IntentInTestAllowed.kt`), comment-only lines and a clean root build
script.

These files are never compiled and are excluded from the real `sourcePolicyCheck` and `detekt` runs.
