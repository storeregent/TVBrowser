# Source-policy fail-first fixtures

`sourcePolicyFailFirstProof` runs the real source-policy rules over this directory as if it were the
repository root. It passes only if the reported `ruleId@path` hits are **exactly** the lines of
`expected-violations.txt`:

- a rule that stops firing on its planted violation fails the proof (missing hit);
- a negative-control file that starts firing fails the proof (unexpected hit).

Positive files: `feature/browser/src/test/.../WebkitLeak.kt` (the brief's example: a webkit import in a
`:feature:browser` test source), `feature/browser/build.gradle.kts` and `app/src/main/.../P9Violations.kt`.
Negative controls: allowed webkit use in `:engine:webview`, timers in `WebViewProcessOwner`, `Log` in a
`logging` package, P-9 calls in a test source set, comment-only lines and a clean root build script.

These files are never compiled and are excluded from the real `sourcePolicyCheck` and `detekt` runs.
